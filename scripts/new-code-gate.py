#!/usr/bin/env python3
"""Quality gate on new code (#207): coverage of the backend lines changed since a base ref.

SonarQube runs only on our machines (docs/quality/sonarqube.md), so CI cannot ask it for its quality gate.
This script applies the coverage condition of the Sonar way gate with the JaCoCo report of the same build:

    coverage on new code = (covered lines + covered branches) / (lines to cover + branches)

counted only on the executable lines of `backend/src/main/java` that were added or changed since the base
ref (default: the v1.0.0 tag), the same formula SonarQube uses. It fails when the value is below the minimum.

Usage (from the repository root, after `./mvnw verify`, with the base ref fetched):

    python3 scripts/new-code-gate.py [--base v1.0.0] [--minimum 80]
        [--report backend/target/site/jacoco/jacoco.xml]

Writes a Markdown table to $GITHUB_STEP_SUMMARY when it is set. Method: docs/quality/sonarqube.md, section 7.
"""
import argparse
import os
import re
import subprocess
import sys
import xml.etree.ElementTree as ET

SOURCE_ROOT = "backend/src/main/java/"
HUNK = re.compile(r"^@@ -\d+(?:,\d+)? \+(\d+)(?:,(\d+))? @@")


def changed_lines(base):
    """Added or changed line numbers per Java file under SOURCE_ROOT, from the merge base with `base`."""
    diff = subprocess.run(
        ["git", "diff", "--unified=0", "--diff-filter=AMR", f"{base}...HEAD", "--", f"{SOURCE_ROOT}*.java"],
        check=True, capture_output=True, text=True).stdout
    lines, current = {}, None
    for line in diff.splitlines():
        if line.startswith("+++ "):
            path = line[4:].removeprefix("b/")
            current = path.removeprefix(SOURCE_ROOT) if path.startswith(SOURCE_ROOT) else None
        elif current and (match := HUNK.match(line)):
            start, count = int(match.group(1)), int(match.group(2) or 1)
            lines.setdefault(current, set()).update(range(start, start + count))
    return lines


def count(element, attribute):
    return int(element.get(attribute, "0"))


def coverage_per_line(report):
    """{"pt/upt/.../Foo.java": {line: (missed instr., covered instr., missed branches, covered branches)}}"""
    result = {}
    for package in ET.parse(report).getroot().iter("package"):
        for source in package.iter("sourcefile"):
            key = f"{package.get('name')}/{source.get('name')}"
            result[key] = {count(line, "nr"): tuple(count(line, name) for name in ("mi", "ci", "mb", "cb"))
                           for line in source.iter("line")}
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--base", default="v1.0.0")
    parser.add_argument("--minimum", type=float, default=80.0)
    parser.add_argument("--report", default="backend/target/site/jacoco/jacoco.xml")
    args = parser.parse_args()

    coverage = coverage_per_line(args.report)
    rows, total_to_cover, total_covered = [], 0, 0
    for path, numbers in sorted(changed_lines(args.base).items()):
        lines = coverage.get(path, {})
        to_cover = covered = 0
        uncovered = []
        for number in sorted(numbers & lines.keys()):
            _, ci, mb, cb = lines[number]
            to_cover += 1 + mb + cb
            covered += (1 if ci > 0 else 0) + cb
            if ci == 0 or mb > 0:
                uncovered.append(number)
        if to_cover:
            rows.append((path, covered, to_cover, uncovered))
            total_to_cover += to_cover
            total_covered += covered

    out = [f"### New code since `{args.base}`: coverage (minimum {args.minimum:.0f} %)", ""]
    if not total_to_cover:
        out.append("No executable backend line was added or changed: the gate passes.")
        passed = True
    else:
        value = 100.0 * total_covered / total_to_cover
        passed = value >= args.minimum
        out += [f"**{value:.1f} %** ({total_covered} of {total_to_cover} lines and branches): "
                + ("passed" if passed else "**failed**"), "",
                "| File | Covered | Lines not or partly covered |", "|---|---|---|"]
        for path, covered, to_cover, uncovered in rows:
            shown = ", ".join(map(str, uncovered[:15])) + (" …" if len(uncovered) > 15 else "")
            out.append(f"| `{path}` | {100.0 * covered / to_cover:.1f} % ({covered}/{to_cover}) | {shown or '—'} |")

    text = "\n".join(out) + "\n"
    print(text)
    if os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as summary:
            summary.write(text)
    if not passed:
        print(f"::error::Coverage on new code is below {args.minimum:.0f} % (#207, docs/quality/sonarqube.md)")
    return 0 if passed else 1


if __name__ == "__main__":
    sys.exit(main())
