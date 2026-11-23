#!/usr/bin/env python3
"""Mechanical check for CLAUDE.md hard rules 1 and 2 on a commit range.

Hard rule 1: foreground detection, polling intervals and blocking timings
change only for a reproducible bug. Hard rule 2: a change to OverlayPolicyTest
expectations is a behaviour change and needs the full device checklist.

This finds what can be decided from the diff alone, without an LLM and without
sending code anywhere:

- changed files in the rule 1 and rule 2 areas,
- timing values (numeric `*_MS` / `*_MILLIS` constants, `*Ms` arguments of
  enum entries such as ReliabilityProfile) that change, appear, disappear or
  move out of a rule 1 file, matched by name so a moved constant is still
  compared,
- numeric literals added or removed in rule 1 Kotlin files (an inlined delay),
- changed attributes of the accessibility service config,
- removed or changed assertion lines in OverlayPolicyTest.

Indirect effects (for example a coordinator change that shifts timing) are not
detected; the blocker-guard subagent and the device test cover those.

    check_blocker_rules.py BASE HEAD    # prints a Markdown report

In a workflow run (Gitea Actions) the verdict is also written to $GITHUB_OUTPUT.
"""
import argparse
import os
import re
import subprocess
import sys

MAIN = "app/src/main/"
SRC = MAIN + "java/com/nown/app/"
TEST = "app/src/test/java/com/nown/app/"
ACCESSIBILITY_CONFIG = MAIN + "res/xml/accessibility_service_config.xml"

# Same scope as hard rule 1 in CLAUDE.md and the edit hook guard_edits.py.
RULE_1_PATHS = [
    SRC + "blocking/detector/",
    SRC + "blocking/service/",
    SRC + "device/DeviceProfile.kt",
    ACCESSIBILITY_CONFIG,
]
POLICY = SRC + "blocking/policy/OverlayPolicy.kt"
POLICY_TEST = TEST + "blocking/policy/OverlayPolicyTest.kt"
RULE_2_PATHS = [POLICY, POLICY_TEST]

NOT_AFFECTED = "NOT AFFECTED"
BLOCKER_AREA = "BLOCKER AREA"
RULE_1 = "RULE 1"
RULE_2 = "RULE 2"
LEVELS = [NOT_AFFECTED, BLOCKER_AREA, RULE_1, RULE_2]

TIMING_CONST = re.compile(r"\bconst\s+val\s+([A-Z][A-Z0-9_]*(?:_MS|_MILLIS))\s*(?::\s*\w+\s*)?=\s*([0-9][0-9_]*)L?\b")
ENUM_ENTRY = re.compile(r"\b([A-Z][A-Z0-9_]+)\s*\(([^()]*)\)")
TIMING_ARG = re.compile(r"\b(\w+(?:Ms|Millis))\s*=\s*([0-9][0-9_]*)L?\b")
NUMERIC_LITERAL = re.compile(r"(?<![\w.])[0-9][0-9_]*L\b|(?<![\w.])[0-9][0-9_]{2,}\b")
XML_ATTRIBUTE = re.compile(r"\bandroid:(\w+)\s*=\s*\"([^\"]*)\"")
ASSERTION_CALL = re.compile(r"\b(?:assert\w*|verify\w*)\(")
COMMENT_LINE = re.compile(r"^\s*(?://|\*|/\*)")
TRAILING_COMMA = re.compile(r",(?=[)\]}>])")

MARKER = "<!-- blocker-rules-check -->"


def in_paths(path, paths):
    return any(path == p or (p.endswith("/") and path.startswith(p)) for p in paths)


def is_rule_1(path):
    return in_paths(path, RULE_1_PATHS)


def is_rule_2(path):
    return in_paths(path, RULE_2_PATHS)


def number(text):
    return int(text.replace("_", ""))


def timing_values(path, text):
    """Timing values in one Kotlin file: {key: (path, value)}."""
    values = {}
    for name, value in TIMING_CONST.findall(text):
        values[name] = (path, number(value))
    for entry, args in ENUM_ENTRY.findall(text):
        for name, value in TIMING_ARG.findall(args):
            values[f"{entry}.{name}"] = (path, number(value))
    return values


