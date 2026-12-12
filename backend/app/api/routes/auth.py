"""Authentication routes."""
from datetime import datetime, timedelta
import json
import re
import secrets
import urllib.parse
import urllib.request

from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy import func, or_, select
from sqlalchemy.orm import Session

from app.api.deps import get_current_user, refresh_suspension_if_expired
from app.core.config import settings
from app.core.database import get_db
from app.core.security import create_access_token, hash_password, verify_password
from app.models.fighter import Fighter
from app.schemas.fighter import (
    FighterCreate,
    FighterLogin,
    FighterOut,
    ForgotPasswordRequest,
    GoogleAuthRequest,
    RegisterPendingOut,
    ResendOtpRequest,
    ResetPasswordOtpRequest,
    Token,
    VerifyEmailOtpRequest,
)
from app.services.email_service import send_otp_email

router = APIRouter()


def _issue_email_otp(fighter: Fighter) -> str:
    otp = f"{secrets.randbelow(900000) + 100000}"
    fighter.email_otp_code = otp
    fighter.email_otp_expires_at = datetime.utcnow() + timedelta(minutes=10)
    return otp


@router.post("/register", response_model=RegisterPendingOut, status_code=status.HTTP_201_CREATED)
def register(payload: FighterCreate, db: Session = Depends(get_db)):
    """Register a new fighter account and send 6-digit email OTP via Brevo."""
    normalized_email = str(payload.email).strip().lower()
    normalized_username = payload.username.strip()

    existing_email = db.scalar(
        select(Fighter).where(func.lower(Fighter.email) == normalized_email)
    )
    if existing_email is not None and getattr(existing_email, "email_verified", True):
        raise HTTPException(
            status_code=status.HTTP_409_CONFLICT,
            detail="Email sudah terdaftar. Satu email hanya dapat digunakan untuk satu akun.",
        )

    existing_username = db.scalar(
        select(Fighter).where(func.lower(Fighter.username) == normalized_username.lower())
    )
    if existing_username is not None and (existing_email is None or existing_username.id != existing_email.id):
        raise HTTPException(
            status_code=status.HTTP_409_CONFLICT,
            detail="Username sudah digunakan. Pilih username lain.",
        )

    if existing_email is not None:
        fighter = existing_email
        fighter.username = normalized_username
        fighter.password_hash = hash_password(payload.password)
        fighter.full_name = payload.full_name or fighter.full_name
        fighter.email_verified = False
    else:
        fighter = Fighter(
            username=normalized_username,
            email=normalized_email,
            password_hash=hash_password(payload.password),
            full_name=payload.full_name,
            city=payload.city,
            weight_kg=payload.weight_kg,
            height_cm=payload.height_cm,
            martial_arts=payload.martial_arts,
            email_verified=False,
        )
        db.add(fighter)

    otp = _issue_email_otp(fighter)
    db.commit()
    db.refresh(fighter)

    sent, _ = send_otp_email(normalized_email, fighter.full_name or normalized_username, otp)
    return RegisterPendingOut(
        message=(
            f"Kode OTP telah dikirim ke {normalized_email}"
            if sent
            else f"Kode OTP dibuat untuk {normalized_email} (Brevo belum dikonfigurasi)"
        ),
        email=normalized_email,
        requires_verification=True,
        email_sent=sent,
        dev_otp=None if sent else otp,
    )


@router.post("/verify-email", response_model=Token)
def verify_email_otp(payload: VerifyEmailOtpRequest, db: Session = Depends(get_db)):
    """Verify 6-digit email OTP and issue access token."""
    normalized_email = payload.email.strip().lower()
    code = payload.otp_code.strip()

    fighter = db.scalar(select(Fighter).where(func.lower(Fighter.email) == normalized_email))
    if fighter is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Akun tidak ditemukan")

    if getattr(fighter, "email_verified", True):
        token = create_access_token(str(fighter.id))
        return Token(access_token=token, fighter=FighterOut.model_validate(fighter))

    if not fighter.email_otp_code or fighter.email_otp_code != code:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Kode OTP salah")

    if fighter.email_otp_expires_at is None or datetime.utcnow() > fighter.email_otp_expires_at:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Kode OTP sudah kedaluwarsa. Silakan kirim ulang kode baru.",
        )

    fighter.email_verified = True
    fighter.email_otp_code = None
    fighter.email_otp_expires_at = None
    db.commit()
    db.refresh(fighter)

    token = create_access_token(str(fighter.id))
    return Token(access_token=token, fighter=FighterOut.model_validate(fighter))


