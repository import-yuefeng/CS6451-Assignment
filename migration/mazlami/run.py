"""Run the Mazlami et al. (2017) extraction on this repository.

Usage (from the repository root):
    python3 migration/mazlami/run.py                       # all three strategies, 6 services
    python3 migration/mazlami/run.py --strategies logical --k 5

Writes migration/mazlami/results/<name>.md (table) and <name>.puml (candidate services diagram).
"""
import argparse
import os
import subprocess

import clustering
import coupling
import history
import metrics

HERE = os.path.dirname(os.path.abspath(__file__))


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--repo", default=os.path.abspath(os.path.join(HERE, "..", "..")))
    p.add_argument("--ref", default="HEAD")
    p.add_argument("--k", type=int, default=6, help="number of candidate services")
    p.add_argument("--strategies", default="logical,contributor,semantic")
    p.add_argument("--min-size", type=int, default=3, help="smallest part counted as a service")
    p.add_argument("--max-files", type=int, default=15, help="skip commits touching more classes than this")
    a = p.parse_args()

    classes = history.classes(a.repo, a.ref)
    events = history.change_events(a.repo, a.ref)
    chosen = a.strategies.split(",")
    parts = []
    if "logical" in chosen:
        parts.append((1.0, coupling.logical(events, a.max_files)))
    if "contributor" in chosen:
        parts.append((1.0, coupling.contributor(events)))
    if "semantic" in chosen:
        parts.append((1.0, coupling.semantic(a.repo, classes, a.ref)))
    weights = coupling.combine(*parts)

    services = clustering.clusters(sorted(classes), weights, a.k, a.min_size)
    authors = coupling.authors_by_class(events)
    sources = {n: subprocess.run(["git", "-C", a.repo, "show", f"{a.ref}:{path}"],
                                 capture_output=True, text=True).stdout for n, path in classes.items()}
    real = [s for s in services if len(s) >= a.min_size]
    singles = [c for s in services if len(s) < a.min_size for c in s]
    tsr = metrics.team_size_reduction(real, authors)
    adr = metrics.average_domain_redundancy(real, sources)
    cohesion, across = metrics.cohesion_and_coupling(real, weights)

    name = f"{'+'.join(chosen)}_k{a.k}"
    out = os.path.join(HERE, "results")
    os.makedirs(out, exist_ok=True)
    package = {n: os.path.dirname(path[len(history.SRC):]) or "(root)" for n, path in classes.items()}
    with open(os.path.join(out, name + ".md"), "w") as f:
        f.write(f"# Candidate services: {', '.join(chosen)} coupling, k = {a.k}\n\n")
        f.write(f"{len(events)} change events, {len(classes)} classes, {len(weights)} coupled pairs.\n\n")
        f.write(f"Team size reduction (TSR) = {tsr} · Average domain redundancy (ADR) = {adr} · "
                f"coupling across services = {across}\n\n")
        f.write("| # | Classes | Cohesion | Packages | Developers | Members |\n|---|---|---|---|---|---|\n")
        for i, s in enumerate(real):
            pk = ", ".join(sorted({package[c] for c in s}))
            dev = ", ".join(sorted(set().union(*(authors.get(c, set()) for c in s))))
            f.write(f"| {i + 1} | {len(s)} | {cohesion[i]} | {pk} | {dev} | {', '.join(s)} |\n")
        if singles:
            f.write(f"\nLeft over, in pieces smaller than {a.min_size} classes ({len(singles)}): {', '.join(singles)}\n")
    with open(os.path.join(out, name + ".puml"), "w") as f:
        f.write(f"@startuml {name}\nskinparam shadowing false\nskinparam backgroundColor white\n")
        for i, s in enumerate(real):
            f.write(f'package "Candidate {i + 1}" {{\n' + "".join(f"  class {c}\n" for c in s) + "}\n")
        f.write("@enduml\n")
    print(f"{name}: {len(real)} services, TSR={tsr}, ADR={adr}, across={across}")
    for i, s in enumerate(real):
        print(f"  {i + 1}. ({len(s)}) cohesion={cohesion[i]} " + ", ".join(s)[:160])


if __name__ == "__main__":
    main()
