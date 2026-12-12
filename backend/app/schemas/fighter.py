"""Pydantic schemas for fighters and authentication."""
from datetime import datetime

from pydantic import BaseModel, EmailStr, Field


class FighterBase(BaseModel):
    username: str = Field(min_length=3, max_length=50)
    email: EmailStr
    full_name: str | None = None
    nickname: str | None = None
    phone: str | None = None
    city: str | None = None
    gym: str | None = None
    bio: str | None = None
    weight_kg: float | None = None
    height_cm: float | None = None
    martial_arts: list[str] | None = None
    payout_method: str | None = None
    payout_account: str | None = None
    profile_photo_url: str | None = None
    ktp_image_url: str | None = None


class FighterCreate(FighterBase):
    password: str = Field(min_length=6, max_length=128)


class FighterLogin(BaseModel):
    email: str = Field(..., description="Email atau username petarung")
    password: str


class GoogleAuthRequest(BaseModel):
    email: EmailStr | None = None
    full_name: str | None = None
    id_token: str | None = None


class FighterUpdate(BaseModel):
    """Partial profile update. Only provided fields are changed."""

    full_name: str | None = None
    nickname: str | None = None
    phone: str | None = None
    city: str | None = None
    gym: str | None = None
    bio: str | None = None
    weight_kg: float | None = None
    height_cm: float | None = None
    martial_arts: list[str] | None = None
    payout_method: str | None = None
    payout_account: str | None = None
    profile_photo_url: str | None = None
    ktp_image_url: str | None = None


class FighterOut(FighterBase):
    id: int
    role: str
    weight_class: str | None = None
    wins: int
    losses: int
    draws: int
    verification_status: str = "Awaiting Verification"
    rejection_reason: str | None = None
    suspended_until: datetime | None = None
    created_at: datetime

    model_config = {"from_attributes": True}


class FighterPublic(BaseModel):
    """Public view of a fighter, safe to expose to other fighters.

    Unlike FighterOut this omits the email address.
    """

    id: int
    username: str
    full_name: str | None = None
    nickname: str | None = None
    phone: str | None = None
    city: str | None = None
    gym: str | None = None
    bio: str | None = None
    weight_kg: float | None = None
    height_cm: float | None = None
    martial_arts: list[str] | None = None
    weight_class: str | None = None
    wins: int
    losses: int
    draws: int
    profile_photo_url: str | None = None
    ktp_image_url: str | None = None
    verification_status: str = "Awaiting Verification"
    rejection_reason: str | None = None
    suspended_until: datetime | None = None
    created_at: datetime

    model_config = {"from_attributes": True}


class Token(BaseModel):
    access_token: str
    token_type: str = "bearer"
    fighter: FighterOut


class RegisterPendingOut(BaseModel):
    message: str
    email: str
    requires_verification: bool = True
    email_sent: bool = True
    dev_otp: str | None = None


class VerifyEmailOtpRequest(BaseModel):
    email: str
    otp_code: str = Field(min_length=4, max_length=10)


class ResendOtpRequest(BaseModel):
    email: str


class ForgotPasswordRequest(BaseModel):
    email: str


class ResetPasswordOtpRequest(BaseModel):
    email: str
    otp_code: str = Field(min_length=4, max_length=10)
    new_password: str = Field(min_length=6, max_length=128)