@router.post("/resend-otp", response_model=RegisterPendingOut)
def resend_email_otp(payload: ResendOtpRequest, db: Session = Depends(get_db)):
    """Resend a fresh 6-digit email OTP via Brevo."""
    normalized_email = payload.email.strip().lower()
    fighter = db.scalar(select(Fighter).where(func.lower(Fighter.email) == normalized_email))
    if fighter is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Email tidak ditemukan")

    if getattr(fighter, "email_verified", True):
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Email sudah terverifikasi")

    otp = _issue_email_otp(fighter)
    db.commit()

    sent, _ = send_otp_email(normalized_email, fighter.full_name or fighter.username, otp)
    return RegisterPendingOut(
        message=(
            f"Kode OTP baru telah dikirim ke {normalized_email}"
            if sent
            else f"Kode OTP baru dibuat untuk {normalized_email} (Brevo belum dikonfigurasi)"
        ),
        email=normalized_email,
        requires_verification=True,
        email_sent=sent,
        dev_otp=None if sent else otp,
    )


@router.post("/forgot-password", response_model=RegisterPendingOut)
def forgot_password(payload: ForgotPasswordRequest, db: Session = Depends(get_db)):
    """Send 6-digit password reset OTP to the fighter's registered email via Brevo."""
    normalized_email = payload.email.strip().lower()
    fighter = db.scalar(select(Fighter).where(func.lower(Fighter.email) == normalized_email))
    if fighter is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Email tidak terdaftar")

    otp = _issue_email_otp(fighter)
    db.commit()

    sent, _ = send_otp_email(normalized_email, fighter.full_name or fighter.username, otp)
    return RegisterPendingOut(
        message=(
            f"Kode OTP reset password telah dikirim ke {normalized_email}"
            if sent
            else f"Kode OTP reset password dibuat untuk {normalized_email} (Brevo belum dikonfigurasi)"
        ),
        email=normalized_email,
        requires_verification=True,
        email_sent=sent,
        dev_otp=None if sent else otp,
    )


@router.post("/reset-password")
def reset_password_with_otp(payload: ResetPasswordOtpRequest, db: Session = Depends(get_db)):
    """Verify 6-digit OTP and update fighter password."""
    normalized_email = payload.email.strip().lower()
    code = payload.otp_code.strip()

    fighter = db.scalar(select(Fighter).where(func.lower(Fighter.email) == normalized_email))
    if fighter is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Akun tidak ditemukan")

    if not fighter.email_otp_code or fighter.email_otp_code != code:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Kode OTP salah")

    if fighter.email_otp_expires_at is None or datetime.utcnow() > fighter.email_otp_expires_at:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Kode OTP sudah kedaluwarsa. Silakan minta kode baru.",
        )

    fighter.password_hash = hash_password(payload.new_password.strip())
    fighter.email_verified = True
    fighter.email_otp_code = None
    fighter.email_otp_expires_at = None
    db.commit()
    return {"message": "Password berhasil diubah. Silakan login dengan password baru."}


def _unique_username_from_email(db: Session, email: str) -> str:
    base = re.sub(r"[^a-zA-Z0-9_]", "_", email.split("@", 1)[0]).strip("_").lower()
    if len(base) < 3:
        base = f"fighter_{base or 'user'}"
    base = base[:36]
    candidate = base
    suffix = 1
    while db.scalar(select(Fighter).where(func.lower(Fighter.username) == candidate.lower())) is not None:
        candidate = f"{base}_{suffix}"
        suffix += 1
    return candidate


@router.post("/google", response_model=Token)
def login_with_google(payload: GoogleAuthRequest, db: Session = Depends(get_db)):
    """Authenticate or register a fighter using a Gmail / Google account (1 email = 1 account)."""
    verified_email = str(payload.email).strip().lower() if payload.email else ""
    verified_name = (payload.full_name or "").strip()

    if settings.google_client_id:
        if not payload.id_token:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Google ID token diperlukan untuk verifikasi.",
            )
        try:
            url = "https://oauth2.googleapis.com/tokeninfo?id_token=" + urllib.parse.quote(payload.id_token)
            with urllib.request.urlopen(url, timeout=5) as resp:
                info = json.loads(resp.read().decode())
        except Exception as exc:
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail=f"Token Google tidak valid: {exc}",
            )
        if info.get("aud") != settings.google_client_id:
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail="Google Client ID tidak cocok.",
            )
        verified_email = str(info.get("email", "")).strip().lower()
        verified_name = verified_name or str(info.get("name", "")).strip()

    if not verified_email or "@" not in verified_email:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Alamat email Google/Gmail tidak valid.",
        )

    fighter = db.scalar(select(Fighter).where(func.lower(Fighter.email) == verified_email))
    if fighter is None:
        username = _unique_username_from_email(db, verified_email)
        fighter = Fighter(
            username=username,
            email=verified_email,
            password_hash=hash_password(secrets.token_urlsafe(24)),
            full_name=verified_name or username.replace("_", " ").title(),
            email_verified=True,
        )
        db.add(fighter)
        db.commit()
        db.refresh(fighter)
    elif not getattr(fighter, "email_verified", True):
        fighter.email_verified = True
        fighter.email_otp_code = None
        fighter.email_otp_expires_at = None
        db.commit()
        db.refresh(fighter)

    token = create_access_token(str(fighter.id))
    return Token(access_token=token, fighter=FighterOut.model_validate(fighter))