def compare_timing(base, head):
    """Compares {key: [(path, value)]} maps; returns findings for rule 1 values.

    A value counts when it lived in a rule 1 file before or lives in one now,
    so constants in feature code are ignored but a constant moved out of a
    rule 1 file is still compared.
    """
    findings = []
    for key in sorted(set(base) | set(head)):
        before = base.get(key, [])
        after = head.get(key, [])
        if not any(is_rule_1(p) for p, _ in before + after):
            continue
        before_values = sorted({v for _, v in before})
        after_values = sorted({v for _, v in after})
        where = (after or before)[0][0]
        if not after:
            findings.append((RULE_1, where, f"timing value `{key}` removed (was {fmt(before_values)})"))
        elif not before:
            findings.append((RULE_1, where, f"timing value `{key}` added ({fmt(after_values)})"))
        elif before_values != after_values:
            findings.append((RULE_1, where, f"timing value `{key}` changed: {fmt(before_values)} → {fmt(after_values)}"))
        elif sorted(p for p, _ in before) != sorted(p for p, _ in after):
            moved_to = ", ".join(sorted({f"`{p}`" for p, _ in after}))
            findings.append((BLOCKER_AREA, where, f"timing value `{key}` moved to {moved_to}, value unchanged"))
    return findings


def fmt(values):
    return " / ".join(f"{v:,} ms".replace(",", "_") for v in values)


def xml_attributes(text):
    return dict(XML_ATTRIBUTE.findall(text or ""))


def compare_accessibility_config(base_text, head_text):
    before, after = xml_attributes(base_text), xml_attributes(head_text)
    findings = []
    for name in sorted(set(before) | set(after)):
        if before.get(name) != after.get(name):
            findings.append(
                (
                    RULE_1,
                    ACCESSIBILITY_CONFIG,
                    f"accessibility config `android:{name}`: `{before.get(name, '—')}` → `{after.get(name, '—')}`",
                ),
            )
    return findings


def normalized(text):
    """Kotlin or XML text without formatting: comments, whitespace, trailing commas, import order.

    ktlint and Spotless rewrap lines and add trailing commas; such a change must
    not count as a change of detection, timing or expectations.
    """
    lines = [line.strip() for line in (text or "").splitlines() if line.strip() and not COMMENT_LINE.match(line)]
    imports = sorted(line for line in lines if line.startswith("import "))
    code = [line for line in lines if not line.startswith("import ")]
    return TRAILING_COMMA.sub("", re.sub(r"\s+", "", "".join(imports + code)))


def assertion_calls(text):
    """Every assert…(…) / verify…(…) call as formatting-free text, with balanced parentheses."""
    code = normalized(text)
    calls = []
    for match in ASSERTION_CALL.finditer(code):
        depth, end = 0, match.end() - 1
        for end in range(match.end() - 1, len(code)):
            depth += {"(": 1, ")": -1}.get(code[end], 0)
            if depth == 0:
                break
        calls.append(code[match.start() : end + 1])
    return calls


def changed_lines(diff):
    """Splits a unified diff (-U0) into removed and added code lines."""
    removed, added = [], []
    for line in diff.splitlines():
        if line.startswith(("---", "+++")):
            continue
        if line.startswith("-"):
            removed.append(line[1:])
        elif line.startswith("+"):
            added.append(line[1:])
    return removed, added


def literal_changes(path, diff):
    """Numeric literals added or removed in a rule 1 Kotlin file, outside timing constants."""
    removed, added = changed_lines(diff)

    def literals(lines):
        found = []
        for line in lines:
            if COMMENT_LINE.match(line) or TIMING_CONST.search(line) or TIMING_ARG.search(line):
                continue
            found.extend(number(m.rstrip("L")) for m in NUMERIC_LITERAL.findall(line))
        return sorted(found)

    before, after = literals(removed), literals(added)
    if before == after:
        return []
    return [(RULE_1, path, f"numeric literals changed: {fmt_plain(before)} → {fmt_plain(after)}")]


def fmt_plain(values):
    return ", ".join(str(v) for v in values) if values else "none"


def assertion_changes(base_text, head_text):
    remaining = list(assertion_calls(head_text))
    gone = []
    for call in assertion_calls(base_text):
        if call in remaining:
            remaining.remove(call)
        else:
            gone.append(call)
    if not gone:
        # New tests pin the current behaviour; that is what rule 2 asks for, not a change of it.
        return [(NOT_AFFECTED, POLICY_TEST, f"{len(remaining)} assertions added, none removed or changed")]
    count = len(gone)
    return [
        (
            RULE_2,
            POLICY_TEST,
            f"{count} assertion{'s' if count != 1 else ''} removed or changed, {len(remaining)} new",
        ),
    ]


