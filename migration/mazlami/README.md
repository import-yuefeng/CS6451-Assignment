# Mazlami et al. (2017): microservice extraction from our monolith

Part 2 of CS6451. This folder is our implementation of the approach in
G. Mazlami, J. Cito and P. Leitner, "Extraction of Microservices from Monolithic Software Architectures",
ICWS 2017, applied to the Part 1 car rental monolith (`backend/src/main/java/org/roam/rental`).

## The approach in four steps

| Step | File | What it does |
|---|---|---|
| 1. Change history | `history.py` | Reads every commit (no merges) and the Java classes it touched |
| 2. Coupling | `coupling.py` | Three strategies: **logical** (changed in the same commit), **contributor** (same developers), **semantic** (similar words, tf-idf + cosine) |
| 3. Clustering | `clustering.py` | Maximum spanning tree, then the weakest edges are cut until there are `k` services of at least `min_size` classes |
| 4. Metrics | `metrics.py` | Team size reduction (TSR) and average domain redundancy (ADR) from the paper; cohesion and coupling across services |

## Run it

Python 3, standard library only. From the repository root:

```
python3 migration/mazlami/run.py                                    # all three strategies, k = 6
python3 migration/mazlami/run.py --strategies logical --k 6
python3 migration/mazlami/run.py --strategies contributor --k 6
python3 migration/mazlami/run.py --strategies semantic --k 6
```

Each run writes `results/<strategies>_k<k>.md` (candidate services with metrics) and a `.puml` diagram.

Unit tests (small hand-made histories, no git needed), from `migration/mazlami`:

```
python3 -m unittest discover tests
```

## Choices we made (and why)

- **Commits touching more than 15 classes are skipped** for logical coupling: they are scaffolding or bulk moves
  (for example the first backend commit), and would couple everything to everything.
- **Contributor coupling is a share (Jaccard), not a count**, so classes everyone touched couple less than classes
  one owner wrote.
- **Pieces smaller than 3 classes do not count as a service**: plain MST clustering keeps cutting off single loosely
  coupled classes (the chaining problem), which is not a useful microservice.
