#!/usr/bin/env python3
"""Team-selected metric (brief §9.5): reviewed pull requests, per sprint.

Needs the GitHub CLI signed in (`gh auth status`). Usage:

    python3 scripts/pr-review-metric.py [--repo Parallel-41/studymatch]

For every pull request merged into `main`:
- reviewed: an APPROVED review by someone other than the author, submitted before the merge;
- time to first review: first review by another member minus the moment the PR was opened for review
  (its creation, or the last "ready for review" before that review when it started as a draft);
- found a problem: a review by another member that requests changes, a comment review with a written body,
  or inline comments (an approval with a note does not count);
- size: additions + deletions.
The sprint is taken from the merge date. Method and interpretation: docs/quality/README.md, section 7.
"""
import argparse
import json
import statistics
import subprocess
from datetime import datetime, timezone

# Merge date limits of each sprint (exclusive end).
SPRINTS = [
    ("Sprint 1", datetime(2026, 10, 16, tzinfo=timezone.utc)),
    ("Sprint 2", datetime(2026, 11, 20, tzinfo=timezone.utc)),
    ("Sprint 3", datetime(2026, 12, 7, tzinfo=timezone.utc)),
    # v1.1 milestone (#187): last merge Sat 12 Dec, 23:59 Lisbon time
    ("v1.1", datetime(2026, 12, 13, tzinfo=timezone.utc)),
]


def gh(path):
    out = subprocess.check_output(["gh", "api", "--paginate", "--slurp", path], text=True)
    return [item for page in json.loads(out) for item in (page if isinstance(page, list) else [page])]


def when(text):
    return datetime.fromisoformat(text.replace("Z", "+00:00"))


def sprint_of(merged):
    for name, end in SPRINTS:
        if merged < end:
            return name
    return "Later"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", default="Parallel-41/studymatch")
    repo = parser.parse_args().repo

    rows = []
    for pr in gh(f"repos/{repo}/pulls?state=closed&base=main&per_page=100"):
        if not pr.get("merged_at"):
            continue
        number, author = pr["number"], pr["user"]["login"]
        merged = when(pr["merged_at"])
        details = gh(f"repos/{repo}/pulls/{number}")[0]
        reviews = [r for r in gh(f"repos/{repo}/pulls/{number}/reviews")
                   if r["user"]["login"] != author and r.get("submitted_at")]
        inline = [c for c in gh(f"repos/{repo}/pulls/{number}/comments") if c["user"]["login"] != author]
        approved = any(r["state"] == "APPROVED" and when(r["submitted_at"]) <= merged for r in reviews)
        first = min((when(r["submitted_at"]) for r in reviews), default=None)
        found = bool(inline) or any(
            r["state"] == "CHANGES_REQUESTED" or (r["state"] == "COMMENTED" and (r.get("body") or "").strip())
            for r in reviews)
        opened = when(pr["created_at"])
        if first:
            ready = [when(e["created_at"]) for e in gh(f"repos/{repo}/issues/{number}/events")
                     if e["event"] == "ready_for_review" and when(e["created_at"]) <= first]
            opened = max([opened, *ready])
        rows.append({
            "n": number,
            "sprint": sprint_of(merged),
            "approved": approved,
            "hours": (first - opened).total_seconds() / 3600 if first else None,
            "found": found,
            "size": details["additions"] + details["deletions"],
        })

    def line(name, items):
        hours = [r["hours"] for r in items if r["hours"] is not None]
        approved = sum(r["approved"] for r in items)
        found = sum(r["found"] for r in items)
        return (f"| {name} | {len(items)} | {approved} ({approved / len(items):.0%}) "
                f"| {statistics.median(hours):.1f} h | {found} ({found / len(items):.0%}) "
                f"| {statistics.median(r['size'] for r in items):.0f} | {sum(r['size'] > 400 for r in items)} |")

    print("| Sprint | Merged PRs | Approved by another member before merge | Median time to first review "
          "| Reviews that found a problem | Median size (lines +/-) | PRs > 400 lines |")
    print("|---|---|---|---|---|---|---|")
    for name, _ in SPRINTS:
        items = [r for r in rows if r["sprint"] == name]
        if items:
            print(line(name, items))
    print(line("**Total**", rows))
    print(f"\nPRs not approved before merge: {[r['n'] for r in rows if not r['approved']] or 'none'}")
    print(f"Last merged PR counted: #{max(r['n'] for r in rows)}")


if __name__ == "__main__":
    main()
