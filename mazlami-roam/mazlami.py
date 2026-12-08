#!/usr/bin/env python3
"""
Re-implementation of Mazlami, Cito & Leitner (2017),
"Extraction of Microservices from Monolithic Software Architectures".

Pure Python 3 standard library - nothing to install.

What it does
  1. Finds every Java class in your repo (one class per .java file).
  2. Builds a graph: one dot per class, a weighted link per pair, using
       logical      - number of commits that changed both classes
       semantic     - tf-idf + cosine similarity of the words in the code
       contributor  - number of developers who edited both classes
       combined     - average of the three (each scaled to 0..1)
  3. Keeps only the strongest links (minimum spanning tree on distance = 1 - weight),
     then removes the weakest link again and again until K groups are left.
  4. Compares the groups with your own packages:
       ARI         - adjusted Rand index (1 = identical, 0 = luck)
       crossing %  - share of class-to-class references that cross a group boundary
       TSR         - team size reduction (avg developers per group / all developers)

Usage
  python3 mazlami.py PATH_TO_REPO --src backend/src/main/java --k 8 \
      --exclude common/ RentalApplication.java

Outputs
  - a summary printed to the screen for every coupling
  - groups_<coupling>.csv   (class, path, package, group)
  - heatmap_<coupling>.csv  (groups x packages, number of classes)
"""
import argparse
import collections
import csv
import itertools
import math
import os
import re
import subprocess
import sys

JAVA_WORDS = set("""
abstract assert boolean break byte case catch char class const continue default do double
else enum extends final finally float for goto if implements import instanceof int interface
long native new package private protected public return short static strictfp super switch
synchronized this throw throws transient try void volatile while true false null var record
string list map set override get set is to of the and or a an in on for with by from
""".split())


# ---------------------------------------------------------------- input

def git(repo, *args):
    out = subprocess.run(["git", "-C", repo, *args], capture_output=True, text=True)
    if out.returncode != 0:
        sys.exit("git failed: " + out.stderr.strip())
    return out.stdout


def find_classes(repo, src, exclude):
    """Return {relative_path: class_name} for every .java file under src."""
    classes = {}
    root = os.path.join(repo, src)
    if not os.path.isdir(root):
        sys.exit(f"Source folder not found: {root}")
    for dirpath, _, files in os.walk(root):
        for f in files:
            if not f.endswith(".java"):
                continue
            rel = os.path.relpath(os.path.join(dirpath, f), repo).replace(os.sep, "/")
            if "/test/" in rel or any(e in rel for e in exclude):
                continue
            classes[rel] = f[:-5]
    return classes


def package_of(repo, path, base):
    """Package label = first part after --base-package, else the last part of the package."""
    with open(os.path.join(repo, path), encoding="utf-8", errors="ignore") as fh:
        m = re.search(r"^\s*package\s+([\w.]+)\s*;", fh.read(), re.M)
    if not m:
        return os.path.basename(os.path.dirname(path))
    pkg = m.group(1)
    if base and pkg.startswith(base + "."):
        return pkg[len(base) + 1:].split(".")[0]
    return pkg.split(".")[-1]


def read_history(repo):
    """Return a list of (author, [changed paths]) for every non-merge commit."""
    probe = subprocess.run(["git", "-C", repo, "rev-parse", "--show-toplevel"],
                           capture_output=True, text=True)
    if probe.returncode != 0:
        print("WARNING: no git history found (no .git folder). Only semantic coupling "
              "is meaningful; logical, contributor and TSR need history.\n")
        return []
    top = probe.stdout.strip()
    log = git(repo, "log", "--no-merges", "--name-only", "--format=@@@%an")
    if os.path.realpath(top) != os.path.realpath(repo):
        # git prints paths relative to the repo root; make them relative to `repo`
        prefix = os.path.relpath(os.path.realpath(repo), os.path.realpath(top)).replace(os.sep, "/") + "/"
        log = "\n".join(l[len(prefix):] if l.startswith(prefix) else l for l in log.splitlines())
    commits = []
    for block in log.split("@@@")[1:]:
        lines = [l.strip() for l in block.strip().splitlines() if l.strip()]
        if lines:
            commits.append((lines[0], lines[1:]))
    return commits


# ---------------------------------------------------------------- couplings

def logical_coupling(classes, commits, max_files):
    w = collections.Counter()
    for _, files in commits:
        changed = sorted({f for f in files if f in classes})
        if 1 < len(changed) <= max_files:
            for a, b in itertools.combinations(changed, 2):
                w[(a, b)] += 1
    return w


def contributor_coupling(classes, commits):
    authors = collections.defaultdict(set)
    for author, files in commits:
        for f in files:
            if f in classes:
                authors[f].add(author)
    w = {}
    for a, b in itertools.combinations(sorted(classes), 2):
        shared = len(authors[a] & authors[b])
        if shared:
            w[(a, b)] = shared
    return w, authors


