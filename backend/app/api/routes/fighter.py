"""Fighter profile routes."""
from fastapi import APIRouter, Depends, HTTPException, Query, status
from pydantic import BaseModel
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.api.deps import get_current_user, refresh_suspension_if_expired
from app.core.database import get_db
from app.models.fighter import Fighter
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
