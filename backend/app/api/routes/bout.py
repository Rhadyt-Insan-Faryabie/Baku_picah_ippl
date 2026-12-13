"""Bout agreement & scheduling routes."""
from datetime import datetime

from fastapi import APIRouter, Depends, HTTPException, Query, status
from sqlalchemy import and_, or_, select
from sqlalchemy.orm import Session

from app.api.deps import get_current_user, require_active_fighter
from app.core.database import get_db
from app.models.bout import (
    ACCEPTED,
    APPROVED,
    AWAITING_ADMIN,
    CANCELLED,
    COMPLETED,
    PENDING,
    REJECTED,
    Bout,
)
from app.models.fighter import Fighter
from app.models.message import Message
from app.schemas.bout import (
    BoutAccept,
    BoutAction,
    BoutCreate,
    BoutDeposit,
    BoutOut,
    BoutResultSubmit,
)
from app.services.weight_class import weight_class_for

router = APIRouter()


def _get_fighter(db: Session, fighter_id: int) -> Fighter:
    fighter = db.get(Fighter, fighter_id)
    if fighter is None:
        raise HTTPException(status_code=404, detail="Petarung tidak ditemukan")
    return fighter


def _preload_fighters(db: Session, bout: Bout) -> Bout:
    bout.challenger = db.get(Fighter, bout.challenger_id)
    bout.opponent = db.get(Fighter, bout.opponent_id)
    return bout


@router.post("/", response_model=BoutOut, status_code=status.HTTP_201_CREATED)
def create_bout(
    payload: BoutCreate,
    current_user: Fighter = Depends(require_active_fighter),
    db: Session = Depends(get_db),
):
    """FR-011: Mengajukan Pertandingan / Tantangan."""
    if payload.opponent_id == current_user.id:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Tidak bisa mengajukan bout ke diri sendiri",
        )

    opponent = _get_fighter(db, payload.opponent_id)
    if getattr(opponent, "verification_status", "Active") in ("Banned", "Suspended"):
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Lawan sedang dibanned atau disuspend, tidak dapat diajak bertanding",
        )

    # Satu pasangan petarung hanya boleh punya 1 bout aktif; rematch baru diizinkan setelah bout selesai/batal
    existing_active = db.scalar(
        select(Bout)
        .where(
            or_(
                and_(Bout.challenger_id == current_user.id, Bout.opponent_id == opponent.id),
                and_(Bout.challenger_id == opponent.id, Bout.opponent_id == current_user.id),
            ),
            Bout.status.in_((PENDING, ACCEPTED, AWAITING_ADMIN, APPROVED)),
        )
        .order_by(Bout.id.desc())
    )
    if existing_active is not None:
        updated = False
        if payload.location:
            existing_active.location = payload.location
            updated = True
        if payload.venue_name:
            existing_active.venue_name = payload.venue_name
            updated = True
        if payload.scheduled_at is not None:
            existing_active.scheduled_at = payload.scheduled_at
            updated = True
        if payload.notes:
            existing_active.notes = payload.notes
            updated = True
        if updated and not payload.auto_accept:
            loc_text = existing_active.venue_name or existing_active.location or "Lokasi Bebas"
            note_text = existing_active.notes or "Jadwal diperbarui"
            db.add(
                Message(
                    sender_id=current_user.id,
                    receiver_id=opponent.id,
                    bout_id=existing_active.id,
                    content=f"📅 Jadwal Sparring Diperbarui: {loc_text} · {note_text}",
                    is_read=False,
                )
            )
            db.commit()
            db.refresh(existing_active)
        return _preload_fighters(db, existing_active)

    weight_class = weight_class_for(current_user.weight_kg) or weight_class_for(opponent.weight_kg)

    bout = Bout(
        challenger_id=current_user.id,
        opponent_id=opponent.id,
        location=payload.location or current_user.city or opponent.city,
        venue_name=payload.venue_name,
        weight_class=weight_class,
        status=ACCEPTED if payload.auto_accept else PENDING,
        opponent_accepted=bool(payload.auto_accept),
        proposed_at=datetime.utcnow(),
        scheduled_at=payload.scheduled_at,
        notes=payload.notes,
        deposit_amount=50000,
        challenger_deposit_paid=False,
        opponent_deposit_paid=False,
    )
    db.add(bout)
    db.commit()
    db.refresh(bout)

    if not payload.auto_accept:
        loc_text = bout.venue_name or bout.location or "Lokasi Bebas"
        note_text = bout.notes or "Menunggu konfirmasi lawan"
        db.add(
            Message(
                sender_id=current_user.id,
                receiver_id=opponent.id,
                bout_id=bout.id,
                content=f"📅 Ajuan Jadwal Sparring: {loc_text} · {note_text}",
                is_read=False,
            )
        )
        db.commit()

    return _preload_fighters(db, bout)