def words_in(text):
    text = re.sub(r"//[^\n]*|/\*.*?\*/", " ", text, flags=re.S)       # drop comments
    text = re.sub(r"^\s*(import|package)\s+[^;]*;", " ", text, flags=re.M)  # drop import/package lines
    out = []
    for ident in re.findall(r"[A-Za-z_][A-Za-z0-9_]*", text):
        for part in re.findall(r"[A-Z]+(?=[A-Z][a-z])|[A-Z]?[a-z]+|[A-Z]+|\d+", ident):
            p = part.lower()
            if len(p) > 1 and p not in JAVA_WORDS and not p.isdigit():
                out.append(p)
    return out


def semantic_coupling(repo, classes):
    docs = {}
    for p in classes:
        with open(os.path.join(repo, p), encoding="utf-8", errors="ignore") as fh:
            docs[p] = collections.Counter(words_in(fh.read()))
    n = len(docs)
    df = collections.Counter()
    for c in docs.values():
        df.update(c.keys())
    vec = {}
    for p, c in docs.items():
        total = sum(c.values()) or 1
        v = {t: (k / total) * math.log(n / df[t]) for t, k in c.items()}
        norm = math.sqrt(sum(x * x for x in v.values())) or 1
        vec[p] = {t: x / norm for t, x in v.items()}
    w = {}
    for a, b in itertools.combinations(sorted(classes), 2):
        va, vb = vec[a], vec[b]
        if len(va) > len(vb):
            va, vb = vb, va
        s = sum(x * vb.get(t, 0.0) for t, x in va.items())
        if s > 0:
            w[(a, b)] = s
    return w, vec


def scale(w):
    top = max(w.values(), default=0)
    return {k: v / top for k, v in w.items()} if top else {}


# ---------------------------------------------------------------- clustering

def cluster(nodes, weights, k, min_size=3):
    """MST on distance = 1 - weight, then cut the weakest MST links until k groups."""
    parent = {n: n for n in nodes}

    def find(x):
        while parent[x] != x:
            parent[x] = parent[parent[x]]
            x = parent[x]
        return x

    mst = []
    for (a, b), wt in sorted(weights.items(), key=lambda kv: 1 - kv[1]):   # Kruskal
        ra, rb = find(a), find(b)
        if ra != rb:
            parent[ra] = rb
            mst.append((a, b, wt))

    pieces_before_cut = len(nodes) - len(mst)

    def side_sizes(edges, a, b):
        """Size of the two parts that removing edge (a, b) from the tree would leave."""
        adj = collections.defaultdict(list)
        for x, y, _ in edges:
            if {x, y} != {a, b}:
                adj[x].append(y)
                adj[y].append(x)
        seen, stack = {a}, [a]
        while stack:
            for nxt in adj[stack.pop()]:
                if nxt not in seen:
                    seen.add(nxt)
                    stack.append(nxt)
        comp = seen
        seen, stack = {b}, [b]
        while stack:
            for nxt in adj[stack.pop()]:
                if nxt not in seen:
                    seen.add(nxt)
                    stack.append(nxt)
        return len(comp), len(seen)

    # cut the weakest link first, but never cut off a group smaller than min_size
    mst.sort(key=lambda e: e[2])
    changed = True
    while len(nodes) - len(mst) < k and changed:
        changed = False
        for e in list(mst):
            sa, sb = side_sizes(mst, e[0], e[1])
            if min(sa, sb) >= min_size:
                mst.remove(e)
                changed = True
                break

    parent = {n: n for n in nodes}
    for a, b, _ in mst:
        parent[find(a)] = find(b)
    roots = {}
    groups = {}
    for n in sorted(nodes):
        r = find(n)
        roots.setdefault(r, len(roots) + 1)
        groups[n] = roots[r]
    # renumber groups by size, biggest = C1
    sizes = collections.Counter(groups.values())
    order = {g: i + 1 for i, (g, _) in enumerate(sizes.most_common())}
    return {n: order[g] for n, g in groups.items()}, pieces_before_cut


# ---------------------------------------------------------------- evaluation

def ari(labels_a, labels_b):
    keys = list(labels_a)
    table = collections.Counter((labels_a[k], labels_b[k]) for k in keys)
    rows = collections.Counter(labels_a[k] for k in keys)
    cols = collections.Counter(labels_b[k] for k in keys)
    c2 = lambda x: x * (x - 1) / 2
    both = sum(c2(v) for v in table.values())
    a = sum(c2(v) for v in rows.values())
    b = sum(c2(v) for v in cols.values())
    total = c2(len(keys))
    expected = a * b / total if total else 0
    best = (a + b) / 2
    score = (both - expected) / (best - expected) if best != expected else 1.0
    return score, dict(pairs=total, ours=a, method=b, agree=both, luck=expected, perfect=best)


