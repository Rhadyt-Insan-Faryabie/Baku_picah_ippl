"""Seed the database with an initial admin account and sample fighters.

Usage (from the backend directory):

    python database/seeders/seed.py

Safe to run multiple times: existing records are left untouched.
"""
import sys
from pathlib import Path

# Make the backend package root importable when run as a plain script.
sys.path.append(str(Path(__file__).resolve().parents[2]))

from sqlalchemy import select  # noqa: E402

from app.core.database import SessionLocal  # noqa: E402
from app.core.security import hash_password  # noqa: E402
from app.models.fighter import Fighter  # noqa: E402

SEED_FIGHTERS = [
    {
        "username": "admin",
        "email": "admin@bakupicah.id",
        "password": "admin123",
        "role": "admin",
        "full_name": "Administrator",
    },
    {
        "username": "rambo",
        "email": "rambo@example.com",
        "password": "fighter123",
        "role": "fighter",
        "full_name": "Rambo Sitorus",
        "phone": "081210027158",
        "payout_method": "DANA",
        "payout_account": "081234567890",
        "city": "Bandung",
        "weight_kg": 66.5,
        "height_cm": 172,
        "martial_arts": ["Boxing", "BJJ"],
        "wins": 8,
        "losses": 2,
        "draws": 1,
    },
    {
        "username": "dedi",
        "email": "dedi@example.com",
        "password": "fighter123",
        "role": "fighter",
        "full_name": 'Dedi "Si Petir"',
        "phone": "081210040737",
        "payout_method": "GoPay",
        "payout_account": "081210040737",
        "city": "Jakarta",
        "weight_kg": 67.0,
        "height_cm": 174,
        "martial_arts": ["Muay Thai", "Wrestling"],
        "wins": 7,
        "losses": 3,
        "draws": 0,
    },
    {
        "username": "yoga",
        "email": "yoga@example.com",
        "password": "fighter123",
        "role": "fighter",
        "full_name": "Yoga Pratama",
        "phone": "081210135790",
        "payout_method": "BCA",
        "payout_account": "7700123450",
        "city": "Bandung",
        "weight_kg": 65.0,
        "height_cm": 170,
        "martial_arts": ["BJJ", "Wrestling"],
        "wins": 5,
        "losses": 2,
        "draws": 0,
    },
    {
        "username": "joni",
        "email": "joni@example.com",
        "password": "fighter123",
        "role": "fighter",
        "full_name": "Joni Harahap",
        "phone": "081210149369",
        "payout_method": "BNI",
        "payout_account": "7700135795",
        "city": "Jakarta",
        "weight_kg": 75.0,
        "height_cm": 178,
        "martial_arts": ["Muay Thai", "Boxing"],
        "wins": 10,
        "losses": 4,
        "draws": 0,
    },
    {
        "username": "budi",
        "email": "budi@example.com",
        "password": "fighter123",
        "role": "fighter",
        "full_name": "Budi Santoso",
        "phone": "081210162948",
        "payout_method": "BRI",
        "payout_account": "7700148140",
        "city": "Surabaya",
        "weight_kg": 70.0,
        "height_cm": 175,
        "martial_arts": ["Pencak Silat", "Kickboxing"],
        "wins": 6,
        "losses": 3,
        "draws": 1,
    },
    {
        "username": "sinta",
        "email": "sinta@example.com",
        "password": "fighter123",
        "role": "fighter",
        "full_name": "Sinta Dewi",
        "phone": "081210176527",
        "payout_method": "Mandiri",
        "payout_account": "7700160485",
        "city": "Bandung",
        "weight_kg": 60.5,
        "height_cm": 165,
        "martial_arts": ["BJJ", "Boxing"],
        "wins": 4,
        "losses": 1,
        "draws": 0,
    },
    {
        "username": "reni",
        "email": "reni@gmail.com",
        "password": "fighter123",
        "role": "fighter",
        "full_name": "Reni Si Tinju Petir",
        "phone": "081210095053",
        "payout_method": "OVO",
        "payout_account": "081210095053",
        "city": "Surabaya",
        "weight_kg": 71.0,
        "height_cm": 172,
        "martial_arts": ["Pencak Silat", "Kickboxing"],
        "wins": 0,
        "losses": 0,
        "draws": 0,
    },
    {
        "username": "raditinsan06",
        "email": "raditinsan06@gmail.com",
        "password": "fighter123",
        "role": "fighter",
        "full_name": "Radit",
        "phone": "081210190106",
        "payout_method": "DANA",
        "payout_account": "081210190106",
        "city": "Yogyakarta",
        "weight_kg": 69.0,
        "height_cm": 170,
        "martial_arts": ["Pencak Silat"],
        "wins": 0,
        "losses": 0,
        "draws": 0,
    },
    {
        "username": "dilan",
        "email": "dilan@gmail.com",
        "password": "fighter123",
        "role": "fighter",
        "full_name": "Dilan",
        "phone": "081210203685",
        "payout_method": "GoPay",
        "payout_account": "081210203685",
        "city": "Bogor",
        "weight_kg": 85.0,
        "height_cm": 175,
        "martial_arts": ["Pencak Silat"],
        "wins": 2,
        "losses": 1,
        "draws": 0,
    },
    {
        "username": "alex",
        "email": "alex@gmail.com",
        "password": "fighter123",
        "role": "fighter",
        "full_name": "Alex",
        "phone": "081210217264",
        "payout_method": "OVO",
        "payout_account": "081210217264",
        "city": "Surabaya",
        "weight_kg": 77.0,
        "height_cm": 174,
        "martial_arts": ["BJJ", "Wrestling"],
        "wins": 0,
        "losses": 0,
        "draws": 0,
    },
    {
        "username": "acok",
        "email": "acok@gmail.com",
        "password": "fighter123",
        "role": "fighter",
        "full_name": "Acok",
        "phone": "081210230843",
        "payout_method": "BCA",
        "payout_account": "7700209865",
        "city": "Semarang",
        "weight_kg": 89.0,
        "height_cm": 172,
        "martial_arts": ["BJJ"],
        "wins": 0,
        "losses": 0,
        "draws": 0,
    },
]



def seed() -> None:
    db = SessionLocal()
    try:
        created = 0
        for entry in SEED_FIGHTERS:
            data = {**entry}
            exists = db.scalar(
                select(Fighter).where(Fighter.email == data["email"])
            )
            if exists is not None:
                continue

            password = data.pop("password")
            fighter = Fighter(**data, password_hash=hash_password(password))
            db.add(fighter)
            created += 1

        db.commit()
        print(f"Seeding complete. {created} account(s) created.")
    finally:
        db.close()


if __name__ == "__main__":
    seed()