def verdict(findings):
    return max((level for level, _, _ in findings), key=LEVELS.index, default=NOT_AFFECTED)


REQUIREMENTS = {
    NOT_AFFECTED: "No requirement from hard rules 1 and 2.",
    BLOCKER_AREA: (
        "Blocker files changed, but no timing value and no `OverlayPolicyTest` expectation. Check that "
        "detection, timing and blocking decisions behave the same; device sections *Blocking*, *Runtime "
        "resilience* and the *Quick smoke test*."
    ),
    RULE_1: (
        "Timing changed: the PR must name the reproducible bug it fixes (device, OS version, steps, observed "
        "vs expected). Device sections *Blocking*, *Runtime resilience* and the full *Quick smoke test*."
    ),
    RULE_2: (
        "Blocking behaviour changed: the PR must explain why the old expectation was wrong, and the whole "
        "`REGRESSION_TESTS.md` checklist is needed on the device."
    ),
}


def render(findings, areas):
    result = verdict(findings)
    # The CI bridge (thomasschulze/ci-tools) reads this exact line from the log to show the
    # verdict in the GitHub status description; keep its wording.
    lines = [MARKER, f"**Blocker rules check: {result}**", ""]
    if findings:
        lines += ["| File | Rule | Finding |", "|---|---|---|"]
        for level, path, message in findings:
            lines.append(f"| `{path}` | {level} | {message} |")
        lines.append("")
    if areas:
        lines.append("Changed files in the rule 1 and 2 areas: " + ", ".join(f"`{p}`" for p in areas) + ".")
        lines.append("")
    lines.append(f"**Required:** {REQUIREMENTS[result]}")
    lines.append("")
    lines.append(
        "_Mechanical check (`scripts/check_blocker_rules.py`): it does not see indirect effects. For those, run "
        "the `blocker-guard` subagent in a Claude Code session._",
    )
    return "\n".join(lines) + "\n", result


def git(*args):
    # errors="replace": a binary blob (such as gradle-wrapper.jar) must not crash the check.
    return subprocess.run(["git", *args], check=True, capture_output=True, text=True, errors="replace").stdout


def file_at(rev, path):
    try:
        return git("show", f"{rev}:{path}")
    except subprocess.CalledProcessError:
        return None


def kotlin_files(rev):
    return [p for p in git("ls-tree", "-r", "--name-only", rev, "--", MAIN).splitlines() if p.endswith(".kt")]


def all_timing_values(rev):
    values = {}
    for path in kotlin_files(rev):
        for key, entry in timing_values(path, file_at(rev, path) or "").items():
            values.setdefault(key, []).append(entry)
    return values


def check(base, head):
    base = git("merge-base", base, head).strip()
    changed = [p for p in git("diff", "--name-only", "--no-renames", base, head).splitlines() if p]
    areas = [p for p in changed if is_rule_1(p) or is_rule_2(p)]

    findings = compare_timing(all_timing_values(base), all_timing_values(head))
    for path in areas:
        before, after = file_at(base, path), file_at(head, path)
        if path in areas and before is not None and after is not None and normalized(before) == normalized(after):
            findings.append((NOT_AFFECTED, path, "formatting only"))
        elif path == ACCESSIBILITY_CONFIG:
            findings += compare_accessibility_config(before, after)
        elif is_rule_1(path) and path.endswith(".kt"):
            findings += literal_changes(path, git("diff", "-U0", base, head, "--", path))
        elif path == POLICY_TEST:
            findings += assertion_changes(before, after)
        elif path == POLICY:
            # Rule 2 is about expectations: a policy change with unchanged assertions is
            # pinned by the characterization tests, but untested decisions may still move.
            findings.append((BLOCKER_AREA, path, "`OverlayPolicy` changed; check `OverlayPolicyTest` below"))

    flagged = {path for _, path, _ in findings}
    for path in areas:
        if path not in flagged:
            findings.append((BLOCKER_AREA, path, "file changed"))
    return render(findings, areas)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("base")
    parser.add_argument("head")
    args = parser.parse_args()

    report, result = check(args.base, args.head)
    sys.stdout.write(report)
    output = os.environ.get("GITHUB_OUTPUT")
    if output:
        with open(output, "a", encoding="utf-8") as handle:
            handle.write(f"verdict={result}\n")
    return 0


if __name__ == "__main__":
    sys.exit(main())