def references(repo, classes):
    by_name = collections.defaultdict(list)
    for p, name in classes.items():
        by_name[name].append(p)
    refs = set()
    for p in classes:
        with open(os.path.join(repo, p), encoding="utf-8", errors="ignore") as fh:
            tokens = set(re.findall(r"[A-Za-z_][A-Za-z0-9_]*", fh.read()))
        for t in tokens:
            for q in by_name.get(t, []):
                if q != p:
                    refs.add((p, q))
    return refs


def crossing(refs, labels):
    if not refs:
        return 0.0
    return sum(labels[a] != labels[b] for a, b in refs) / len(refs)


def team_size_reduction(labels, authors):
    everyone = set().union(*authors.values()) if authors else set()
    if not everyone:
        return float("nan")
    per_group = collections.defaultdict(set)
    for p, g in labels.items():
        per_group[g] |= authors.get(p, set())
    return sum(len(s) for s in per_group.values()) / len(per_group) / len(everyone)


# ---------------------------------------------------------------- main

def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("repo", help="path to the git repository")
    ap.add_argument("--src", default=".", help="folder with the Java sources, relative to repo")
    ap.add_argument("--k", type=int, default=8, help="number of services to ask for")
    ap.add_argument("--exclude", nargs="*", default=[], help="path parts to leave out")
    ap.add_argument("--base-package", default="", help="e.g. com.roam - package label = next part")
    ap.add_argument("--max-commit-files", type=int, default=30,
                    help="ignore huge commits (e.g. formatting) for logical coupling")
    ap.add_argument("--min-size", type=int, default=1,
                    help="never cut off a group smaller than this (stops 1-class groups)")
    ap.add_argument("--out", default=".", help="folder for the CSV files")
    args = ap.parse_args()

    classes = find_classes(args.repo, args.src, args.exclude)
    if len(classes) < 2:
        sys.exit("Found fewer than 2 classes - check --src.")
    packages = {p: package_of(args.repo, p, args.base_package) for p in classes}
    commits = read_history(args.repo)

    logical = scale(logical_coupling(classes, commits, args.max_commit_files))
    contrib_raw, authors = contributor_coupling(classes, commits)
    contrib = scale(contrib_raw)
    semantic, _ = semantic_coupling(args.repo, classes)
    semantic = scale(semantic)
    combined = {}
    for key in set(logical) | set(contrib) | set(semantic):
        combined[key] = (logical.get(key, 0) + contrib.get(key, 0) + semantic.get(key, 0)) / 3

    refs = references(args.repo, classes)
    devs = len(set().union(*authors.values())) if authors else 0
    print(f"Classes: {len(classes)}   Packages: {len(set(packages.values()))}   "
          f"Commits: {len(commits)}   Developers: {devs}   References: {len(refs)}")
    print(f"Our own packages:  crossing {crossing(refs, packages):.0%}   "
          f"TSR {team_size_reduction(packages, authors):.2f}\n")

    os.makedirs(args.out, exist_ok=True)
    pkg_names = sorted(set(packages.values()))
    for name, weights in [("semantic", semantic), ("logical", logical),
                          ("contributor", contrib), ("combined", combined)]:
        groups, pieces = cluster(list(classes), weights, args.k, args.min_size)
        score, parts = ari(packages, groups)
        sizes = collections.Counter(groups.values())
        print(f"== {name} ==")
        print(f"  pieces before any cut: {pieces}   groups: {len(sizes)}   "
              f"sizes: {[sizes[g] for g in sorted(sizes)]}")
        print(f"  ARI {score:.2f}   (pairs {parts['pairs']:.0f}, ours {parts['ours']:.0f}, "
              f"method {parts['method']:.0f}, agree {parts['agree']:.0f}, "
              f"luck {parts['luck']:.1f}, perfect {parts['perfect']:.1f})")
        print(f"  crossing {crossing(refs, groups):.0%}   "
              f"TSR {team_size_reduction(groups, authors):.2f}\n")

        with open(os.path.join(args.out, f"groups_{name}.csv"), "w", newline="") as fh:
            wr = csv.writer(fh)
            wr.writerow(["class", "path", "package", "group"])
            for p in sorted(classes, key=lambda p: (groups[p], classes[p])):
                wr.writerow([classes[p], p, packages[p], f"C{groups[p]}"])
        with open(os.path.join(args.out, f"heatmap_{name}.csv"), "w", newline="") as fh:
            wr = csv.writer(fh)
            wr.writerow(["group"] + pkg_names)
            for g in sorted(sizes):
                row = collections.Counter(packages[p] for p in classes if groups[p] == g)
                wr.writerow([f"C{g} ({sizes[g]})"] + [row.get(k, 0) for k in pkg_names])


if __name__ == "__main__":
    main()