@router.post("/login", response_model=Token)
def login(payload: FighterLogin, db: Session = Depends(get_db)):
    """Authenticate a fighter via email or username and issue an access token."""
    identifier = payload.email.strip().lower()
    password = payload.password.strip()

    stmt = select(Fighter).where(
        or_(
            func.lower(Fighter.email) == identifier,
            func.lower(Fighter.username) == identifier,
        )
    )
    fighter = db.scalar(stmt)
    if fighter is None or not verify_password(password, fighter.password_hash):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Email atau password salah",
        )
    if not getattr(fighter, "email_verified", True):
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Email belum diverifikasi. Masukkan kode OTP yang dikirim ke emailmu.",
        )

    refresh_suspension_if_expired(fighter, db)

    v_status = getattr(fighter, "verification_status", "Active")
    if v_status == "Banned":
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail=f"Akun dibanned oleh admin: {fighter.rejection_reason or 'Melanggar aturan'}",
        )

    token = create_access_token(str(fighter.id))
    return Token(access_token=token, fighter=FighterOut.model_validate(fighter))


def _unique_username_from_email(db: Session, email: str) -> str:
    base = re.sub(r"[^a-zA-Z0-9_]", "_", email.split("@", 1)[0]).strip("_").lower()
    if len(base) < 3:
        base = f"fighter_{base or 'user'}"
    base = base[:36]
    candidate = base
    suffix = 1
    while db.scalar(select(Fighter).where(func.lower(Fighter.username) == candidate.lower())) is not None:
        candidate = f"{base}_{suffix}"
        suffix += 1
    return candidate


@router.post("/google", response_model=Token)
def login_with_google(payload: GoogleAuthRequest, db: Session = Depends(get_db)):
    """Authenticate or register a fighter using a Gmail / Google account (1 email = 1 account)."""
    verified_email = str(payload.email).strip().lower() if payload.email else ""
    verified_name = (payload.full_name or "").strip()

    if settings.google_client_id:
        if not payload.id_token:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Google ID token diperlukan untuk verifikasi.",
            )
        try:
            url = "https://oauth2.googleapis.com/tokeninfo?id_token=" + urllib.parse.quote(payload.id_token)
            with urllib.request.urlopen(url, timeout=5) as resp:
                info = json.loads(resp.read().decode())
        except Exception as exc:
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail=f"Token Google tidak valid: {exc}",
            )
        if info.get("aud") != settings.google_client_id:
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail="Google Client ID tidak cocok.",
            )
        verified_email = str(info.get("email", "")).strip().lower()
        verified_name = verified_name or str(info.get("name", "")).strip()

    if not verified_email or "@" not in verified_email:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Alamat email Google/Gmail tidak valid.",
        )

    fighter = db.scalar(select(Fighter).where(func.lower(Fighter.email) == verified_email))
    if fighter is None:
        username = _unique_username_from_email(db, verified_email)
        fighter = Fighter(
            username=username,
            email=verified_email,
            password_hash=hash_password(secrets.token_urlsafe(24)),
            full_name=verified_name or username.replace("_", " ").title(),
            email_verified=True,
        )
        db.add(fighter)
        db.commit()
        db.refresh(fighter)
    elif not getattr(fighter, "email_verified", True):
        fighter.email_verified = True
        fighter.email_otp_code = None
        fighter.email_otp_expires_at = None
        db.commit()
        db.refresh(fighter)

    token = create_access_token(str(fighter.id))
    return Token(access_token=token, fighter=FighterOut.model_validate(fighter))


@router.get("/me", response_model=FighterOut)
def me(current_user: Fighter = Depends(get_current_user)):
    """Return the current authenticated fighter profile."""
    return current_user
