"""Fighter profile routes."""
from fastapi import APIRouter, Depends, HTTPException, Query, status
from pydantic import BaseModel, Field
from sqlalchemy import or_, select
from sqlalchemy.orm import Session

from app.api.deps import get_current_user, refresh_suspension_if_expired
from app.core.database import get_db
from app.core.security import hash_password
from app.models.bout import Bout
from app.models.fighter import Fighter
from app.models.message import Message
from app.models.report import Report
from app.models.swipe import Swipe
from app.schemas.fighter import FighterOut, FighterPublic, FighterUpdate

router = APIRouter()


@router.get("/me", response_model=FighterOut)
def get_my_profile(current_user: Fighter = Depends(get_current_user)):
    """Return the current fighter's profile (FR-003)."""
    return current_user


@router.put("/me", response_model=FighterOut)
def update_my_profile(
    payload: FighterUpdate,
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Update the current fighter's profile fields (FR-003)."""
    data = payload.model_dump(exclude_unset=True)
    for field, value in data.items():
        setattr(current_user, field, value)

    db.add(current_user)
    db.commit()
    db.refresh(current_user)
    return current_user


@router.delete("/me", status_code=status.HTTP_200_OK)
def delete_my_profile(
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """FR-004: Menghapus Data Diri Petarung."""
    db.delete(current_user)
    db.commit()
    return {"message": "Akun dan data diri petarung berhasil dihapus"}


@router.get("/list", response_model=list[FighterPublic])
def list_fighters(
    limit: int = Query(default=100, ge=1, le=200),
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    fighters = db.scalars(
        select(Fighter)
        .where(Fighter.role == "fighter")
        .order_by(Fighter.full_name, Fighter.username)
    ).all()
    for f in fighters:
        refresh_suspension_if_expired(f, db)
    return fighters


@router.get("/admin-list", response_model=list[FighterOut])
def admin_list_fighters(
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Admin-only complete fighter data including email and payout account."""
    if current_user.role != "admin":
        raise HTTPException(status_code=403, detail="Hanya admin yang dapat mengakses data lengkap petarung")
    fighters = db.scalars(
        select(Fighter)
        .where(Fighter.role == "fighter")
        .order_by(Fighter.id.desc())
    ).all()
    return fighters


@router.get("/leaderboard", response_model=list[FighterPublic])
def get_leaderboard(
    limit: int = Query(default=50, ge=1, le=100),
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Return fighters ranked by wins descending, losses ascending."""
    fighters = db.scalars(
        select(Fighter)
        .where(
            Fighter.role == "fighter",
            Fighter.verification_status.notin_(["Banned"]),
        )
        .order_by(Fighter.wins.desc(), Fighter.draws.desc(), Fighter.losses.asc(), Fighter.id.asc())
        .limit(limit)
    ).all()
    return fighters


@router.get("/{fighter_id}", response_model=FighterPublic)
def get_fighter_detail(
    fighter_id: int,
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """FR-006: Melihat Profil Lawan secara detail."""
    fighter = db.get(Fighter, fighter_id)
    if not fighter:
        raise HTTPException(404, "Petarung tidak ditemukan")
    return fighter


class BanFighterRequest(BaseModel):
    reason: str = "Melanggar aturan komunitas Baku Picah."


@router.post("/{fighter_id}/ban", response_model=FighterPublic)
def ban_fighter(
    fighter_id: int,
    payload: BanFighterRequest,
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Admin bans a fighter account with a reason."""
    if current_user.role != "admin":
        raise HTTPException(status_code=403, detail="Hanya admin yang dapat mem-ban fighter")
    fighter = db.get(Fighter, fighter_id)
    if not fighter:
        raise HTTPException(status_code=404, detail="Petarung tidak ditemukan")
    fighter.verification_status = "Banned"
    fighter.suspended_until = None
    fighter.rejection_reason = payload.reason
    db.commit()
    db.refresh(fighter)
    return fighter


@router.post("/{fighter_id}/unban", response_model=FighterPublic)
def unban_fighter(
    fighter_id: int,
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Admin unbans a fighter account and restores Active status."""
    if current_user.role != "admin":
        raise HTTPException(status_code=403, detail="Hanya admin yang dapat membuka ban fighter")
    fighter = db.get(Fighter, fighter_id)
    if not fighter:
        raise HTTPException(status_code=404, detail="Petarung tidak ditemukan")
    fighter.verification_status = "Active"
    fighter.suspended_until = None
    fighter.rejection_reason = None
    db.commit()
    db.refresh(fighter)
    return fighter


class AdminResetPasswordRequest(BaseModel):
    new_password: str = Field(min_length=6, max_length=128)


@router.post("/{fighter_id}/reset-password")
def admin_reset_password(
    fighter_id: int,
    payload: AdminResetPasswordRequest,
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Admin resets a fighter's password so they can log in with a new password."""
    if current_user.role != "admin":
        raise HTTPException(status_code=403, detail="Hanya admin yang dapat mereset password")
    fighter = db.get(Fighter, fighter_id)
    if not fighter:
        raise HTTPException(status_code=404, detail="Petarung tidak ditemukan")
    fighter.password_hash = hash_password(payload.new_password.strip())
    db.commit()
    return {
        "message": f"Password {fighter.full_name or fighter.username} berhasil diperbarui",
        "new_password": payload.new_password.strip(),
    }


@router.delete("/{fighter_id}", status_code=status.HTTP_200_OK)
def admin_delete_fighter(
    fighter_id: int,
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Admin permanently deletes a fighter account and related records."""
    if current_user.role != "admin":
        raise HTTPException(status_code=403, detail="Hanya admin yang dapat menghapus akun")
    fighter = db.get(Fighter, fighter_id)
    if not fighter:
        raise HTTPException(status_code=404, detail="Petarung tidak ditemukan")
    if fighter.role == "admin":
        raise HTTPException(status_code=400, detail="Akun admin tidak dapat dihapus")

    for s in db.scalars(select(Swipe).where(or_(Swipe.actor_id == fighter_id, Swipe.target_id == fighter_id))).all():
        db.delete(s)
    for m in db.scalars(select(Message).where(or_(Message.sender_id == fighter_id, Message.receiver_id == fighter_id))).all():
        db.delete(m)
    for r in db.scalars(select(Report).where(or_(Report.reporter_id == fighter_id, Report.target_id == fighter_id))).all():
        db.delete(r)
    for b in db.scalars(select(Bout).where(or_(Bout.challenger_id == fighter_id, Bout.opponent_id == fighter_id))).all():
        db.delete(b)

    db.delete(fighter)
    db.commit()
    return {"message": f"Akun {fighter.full_name or fighter.username} berhasil dihapus permanen"}
