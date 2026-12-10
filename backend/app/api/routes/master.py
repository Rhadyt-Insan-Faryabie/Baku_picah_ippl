"""Master data routes for weight classes and neutral locations (FR-022, FR-023)."""
from typing import List
from fastapi import APIRouter
from pydantic import BaseModel

router = APIRouter(tags=["Master Data"])


class WeightClassItem(BaseModel):
    id: int
    name: str
    maxKg: float


class LocationItem(BaseModel):
    id: int
    name: str
    city: str
    address: str
    is_neutral: bool = True


# In-memory store with full initial seeding
_WEIGHT_CLASSES: List[dict] = [
    {"id": 1, "name": "Strawweight", "maxKg": 52.2},
    {"id": 2, "name": "Flyweight", "maxKg": 56.7},
    {"id": 3, "name": "Bantamweight", "maxKg": 61.2},
    {"id": 4, "name": "Featherweight", "maxKg": 65.8},
    {"id": 5, "name": "Lightweight", "maxKg": 70.3},
    {"id": 6, "name": "Welterweight", "maxKg": 77.1},
    {"id": 7, "name": "Middleweight", "maxKg": 83.9},
    {"id": 8, "name": "Light Heavyweight", "maxKg": 93.0},
    {"id": 9, "name": "Heavyweight", "maxKg": 120.2},
]

_LOCATIONS: List[dict] = [
    {"id": 1, "name": "Baku Picah Neutral Octagon", "city": "Bandung", "address": "Jl. LLRE Martadinata No. 88, Citarum, Bandung", "is_neutral": True},
    {"id": 2, "name": "Garuda Boxing & Combat Arena", "city": "Bandung", "address": "Jl. Asia Afrika No. 120, Bandung", "is_neutral": True},
    {"id": 3, "name": "Tiger MMA Center", "city": "Jakarta", "address": "Jl. Senopati No. 45, Kebayoran Baru, Jakarta Selatan", "is_neutral": True},
    {"id": 4, "name": "Surabaya Fight Dome", "city": "Surabaya", "address": "Jl. Mayjen Sungkono No. 100, Surabaya", "is_neutral": True},
    {"id": 5, "name": "Balikpapan Combat Hub", "city": "Balikpapan", "address": "Jl. Jenderal Sudirman No. 52, Balikpapan", "is_neutral": True},
    {"id": 6, "name": "Borneo Octagon Arena", "city": "Samarinda", "address": "Jl. Pahlawan No. 18, Samarinda", "is_neutral": True},
    {"id": 7, "name": "Medan Striker Gym", "city": "Medan", "address": "Jl. Imam Bonjol No. 33, Medan", "is_neutral": True},
    {"id": 8, "name": "Palembang Martial Arena", "city": "Palembang", "address": "Jl. POM IX No. 12, Palembang", "is_neutral": True},
    {"id": 9, "name": "Padang Combat Club", "city": "Padang", "address": "Jl. Khatib Sulaiman No. 27, Padang", "is_neutral": True},
    {"id": 10, "name": "Riau Fight Center", "city": "Pekanbaru", "address": "Jl. Jend. Sudirman No. 140, Pekanbaru", "is_neutral": True},
    {"id": 11, "name": "Batam Island MMA Arena", "city": "Batam", "address": "Jl. Engku Putri No. 9, Batam Centre, Batam", "is_neutral": True},
    {"id": 12, "name": "Lampung Warrior Gym", "city": "Bandar Lampung", "address": "Jl. Radin Intan No. 76, Bandar Lampung", "is_neutral": True},
    {"id": 13, "name": "Mataram Jogja Combat", "city": "Yogyakarta", "address": "Jl. Magelang KM 5, Yogyakarta", "is_neutral": True},
    {"id": 14, "name": "Semarang Iron Ring", "city": "Semarang", "address": "Jl. Pemuda No. 112, Semarang", "is_neutral": True},
    {"id": 15, "name": "Arema Fight Camp", "city": "Malang", "address": "Jl. Soekarno-Hatta No. 40, Malang", "is_neutral": True},
    {"id": 16, "name": "Dewata Fight Arena", "city": "Denpasar", "address": "Jl. Teuku Umar No. 88, Denpasar", "is_neutral": True},
    {"id": 17, "name": "Lombok Combat Hall", "city": "Mataram", "address": "Jl. Pejanggik No. 21, Mataram", "is_neutral": True},
    {"id": 18, "name": "Banua Fighter Arena", "city": "Banjarmasin", "address": "Jl. A. Yani KM 3,5, Banjarmasin", "is_neutral": True},
    {"id": 19, "name": "Khatulistiwa MMA Gym", "city": "Pontianak", "address": "Jl. Ahmad Yani No. 65, Pontianak", "is_neutral": True},
    {"id": 20, "name": "Celebes Octagon Center", "city": "Makassar", "address": "Jl. Pettarani No. 90, Makassar", "is_neutral": True},
    {"id": 21, "name": "Kawanua Combat Arena", "city": "Manado", "address": "Jl. Sam Ratulangi No. 54, Manado", "is_neutral": True},
    {"id": 22, "name": "Pattimura Fight Hall", "city": "Ambon", "address": "Jl. Sultan Babullah No. 15, Ambon", "is_neutral": True},
    {"id": 23, "name": "Cenderawasih Combat Gym", "city": "Jayapura", "address": "Jl. Percetakan Negara No. 30, Jayapura", "is_neutral": True},
]


@router.get("/weight-classes", response_model=List[WeightClassItem])
def get_weight_classes():
    """List standard MMA weight classes (FR-022)."""
    return _WEIGHT_CLASSES


@router.post("/weight-classes", response_model=WeightClassItem)
def add_weight_class(item: WeightClassItem):
    """Add a new custom weight class (FR-022)."""
    new_item = item.model_dump()
    if not new_item.get("id"):
        new_item["id"] = len(_WEIGHT_CLASSES) + 1
    _WEIGHT_CLASSES.append(new_item)
    return new_item


@router.get("/locations", response_model=List[LocationItem])
def get_locations():
    """List optional recommended gyms/venues (self-rented by fighters; bout location is free-choice) (FR-023)."""
    return _LOCATIONS


@router.post("/locations", response_model=LocationItem)
def add_location(item: LocationItem):
    """Add a recommended gym/venue option (FR-023)."""
    new_item = item.model_dump()
    if not new_item.get("id"):
        new_item["id"] = len(_LOCATIONS) + 1
    _LOCATIONS.append(new_item)
    return new_item
