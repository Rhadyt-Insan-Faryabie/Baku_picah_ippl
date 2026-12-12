"""Fighter ORM model."""
from datetime import datetime

from sqlalchemy import JSON, Boolean, DateTime, Float, Integer, String, Text, func
from sqlalchemy.dialects.mysql import LONGTEXT
from sqlalchemy.orm import Mapped, mapped_column

from app.core.database import Base
from app.services.weight_class import weight_class_for


class Fighter(Base):
    __tablename__ = "fighters"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    username: Mapped[str] = mapped_column(String(50), unique=True, index=True)
    email: Mapped[str] = mapped_column(String(120), unique=True, index=True)
    password_hash: Mapped[str] = mapped_column(String(255))
    role: Mapped[str] = mapped_column(String(20), default="fighter")

    full_name: Mapped[str | None] = mapped_column(String(120), nullable=True)
    nickname: Mapped[str | None] = mapped_column(String(60), nullable=True)
    phone: Mapped[str | None] = mapped_column(String(30), nullable=True)
    city: Mapped[str | None] = mapped_column(String(100), nullable=True)
    gym: Mapped[str | None] = mapped_column(String(120), nullable=True)
    bio: Mapped[str | None] = mapped_column(Text, nullable=True)
    weight_kg: Mapped[float | None] = mapped_column(Float, nullable=True)
    height_cm: Mapped[float | None] = mapped_column(Float, nullable=True)

    # Background martial arts (e.g. ["Boxing", "BJJ"]). Rules are always MMA.
    martial_arts: Mapped[list[str] | None] = mapped_column(JSON, nullable=True)

    # Rekening Bank / E-Wallet untuk pembayaran & auto-refund escrow
    payout_method: Mapped[str | None] = mapped_column(String(40), nullable=True)
    payout_account: Mapped[str | None] = mapped_column(String(80), nullable=True)

    # Foto Profil publik (tampil di Discover & Profil) vs Foto KTP (khusus verifikasi Admin)
    profile_photo_url: Mapped[str | None] = mapped_column(
        Text().with_variant(LONGTEXT, "mysql"), nullable=True
    )
    ktp_image_url: Mapped[str | None] = mapped_column(
        Text().with_variant(LONGTEXT, "mysql"), nullable=True
    )

    # Status verifikasi identitas oleh admin (akun tetap aktif langsung saat daftar)
    verification_status: Mapped[str] = mapped_column(String(30), default="Awaiting Verification")
    rejection_reason: Mapped[str | None] = mapped_column(Text, nullable=True)
    suspended_until: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)
    email_verified: Mapped[bool] = mapped_column(Boolean, default=True)
    email_otp_code: Mapped[str | None] = mapped_column(String(10), nullable=True)
    email_otp_expires_at: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)

    wins: Mapped[int] = mapped_column(Integer, default=0)
    losses: Mapped[int] = mapped_column(Integer, default=0)
    draws: Mapped[int] = mapped_column(Integer, default=0)

    created_at: Mapped[datetime] = mapped_column(
        DateTime, server_default=func.now()
    )

    @property
    def weight_class(self) -> str | None:
        """MMA weight class derived from body weight."""
        return weight_class_for(self.weight_kg)

    @property
    def record(self) -> str:
        return f"{self.wins}-{self.losses}-{self.draws}"
