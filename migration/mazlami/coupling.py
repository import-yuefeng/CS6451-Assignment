"""Step 2 of Mazlami et al. (2017): the three coupling strategies, each giving a weight per pair of classes.

- Logical coupling: how often two classes change in the same commit.
- Contributor coupling: how many developers two classes share.
- Semantic coupling: how similar the words in two classes are (tf-idf + cosine similarity).
"""
import math
import re
import subprocess
from collections import Counter, defaultdict
from itertools import combinations


def logical(events, max_files=15):
    """Pairs changed together, counted over commits. Commits touching more than `max_files`
    classes (project scaffolding, big moves) are skipped: they say nothing about real coupling."""
    weight = Counter()
    for _sha, _author, _date, touched in events:
        if len(touched) > max_files:
            continue
        for a, b in combinations(sorted(touched), 2):
            weight[(a, b)] += 1
    return dict(weight)


def authors_by_class(events):
    authors = defaultdict(set)
    for _sha, author, _date, touched in events:
        for c in touched:
            authors[c].add(author)
    return authors


def contributor(events):
    """Shared developers for each pair of classes, as a share of all their developers (Jaccard),
    so two classes written by the same single person couple more than two classes everyone touched."""
    authors = authors_by_class(events)
    weight = {}
    for a, b in combinations(sorted(authors), 2):
        shared = len(authors[a] & authors[b])
        if shared:
            weight[(a, b)] = round(shared / len(authors[a] | authors[b]), 4)
    return weight


STOP = set("""public private protected static final class interface record enum void return new
this super import package extends implements throws throw if else for while try catch null true false
string int long boolean list map set var override get set of to the a an and or is in on""".split())


def words(source):
    """Identifiers split into lower-case words: 'PaymentGateway' -> 'payment', 'gateway'."""
    tokens = re.findall(r"[A-Za-z]+", source)
    out = []
    for token in tokens:
        for part in re.findall(r"[A-Z]?[a-z]+|[A-Z]+(?![a-z])", token):
            part = part.lower()
            if len(part) > 2 and part not in STOP:
                out.append(part)
    return out


def semantic(repo, classes, ref="HEAD", threshold=0.1):
    """Cosine similarity of tf-idf vectors over each class's words; pairs below `threshold` are dropped."""
    docs = {name: Counter(words(subprocess.run(["git", "-C", repo, "show", f"{ref}:{path}"],
                                               capture_output=True, text=True).stdout))
            for name, path in classes.items()}
    df = Counter(term for counts in docs.values() for term in counts)
    n = len(docs)
    vectors = {}
    for name, counts in docs.items():
        vec = {t: c * math.log(n / df[t]) for t, c in counts.items()}
        norm = math.sqrt(sum(v * v for v in vec.values())) or 1.0
        vectors[name] = {t: v / norm for t, v in vec.items()}
    weight = {}
    for a, b in combinations(sorted(vectors), 2):
        va, vb = vectors[a], vectors[b]
        sim = sum(v * vb.get(t, 0.0) for t, v in va.items())
        if sim >= threshold:
            weight[(a, b)] = round(sim, 4)
    return weight


def combine(*weighted, normalise=True):
    """Add the strategies together, each scaled to 0..1 first so no strategy dominates by scale."""
    total = defaultdict(float)
    for factor, weights in weighted:
        top = max(weights.values(), default=1) if normalise else 1
        for pair, w in weights.items():
            total[pair] += factor * w / top
    return dict(total)
