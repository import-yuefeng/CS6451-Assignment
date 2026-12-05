"""Step 1 of Mazlami et al. (2017): read the monolith's change history from git.

Each commit becomes a change event: (hash, author, date, set of Java classes it touched).
Only classes that still exist in the monolith are kept, so the graph is about today's code.
"""
import os
import subprocess

SRC = "backend/src/main/java/org/roam/rental/"


def git(repo, *args):
    return subprocess.run(["git", "-C", repo, *args], capture_output=True, text=True, check=True).stdout


def classes(repo, ref="HEAD"):
    """Every Java class in the monolith at `ref`: name -> path."""
    out = {}
    for path in git(repo, "ls-tree", "-r", "--name-only", ref, SRC).split():
        if path.endswith(".java"):
            out[os.path.basename(path)[:-5]] = path
    return out


def change_events(repo, ref="HEAD"):
    """Commits on `ref` (no merges), oldest first, as (hash, author, date, frozenset of class names)."""
    live = classes(repo, ref)
    log = git(repo, "log", ref, "--no-merges", "--reverse", "--name-only", "--date=short",
              "--format=@@%h|%an|%ad")
    events = []
    for block in log.split("@@")[1:]:
        lines = [line for line in block.strip().split("\n") if line]
        sha, author, date = lines[0].split("|", 2)
        touched = {os.path.basename(f)[:-5] for f in lines[1:] if f.startswith(SRC) and f.endswith(".java")}
        touched &= live.keys()
        if touched:
            events.append((sha, author, date, frozenset(touched)))
    return events
