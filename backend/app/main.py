"""FIGHT Platform - Backend API entry point."""
from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from sqlalchemy import text

from app.api.routes import auth, bout, chat, fighter, master, match, payment, report
from app.core.database import Base, engine

# Ensure tables and incremental columns exist
try:
    Base.metadata.create_all(bind=engine)
    with engine.begin() as conn:
        for ddl in (
            "ALTER TABLE fighters ADD COLUMN payout_method VARCHAR(40) NULL",
            "ALTER TABLE fighters ADD COLUMN payout_account VARCHAR(80) NULL",
            "ALTER TABLE fighters ADD COLUMN phone VARCHAR(30) NULL",
            "ALTER TABLE fighters ADD COLUMN ktp_image_url LONGTEXT NULL",
            "ALTER TABLE fighters MODIFY COLUMN ktp_image_url LONGTEXT NULL",
            "ALTER TABLE fighters ADD COLUMN ktp_image_url TEXT NULL",
            "ALTER TABLE fighters ADD COLUMN profile_photo_url LONGTEXT NULL",
            "ALTER TABLE fighters ADD COLUMN profile_photo_url TEXT NULL",
            "ALTER TABLE fighters ADD COLUMN verification_status VARCHAR(30) NOT NULL DEFAULT 'Awaiting Verification'",
            "ALTER TABLE fighters ADD COLUMN rejection_reason TEXT NULL",
            "ALTER TABLE fighters ADD COLUMN suspended_until DATETIME NULL",
            "ALTER TABLE fighters ADD COLUMN nickname VARCHAR(60) NULL",
            "ALTER TABLE fighters ADD COLUMN gym VARCHAR(120) NULL",
            "ALTER TABLE fighters ADD COLUMN bio TEXT NULL",
            "ALTER TABLE fighters ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT 1",
            "ALTER TABLE fighters ADD COLUMN email_otp_code VARCHAR(10) NULL",
            "ALTER TABLE fighters ADD COLUMN email_otp_expires_at DATETIME NULL",
            "ALTER TABLE bouts ADD COLUMN escrow_refunded BOOLEAN NOT NULL DEFAULT 0",
            "ALTER TABLE bouts ADD COLUMN no_show_fighter_id INT NULL",
            "ALTER TABLE bouts ADD COLUMN refunded_at DATETIME NULL",
            "ALTER TABLE bouts ADD COLUMN refund_notes TEXT NULL",
        ):
            try:
                conn.execute(text(ddl))
            except Exception:
                pass
    with engine.begin() as conn:
        conn.execute(text("UPDATE bouts SET deposit_amount = 50000 WHERE deposit_amount != 50000"))
    # Auto-seed initial admin & sample fighters on a fresh cloud database
    from database.seeders.seed import seed
    seed()
except Exception:
    pass

app = FastAPI(
    title="FIGHT API",
    description="Fighter Matchmaking & Bout Scheduling System",
    version="0.1.0",
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=False,
    allow_methods=["*"],
    allow_headers=["*"],
)

app.include_router(auth.router, prefix="/api/auth", tags=["auth"])
app.include_router(fighter.router, prefix="/api/fighters", tags=["fighters"])
app.include_router(match.router, prefix="/api/match", tags=["match"])
app.include_router(bout.router, prefix="/api/bout", tags=["bout"])
app.include_router(chat.router, prefix="/api/chat", tags=["chat"])
app.include_router(report.router, prefix="/api/reports", tags=["reports"])
app.include_router(master.router, prefix="/api/master", tags=["master"])
app.include_router(payment.router, prefix="/api/payment", tags=["payment"])


@app.get("/health", tags=["health"])
def health_check():
    """Simple liveness probe."""
    return {"status": "ok", "service": "fight-api"}
