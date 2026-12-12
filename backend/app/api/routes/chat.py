"""1-on-1 chat routes (FR-010)."""
from datetime import datetime

from fastapi import APIRouter, Depends, HTTPException, Query, status
from sqlalchemy import or_, select
from sqlalchemy.orm import Session

from app.api.deps import get_current_user, require_active_fighter
from app.core.database import get_db
from app.models.bout import CANCELLED, COMPLETED, REJECTED, Bout
from app.models.fighter import Fighter
from app.models.message import Message
from app.schemas.fighter import FighterPublic
from app.schemas.message import ConversationOut, MessageCreate, MessageOut

router = APIRouter()


def _get_chat_deposit_permission(db: Session, user_id: int, partner_id: int) -> dict:
    """Cek apakah user sudah membayar deposit pada bout aktif dengan partner."""
    bouts = db.scalars(
        select(Bout)
        .where(
            or_(
                (Bout.challenger_id == user_id) & (Bout.opponent_id == partner_id),
                (Bout.challenger_id == partner_id) & (Bout.opponent_id == user_id),
            ),
            Bout.status.notin_([CANCELLED, REJECTED, COMPLETED]),
        )
        .order_by(Bout.id.desc())
    ).all()

    latest_bout = bouts[0] if bouts else None
    user_paid = False
    partner_paid = False

    for b in bouts:
        if b.challenger_id == user_id:
            if b.challenger_deposit_paid:
                user_paid = True
            if b.opponent_deposit_paid:
                partner_paid = True
        else:
            if b.opponent_deposit_paid:
                user_paid = True
            if b.challenger_deposit_paid:
                partner_paid = True

    if user_paid:
        reason = "Kamu sudah membayar deposit dan dapat mengirim pesan."
    elif partner_paid:
        reason = "Lawan sudah deposit. Kamu hanya bisa membaca pesan sampai kamu membayar deposit."
    else:
        reason = "Belum ada deposit yang dibayar. Bayar deposit terlebih dahulu untuk mulai chat."

    return {
        "can_send": user_paid,
        "user_paid": user_paid,
        "partner_paid": partner_paid,
        "bout_id": latest_bout.id if latest_bout else None,
        "reason": reason,
    }


def _preload_message_users(db: Session, msg: Message) -> Message:
    msg.sender = db.get(Fighter, msg.sender_id)
    msg.receiver = db.get(Fighter, msg.receiver_id)
    return msg


@router.get("/conversations", response_model=list[ConversationOut])
def list_conversations(
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Mendapatkan daftar percakapan aktif dengan lawan tanding/partner."""
    # Cari semua pesan yang melibatkan user saat ini
    stmt = (
        select(Message)
        .where(or_(Message.sender_id == current_user.id, Message.receiver_id == current_user.id))
        .order_by(Message.id.desc())
    )
    all_msgs = db.scalars(stmt).all()

    # Kelompokkan berdasarkan partner_id
    conversations_map: dict[int, dict] = {}
    for m in all_msgs:
        partner_id = m.receiver_id if m.sender_id == current_user.id else m.sender_id
        if partner_id not in conversations_map:
            conversations_map[partner_id] = {
                "last_message": m,
                "unread_count": 0,
            }
        if m.receiver_id == current_user.id and not m.is_read:
            conversations_map[partner_id]["unread_count"] += 1

    result = []
    for partner_id, data in conversations_map.items():
        partner = db.get(Fighter, partner_id)
        if partner:
            last_msg = _preload_message_users(db, data["last_message"])
            result.append(
                ConversationOut(
                    partner_id=partner_id,
                    partner=FighterPublic.model_validate(partner),
                    last_message=MessageOut.model_validate(last_msg),
                    unread_count=data["unread_count"],
                )
            )
    return result


@router.get("/{partner_id}/status")
def get_chat_status(
    partner_id: int,
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Status izin kirim pesan berdasarkan status deposit bout."""
    partner = db.get(Fighter, partner_id)
    if not partner:
        raise HTTPException(404, "Pengguna tidak ditemukan")
    if current_user.role != "admin" and getattr(current_user, "verification_status", "Active") == "Suspended":
        return {
            "can_send": False,
            "user_paid": False,
            "partner_paid": False,
            "bout_id": None,
            "reason": "Akun sedang disuspend (Mode Baca Saja) — tidak dapat mengirim pesan.",
        }
    return _get_chat_deposit_permission(db, current_user.id, partner_id)


@router.get("/{partner_id}/messages", response_model=list[MessageOut])
def get_messages(
    partner_id: int,
    limit: int = Query(default=50, ge=1, le=100),
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Mengambil riwayat pesan antara pengguna saat ini dan lawan tanding."""
    partner = db.get(Fighter, partner_id)
    if not partner:
        raise HTTPException(404, "Pengguna tidak ditemukan")

    stmt = (
        select(Message)
        .where(
            or_(
                (Message.sender_id == current_user.id) & (Message.receiver_id == partner_id),
                (Message.sender_id == partner_id) & (Message.receiver_id == current_user.id),
            )
        )
        .order_by(Message.id.asc())
        .limit(limit)
    )
    messages = db.scalars(stmt).all()

    # Tandai pesan masuk sebagai sudah dibaca
    for m in messages:
        if m.receiver_id == current_user.id and not m.is_read:
            m.is_read = True
        _preload_message_users(db, m)
    db.commit()

    return messages


@router.post("/{partner_id}/messages", response_model=MessageOut, status_code=status.HTTP_201_CREATED)
def send_message(
    partner_id: int,
    payload: MessageCreate,
    current_user: Fighter = Depends(require_active_fighter),
    db: Session = Depends(get_db),
):
    """Mengirim pesan chat 1-on-1 ke lawan tanding."""
    partner = db.get(Fighter, partner_id)
    if not partner:
        raise HTTPException(404, "Tujuan penerima pesan tidak ditemukan")

    perm = _get_chat_deposit_permission(db, current_user.id, partner_id)
    if not perm["can_send"]:
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail=perm["reason"])

    msg = Message(
        sender_id=current_user.id,
        receiver_id=partner_id,
        bout_id=payload.bout_id,
        content=payload.content,
        is_read=False,
    )
    db.add(msg)
    db.commit()
    db.refresh(msg)

    return _preload_message_users(db, msg)
