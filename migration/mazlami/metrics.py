"""Step 4: quality of the candidate decomposition.

From Mazlami et al. (2017):
- Team size reduction (TSR): average number of developers per candidate service divided by the
  number of developers on the whole monolith. Lower means smaller, more independent teams.
- Average domain redundancy (ADR): how many domain words two candidate services share, averaged
  over all pairs (0 = no overlap, 1 = identical vocabulary). Lower means cleaner domain boundaries.

Structural checks in the spirit of MicroValid (coupling inside vs between services):
- Cohesion: share of a service's coupling weight that stays inside the service.
- Coupling: total coupling weight that crosses service boundaries.
"""
from collections import Counter
from itertools import combinations

from coupling import words


def team_size_reduction(parts, authors):
    team = set().union(*authors.values()) if authors else set()
    if not team or not parts:
        return None
    per_service = [len(set().union(*(authors.get(c, set()) for c in part))) for part in parts]
    return round(sum(per_service) / len(per_service) / len(team), 3)


def average_domain_redundancy(parts, sources, top=20):
    """Top `top` domain words per service (by frequency); Jaccard overlap averaged over service pairs."""
    vocab = []
    for part in parts:
        counts = Counter(w for c in part for w in words(sources.get(c, "")))
        vocab.append({w for w, _ in counts.most_common(top)})
    pairs = list(combinations(range(len(vocab)), 2))
    if not pairs:
        return 0.0
    overlap = [len(vocab[i] & vocab[j]) / max(1, len(vocab[i] | vocab[j])) for i, j in pairs]
    return round(sum(overlap) / len(overlap), 3)


def cohesion_and_coupling(parts, weights):
    where = {c: i for i, part in enumerate(parts) for c in part}
    inside = [0.0] * len(parts)
    touching = [0.0] * len(parts)
    across = 0.0
    for (a, b), w in weights.items():
        ia, ib = where.get(a), where.get(b)
        if ia is None or ib is None:
            continue
        touching[ia] += w
        if ia == ib:
            inside[ia] += w
        else:
            touching[ib] += w
            across += w
    cohesion = [round(inside[i] / touching[i], 3) if touching[i] else 1.0 for i in range(len(parts))]
    return cohesion, round(across, 3)
