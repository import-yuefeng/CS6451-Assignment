"""Step 3 of Mazlami et al. (2017): MST clustering.

The class graph is reduced to a spanning tree that keeps the strongest coupling (a maximum spanning
tree), then the weakest tree edges are cut until the graph falls apart into `k` parts.
Each connected part is a microservice candidate.
"""


class _Sets:
    def __init__(self, items):
        self.parent = {i: i for i in items}

    def find(self, x):
        while self.parent[x] != x:
            self.parent[x] = self.parent[self.parent[x]]
            x = self.parent[x]
        return x

    def union(self, a, b):
        ra, rb = self.find(a), self.find(b)
        if ra == rb:
            return False
        self.parent[ra] = rb
        return True


def spanning_tree(nodes, weights):
    """Kruskal on descending weight: keeps the strongest edge that joins two parts."""
    sets = _Sets(nodes)
    tree = []
    for (a, b), w in sorted(weights.items(), key=lambda e: (-e[1], e[0])):
        if sets.union(a, b):
            tree.append((w, a, b))
    return tree


def _parts(nodes, edges):
    sets = _Sets(nodes)
    for _w, a, b in edges:
        sets.union(a, b)
    parts = {}
    for n in nodes:
        parts.setdefault(sets.find(n), []).append(n)
    return sorted((sorted(p) for p in parts.values()), key=lambda p: (-len(p), p[0]))


def clusters(nodes, weights, k, min_size=3):
    """Remove the weakest tree edge, one at a time, until there are `k` parts with at least
    `min_size` classes. Smaller pieces that break off are kept and reported as leftovers, so one
    loosely coupled class cannot count as a whole microservice (the chaining problem of MST clustering)."""
    tree = sorted(spanning_tree(nodes, weights), reverse=True)   # strongest first
    while True:
        parts = _parts(nodes, tree)
        if sum(1 for p in parts if len(p) >= min_size) >= k or not tree:
            return parts
        tree.pop()                                                 # drop the weakest edge
