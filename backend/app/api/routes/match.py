"""Matchmaking / discovery routes.

Implements opponent discovery with rule-based compatibility scoring plus
like/pass swipes. Two reciprocal likes form a match.
"""
from fastapi import APIRouter, Depends, HTTPException, Query, status
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.api.deps import get_current_user, require_active_fighter
from app.core.database import get_db
from app.models.fighter import Fighter
from app.models.swipe import LIKE, PASS, Swipe
from app.schemas.match import MatchItem, OpponentCard, SwipeResult
from app.services.matchmaking import match_reasons, score_match

router = APIRouter()


def _recommendations_for(
    db: Session,
    current_user: Fighter,
    limit: int,
    same_weight_class_only: bool,
    city: str | None = None,
    same_city_only: bool = True,
    mma_only: bool = False,
) -> list[OpponentCard]:
    """Score every eligible opponent and return the best `limit` of them (FR-005)."""
    already_swiped = select(Swipe.target_id).where(Swipe.actor_id == current_user.id)

    effective_city = (city or (current_user.city if same_city_only else "") or "").strip()

    stmt = select(Fighter).where(
        Fighter.id != current_user.id,
        Fighter.role == "fighter",
        Fighter.verification_status.notin_(["Banned", "Suspended"]),
        ~Fighter.id.in_(already_swiped),
    )
    if effective_city:
        stmt = stmt.where(func.lower(Fighter.city) == effective_city.lower())

    candidates = db.scalars(stmt).all()

    # Loop kembali ke semua petarung lain di kota yang sama jika semua sudah pernah di-swipe
    if not candidates:
        loop_stmt = select(Fighter).where(
            Fighter.id != current_user.id,
            Fighter.role == "fighter",
            Fighter.verification_status.notin_(["Banned", "Suspended"]),
        )
        if effective_city:
            loop_stmt = loop_stmt.where(func.lower(Fighter.city) == effective_city.lower())
        candidates = db.scalars(loop_stmt).all()

    scored: list[tuple[float, Fighter]] = []
    for candidate in candidates:
        if same_weight_class_only and current_user.weight_class != candidate.weight_class:
            continue
        if mma_only:
            arts = [str(a).strip().lower() for a in (candidate.martial_arts or [])]
            if "mma" not in arts:
                continue
        scored.append((score_match(current_user, candidate), candidate))

    scored.sort(key=lambda pair: pair[0], reverse=True)

    return [
        OpponentCard(
            fighter=candidate,
            score=score,
            reasons=match_reasons(current_user, candidate),
        )
        for score, candidate in scored[:limit]
    ]


def _record_swipe(
    db: Session, current_user: Fighter, target_id: int, action: str
) -> tuple[Fighter, bool]:
    """Upsert a swipe and report whether it completes a mutual like."""
    if target_id == current_user.id:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Tidak bisa memilih dirimu sendiri",
        )

    target = db.get(Fighter, target_id)
    if target is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Petarung tidak ditemukan",
        )
    if getattr(target, "verification_status", "Active") in ("Banned", "Suspended"):
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Petarung ini sedang dibanned atau disuspend",
        )

    swipe = db.scalar(
        select(Swipe).where(
            Swipe.actor_id == current_user.id, Swipe.target_id == target_id
        )
    )
    if swipe is None:
        db.add(Swipe(actor_id=current_user.id, target_id=target_id, action=action))
    else:
        swipe.action = action
    db.commit()

    matched = False
    if action == LIKE:
        reciprocal = db.scalar(
            select(Swipe).where(
                Swipe.actor_id == target_id,
                Swipe.target_id == current_user.id,
                Swipe.action == LIKE,
            )
        )
        matched = reciprocal is not None

    return target, matched


@router.get("/recommendations", response_model=list[OpponentCard])
def recommendations(
    limit: int = Query(default=20, ge=1, le=100),
    same_weight_class_only: bool = False,
    same_city_only: bool = True,
    mma_only: bool = False,
    city: str | None = Query(default=None, description="Filter berdasarkan kota/lokasi"),
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Return scored opponent suggestions the current fighter hasn't swiped yet (FR-005)."""
    return _recommendations_for(
        db,
        current_user,
        limit=limit,
        same_weight_class_only=same_weight_class_only,
        city=city,
        same_city_only=same_city_only,
        mma_only=mma_only,
    )


@router.post("/{target_id}/like", response_model=SwipeResult)
def like(
    target_id: int,
    current_user: Fighter = Depends(require_active_fighter),
    db: Session = Depends(get_db),
):
    """Like an opponent. Reports a match if they already liked you."""
    target, matched = _record_swipe(db, current_user, target_id, LIKE)
    return SwipeResult(
        action=LIKE, target_id=target_id, matched=matched, opponent=target
    )


@router.post("/{target_id}/pass", response_model=SwipeResult)
def pass_profile(
    target_id: int,
    current_user: Fighter = Depends(require_active_fighter),
    db: Session = Depends(get_db),
):
    """Pass on an opponent so they stop appearing in discovery."""
    target, _ = _record_swipe(db, current_user, target_id, PASS)
    return SwipeResult(
        action=PASS, target_id=target_id, matched=False, opponent=target
    )


@router.get("/matches", response_model=list[MatchItem])
def list_matches(
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """List fighters who liked you back (mutual likes)."""
    liked_by_me = set(
        db.scalars(
            select(Swipe.target_id).where(
                Swipe.actor_id == current_user.id, Swipe.action == LIKE
            )
        ).all()
    )
    liked_me = set(
        db.scalars(
            select(Swipe.actor_id).where(
                Swipe.target_id == current_user.id, Swipe.action == LIKE
            )
        ).all()
    )

    mutual_ids = liked_by_me & liked_me
    if not mutual_ids:
        return []

    fighters = db.scalars(select(Fighter).where(Fighter.id.in_(mutual_ids))).all()
    items = [
        MatchItem(
            fighter=fighter,
            score=score_match(current_user, fighter),
            reasons=match_reasons(current_user, fighter),
        )
        for fighter in fighters
    ]
    items.sort(key=lambda item: item.score, reverse=True)
    return items


@router.get("/incoming", response_model=list[MatchItem])
def list_incoming_challenges(
    current_user: Fighter = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """List fighters who liked/challenged you that you haven't swiped back yet."""
    swiped_by_me = set(
        db.scalars(
            select(Swipe.target_id).where(Swipe.actor_id == current_user.id)
        ).all()
    )
    liked_me = set(
        db.scalars(
            select(Swipe.actor_id).where(
                Swipe.target_id == current_user.id, Swipe.action == LIKE
            )
        ).all()
    )

    pending_ids = liked_me - swiped_by_me
    if not pending_ids:
        return []

    fighters = db.scalars(select(Fighter).where(Fighter.id.in_(pending_ids))).all()
    items = [
        MatchItem(
            fighter=fighter,
            score=score_match(current_user, fighter),
            reasons=match_reasons(current_user, fighter),
        )
        for fighter in fighters
    ]
    items.sort(key=lambda item: item.score, reverse=True)
    return items