@router.get("/", response_model=list[BoutOut])
def list_bouts(
    status_filter: str | None = Query(default=None, alias="status"),
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """FR-016 & FR-018: Melihat daftar riwayat/jadwal pertandingan."""
    if current_user.role == "admin":
        stmt = select(Bout)
    else:
        stmt = select(Bout).where(
            or_(Bout.challenger_id == current_user.id, Bout.opponent_id == current_user.id)
        )

    if status_filter:
        stmt = stmt.where(Bout.status == status_filter)

    bouts = db.scalars(stmt.order_by(Bout.id.desc())).all()
    for b in bouts:
        _preload_fighters(db, b)
    return bouts


@router.get("/{bout_id}", response_model=BoutOut)
def get_bout(
    bout_id: int,
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Mendapatkan detail pertandingan."""
    bout = db.get(Bout, bout_id)
    if bout is None:
        raise HTTPException(404, "Bout tidak ditemukan")
    if current_user.role != "admin" and current_user.id not in (bout.challenger_id, bout.opponent_id):
        raise HTTPException(403, "Akses ditolak")
    return _preload_fighters(db, bout)


@router.post("/{bout_id}/accept", response_model=BoutOut)
def accept_bout(
    bout_id: int,
    payload: BoutAccept,
    current_user: Fighter = Depends(require_active_fighter),
    db: Session = Depends(get_db),
):
    """FR-012 & FR-014: Lawan menyetujui tantangan & jadwal pertandingan."""
    bout = db.get(Bout, bout_id)
    if bout is None:
        raise HTTPException(404, "Bout tidak ditemukan")
    if current_user.id != bout.opponent_id:
        raise HTTPException(403, "Hanya lawan yang ditantang yang bisa menyetujui bout")
    if bout.status != PENDING:
        raise HTTPException(400, "Bout tidak dalam status pending proposal")

    bout.opponent_accepted = True
    bout.status = ACCEPTED
    if payload.scheduled_at:
        bout.scheduled_at = payload.scheduled_at
    if payload.notes:
        bout.notes = f"{bout.notes or ''}\nLawan: {payload.notes}".strip()

    db.add(
        Message(
            sender_id=current_user.id,
            receiver_id=bout.challenger_id,
            bout_id=bout.id,
            content="✅ Jadwal sparring diterima! Silakan lanjutkan pembayaran deposit untuk membuka chat penuh.",
            is_read=False,
        )
    )
    db.commit()
    db.refresh(bout)
    return _preload_fighters(db, bout)


@router.post("/{bout_id}/deposit", response_model=BoutOut)
def pay_deposit(
    bout_id: int,
    payload: BoutDeposit,
    current_user: Fighter = Depends(require_active_fighter),
    db: Session = Depends(get_db),
):
    """FR-013: Melakukan Deposit Escrow Pertandingan."""
    bout = db.get(Bout, bout_id)
    if bout is None:
        raise HTTPException(404, "Bout tidak ditemukan")
    if current_user.id not in (bout.challenger_id, bout.opponent_id):
        raise HTTPException(403, "Bukan peserta dalam bout ini")
    if bout.status == PENDING and not bout.opponent_accepted:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Menunggu persetujuan lawan terlebih dahulu sebelum membayar deposit",
        )

    if current_user.id == bout.challenger_id:
        bout.challenger_deposit_paid = True
    elif current_user.id == bout.opponent_id:
        bout.opponent_deposit_paid = True

    # Jika kedua belah pihak sudah melunasi deposit (atau opponent sudah accept)
    if bout.challenger_deposit_paid and bout.opponent_deposit_paid:
        bout.status = APPROVED
        bout.verified_at = datetime.utcnow()
    elif bout.status == PENDING and bout.challenger_deposit_paid:
        # Penantang sudah bayar jaminan
        pass

    db.commit()
    db.refresh(bout)
    return _preload_fighters(db, bout)


@router.post("/{bout_id}/approve", response_model=BoutOut)
def approve_bout(
    bout_id: int,
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """FR-019: Admin memverifikasi dan menyetujui pertandingan."""
    if current_user.role != "admin":
        raise HTTPException(status_code=403, detail="Hanya admin yang bisa memverifikasi bout")

    bout = db.get(Bout, bout_id)
    if bout is None:
        raise HTTPException(404, "Bout tidak ditemukan")

    bout.status = APPROVED
    bout.verified_by = current_user.id
    bout.verified_at = datetime.utcnow()
    bout.rejection_reason = None
    db.commit()
    db.refresh(bout)
    return _preload_fighters(db, bout)


def _auto_refund_escrow(
    db: Session,
    bout: Bout,
    reason: str,
    no_show_fighter_id: int | None = None,
) -> None:
    """Otomatis mengembalikan dana jaminan (escrow) ke rekening/e-wallet petarung.

    Jika `no_show_fighter_id` diisi (salah satu mangkir):
    - Pihak mangkir hanya dikembalikan 50% (Rp25.000)
    - Korban yang hadir mendapat 100% depositnya + 50% kompensasi (Rp75.000)
    """
    if bout.escrow_refunded:
        return
    if not bout.challenger_deposit_paid and not bout.opponent_deposit_paid:
        return

    base = bout.deposit_amount or 50000
    challenger = db.get(Fighter, bout.challenger_id)
    opponent = db.get(Fighter, bout.opponent_id)
    targets = []

    if no_show_fighter_id and no_show_fighter_id in (bout.challenger_id, bout.opponent_id):
        bout.no_show_fighter_id = no_show_fighter_id
        absent_amt = base // 2
        comp_amt = base - absent_amt
        for fighter, paid in ((challenger, bout.challenger_deposit_paid), (opponent, bout.opponent_deposit_paid)):
            if not paid or not fighter:
                continue
            dest = f"{fighter.payout_method or 'Rekening/E-Wallet'} {fighter.payout_account or '(profil)'}".strip()
            if fighter.id == no_show_fighter_id:
                targets.append(f"{fighter.username} (No-Show 50%): Rp{absent_amt:,} -> {dest}".replace(",", "."))
            else:
                victim_amt = base + (comp_amt if (bout.challenger_deposit_paid and bout.opponent_deposit_paid) else 0)
                targets.append(f"{fighter.username} (Korban Hadir): Rp{victim_amt:,} -> {dest}".replace(",", "."))
    else:
        for fighter, paid in ((challenger, bout.challenger_deposit_paid), (opponent, bout.opponent_deposit_paid)):
            if not paid or not fighter:
                continue
            dest = f"{fighter.payout_method or 'Rekening/E-Wallet'} {fighter.payout_account or '(profil)'}".strip()
            targets.append(f"{fighter.username}: Rp{base:,} -> {dest}".replace(",", "."))

    bout.escrow_refunded = True
    bout.refunded_at = datetime.utcnow()
    bout.refund_notes = f"{reason} ({'; '.join(targets)})" if targets else reason


@router.post("/{bout_id}/reject", response_model=BoutOut)
def reject_bout(
    bout_id: int,
    payload: BoutAction,
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """FR-019 & FR-014: Batalkan / tolak pertandingan (Admin atau Peserta)."""
    bout = db.get(Bout, bout_id)
    if bout is None:
        raise HTTPException(404, "Bout tidak ditemukan")

    is_admin = current_user.role == "admin"
    is_participant = current_user.id in (bout.challenger_id, bout.opponent_id)

    if not is_admin and not is_participant:
        raise HTTPException(403, "Tidak berhak membatalkan bout ini")

    bout.status = REJECTED if is_admin else CANCELLED
    if is_admin:
        bout.verified_by = current_user.id
        bout.verified_at = datetime.utcnow()
    bout.rejection_reason = payload.rejection_reason or "Dibatalkan oleh pengguna"
    _auto_refund_escrow(
        db,
        bout,
        "Auto-refund No-Show (50% / 150%)" if payload.no_show_fighter_id else "Auto-refund laga dibatalkan/ditolak",
        no_show_fighter_id=payload.no_show_fighter_id,
    )
    db.commit()
    db.refresh(bout)
    return _preload_fighters(db, bout)


@router.post("/{bout_id}/result", response_model=BoutOut)
def submit_bout_result(
    bout_id: int,
    payload: BoutResultSubmit,
    current_user: Fighter = Depends(require_active_fighter),
    db: Session = Depends(get_db),
):
    """FR-007 & FR-017: Menentukan Hasil Pertandingan & Memberikan Rating."""
    bout = db.get(Bout, bout_id)
    if bout is None:
        raise HTTPException(404, "Bout tidak ditemukan")

    is_admin = current_user.role == "admin"
    is_participant = current_user.id in (bout.challenger_id, bout.opponent_id)
    if not is_admin and not is_participant:
        raise HTTPException(403, "Tidak berhak mengirimkan hasil pertandingan")

    prev_status = bout.status
    prev_winner_id = bout.winner_id
    prev_method = bout.result_method or ""

    bout.winner_id = payload.winner_id
    bout.result_method = payload.result_method
    bout.result_round = payload.result_round
    bout.result_notes = payload.result_notes
    bout.status = COMPLETED
    _auto_refund_escrow(db, bout, "Auto-refund laga selesai")

    # Simpan rating sportivitas jika ada
    if payload.sportsmanship_rating:
        if current_user.id == bout.challenger_id:
            bout.rating_opponent = payload.sportsmanship_rating
        elif current_user.id == bout.opponent_id:
            bout.rating_challenger = payload.sportsmanship_rating

    # Perbarui rekor kemenangan/kekalahan petarung (jika admin mengoreksi hasil sengketa, batalkan rekor lama dulu)
    challenger = db.get(Fighter, bout.challenger_id)
    opponent = db.get(Fighter, bout.opponent_id)
    if challenger and opponent:
        if prev_status == COMPLETED:
            if prev_winner_id == challenger.id:
                challenger.wins = max(0, challenger.wins - 1)
                opponent.losses = max(0, opponent.losses - 1)
            elif prev_winner_id == opponent.id:
                opponent.wins = max(0, opponent.wins - 1)
                challenger.losses = max(0, challenger.losses - 1)
            elif prev_winner_id is None and "no contest" not in prev_method.lower():
                challenger.draws = max(0, challenger.draws - 1)
                opponent.draws = max(0, opponent.draws - 1)

        if payload.winner_id == challenger.id:
            challenger.wins += 1
            opponent.losses += 1
        elif payload.winner_id == opponent.id:
            opponent.wins += 1
            challenger.losses += 1
        elif payload.winner_id is None and "no contest" not in (payload.result_method or "").lower():
            challenger.draws += 1
            opponent.draws += 1

    db.commit()
    db.refresh(bout)
    return _preload_fighters(db, bout)


@router.post("/{bout_id}/no-contest", response_model=BoutOut)
def cancel_as_no_contest(
    bout_id: int,
    payload: BoutAction,
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Batalkan laga sebagai No Contest (NC) mis. berat badan lawan tidak sesuai.

    Rekor W-L-D kedua petarung tidak berubah dan deposit Rp50.000 dikembalikan
    ke masing-masing (biaya admin Rp5.000 tetap terpotong).
    """
    bout = db.get(Bout, bout_id)
    if bout is None:
        raise HTTPException(404, "Bout tidak ditemukan")

    is_admin = current_user.role == "admin"
    is_participant = current_user.id in (bout.challenger_id, bout.opponent_id)
    if not is_admin and not is_participant:
        raise HTTPException(403, "Tidak berhak membatalkan bout ini")

    reason = (
        payload.rejection_reason
        or "Berat badan tidak sesuai kesepakatan — Pertandingan dianggap No Contest (NC)"
    )
    bout.status = COMPLETED
    bout.winner_id = None
    bout.result_method = "No Contest (NC)"
    bout.result_notes = reason
    bout.rejection_reason = reason
    _auto_refund_escrow(
        db,
        bout,
        "No Contest (NC): Deposit Rp50.000 dikembalikan ke masing-masing (biaya admin Rp5.000 tetap terpotong)",
    )
    db.commit()
    db.refresh(bout)
    return _preload_fighters(db, bout)
