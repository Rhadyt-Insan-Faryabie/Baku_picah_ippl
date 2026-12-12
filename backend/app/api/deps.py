"""Shared FastAPI dependencies (authentication)."""
from datetime import datetime

from fastapi import Depends, HTTPException, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.core.security import decode_access_token
from app.models.fighter import Fighter

bearer_scheme = HTTPBearer(auto_error=False)


def get_current_user(
    credentials: HTTPAuthorizationCredentials | None = Depends(bearer_scheme),
    db: Session = Depends(get_db),
) -> Fighter:
    """Resolve the authenticated fighter from the bearer token."""
    unauthorized = HTTPException(
        status_code=status.HTTP_401_UNAUTHORIZED,
        detail="Token tidak valid atau sudah kedaluwarsa",
        headers={"WWW-Authenticate": "Bearer"},
    )

    if credentials is None:
        raise unauthorized

    subject = decode_access_token(credentials.credentials)
    if subject is None:
        raise unauthorized

    fighter = db.get(Fighter, int(subject)) if subject.isdigit() else None
    if fighter is None:
        raise unauthorized

    refresh_suspension_if_expired(fighter, db)

    if fighter.role != "admin":
        v_status = getattr(fighter, "verification_status", "Active")
        if v_status == "Banned":
            raise HTTPException(
                status_code=status.HTTP_403_FORBIDDEN,
                detail=f"Akun dibanned oleh admin: {fighter.rejection_reason or 'Melanggar aturan'}",
            )

    return fighter


def refresh_suspension_if_expired(fighter: Fighter, db: Session) -> None:
    """Automatically restore Active status when a temporary suspension expires."""
    if (
        getattr(fighter, "verification_status", "Active") == "Suspended"
        and getattr(fighter, "suspended_until", None) is not None
        and datetime.utcnow() >= fighter.suspended_until
    ):
        fighter.verification_status = "Active"
        fighter.suspended_until = None
        fighter.rejection_reason = None
        db.commit()
        db.refresh(fighter)


def require_active_fighter(
    current_user: Fighter = Depends(get_current_user),
) -> Fighter:
    """Block suspended fighters from performing actions."""
    if current_user.role != "admin" and getattr(current_user, "verification_status", "Active") == "Suspended":
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail=f"Akun sedang disuspend sementara: {current_user.rejection_reason or 'Melanggar aturan'}",
        )
    return current_user
