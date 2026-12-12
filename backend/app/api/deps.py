"""Shared FastAPI dependencies (authentication)."""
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

    if fighter.role != "admin":
        v_status = getattr(fighter, "verification_status", "Active")
        if v_status == "Banned":
            raise HTTPException(
                status_code=status.HTTP_403_FORBIDDEN,
                detail=f"Akun dibanned oleh admin: {fighter.rejection_reason or 'Melanggar aturan'}",
            )
        if v_status == "Suspended":
            raise HTTPException(
                status_code=status.HTTP_403_FORBIDDEN,
                detail=f"Akun sedang disuspend sementara oleh admin: {fighter.rejection_reason or 'Melanggar aturan'}",
            )

    return fighter
