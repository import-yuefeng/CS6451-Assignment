# Mazlami et al. (2017) on Roam Car Rental

Re-implementation of the microservice-extraction method from
Mazlami, Cito and Leitner (2017), "Extraction of Microservices from Monolithic
Software Architectures", IEEE ICWS 2017, pp. 524-531.
Run on the Roam repo: https://github.com/import-yuefeng/CS6451-Assignment (commit 73a9be1).

## What's in this folder
- `mazlami.py` - the method, plain Python 3, nothing to install
- `results/results_output.txt` - the full printout of the run
- `results/groups_<way>.csv` - which class went into which group (C1, C2, ...)
- `results/heatmap_<way>.csv` - groups x packages, number of classes in each

## How to run (Mac / Linux)
    git clone https://github.com/import-yuefeng/CS6451-Assignment
    python3 mazlami.py CS6451-Assignment --src backend/src/main/java --k 8 \
        --exclude common/ RentalApplication.java --base-package org.roam.rental --out results

Use `git clone`, not "Download ZIP": logical and contributor coupling need the git history.

## Results (102 classes, 7 packages, 4 developers, 5,151 pairs)
| Way         | Score (ARI) | Agree | Luck  | Perfect | Biggest group       |
|-------------|-------------|-------|-------|---------|---------------------|
| Semantic    | 0.01        | 693   | 683.3 | 2588.5  | 94 classes          |
| Logical     | 0.10 (best) | 417   | 309.9 | 1394.0  | 63 classes, 28 pieces |
| Contributor | 0.04        | 770   | 697.8 | 2635.0  | 95 classes          |
| Combined    | 0.02        | 651   | 614.5 | 2368.5  | 89 classes          |

Our own 7 packages: 20% of class-to-class calls cross a package, team size 0.54.

Score = (agree - luck) / (perfect - luck).  1 = same as our design, 0 = no better than luck.
Example, logical: (417 - 310) / (1394 - 310) = 107 / 1084 = 0.10

## Settings (match the paper's steps)
- k = 8 services asked for
- 8 shared helper classes left out (`common/`, `RentalApplication`)
- commits that change more than 30 classes are ignored (bulk changes)
- semantic: tf-idf + cosine on words in the code; comments, imports and Java keywords removed
- clustering: minimum spanning tree on distance (1 - weight), weakest links cut until k groups
