#!/usr/bin/env python3
"""Checks commit messages and PR text for the CLAUDE.md attribution rule.

CLAUDE.md forbids model names or IDs and links to Claude sessions in commits,
PRs, code and docs. Agent environments add both by default (commit trailers,
PR footers), and a rule that only lives in CLAUDE.md is not always followed,
so it is checked here. A plain "Co-Authored-By: Claude <noreply@anthropic.com>"
and a "Generated with Claude Code" line without a session link are allowed.

Used by the Claude Code hook .claude/hooks/guard_attribution.py and by the
"Attribution" workflow.

    check_attribution.py --text-env PR_BODY       # text from environment variables (repeatable)
    check_attribution.py --commits BASE HEAD      # commit messages in BASE..HEAD
"""
import argparse
import os
import re
import subprocess
import sys

MODEL_FAMILIES = "Opus|Sonnet|Haiku|Fable"

RULES = [
    (
        re.compile(r"claude\.ai/code/session_", re.IGNORECASE),
        "link to a Claude session",
    ),
    (
        re.compile(r"^\s*Claude-Session:", re.IGNORECASE | re.MULTILINE),
        "Claude-Session trailer",
    ),
    (
        re.compile(r"\bclaude-(?:" + MODEL_FAMILIES + r")-\d", re.IGNORECASE),
        "model ID",
    ),
    (
        # "Claude Opus 5.5", "Sonnet 4", "Haiku 4.5": a family name followed by a version.
        re.compile(r"\b(?:Claude\s+)?(?:" + MODEL_FAMILIES + r")\s+\d+(?:\.\d+)?\b"),
        "model name",
    ),
]


def findings(text):
    """Returns one entry per violation: (description, matched text)."""
    result = []
    for pattern, description in RULES:
        for match in pattern.finditer(text or ""):
            result.append((description, match.group(0).strip()))
    return result


def commit_messages(base, head):
    out = subprocess.run(
        ["git", "log", "--format=%H%x00%B%x01", f"{base}..{head}"],
        check=True,
        capture_output=True,
        text=True,
    ).stdout
    for entry in out.split("\x01"):
        if "\x00" in entry:
            sha, message = entry.strip().split("\x00", 1)
            yield sha[:7], message


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument(
        "--text-env",
        metavar="VAR",
        action="append",
        default=[],
        help="check the text in this environment variable (repeatable)",
    )
    parser.add_argument("--commits", nargs=2, metavar=("BASE", "HEAD"), help="check commit messages in BASE..HEAD")
    args = parser.parse_args()
    if not args.text_env and not args.commits:
        parser.error("give --text-env or --commits")

    problems = []
    for name in args.text_env:
        for description, match in findings(os.environ.get(name, "")):
            problems.append(f"{name}: {description}: {match}")
    if args.commits:
        for sha, message in commit_messages(*args.commits):
            for description, match in findings(message):
                problems.append(f"commit {sha}: {description}: {match}")

    for problem in problems:
        print(f"::error::{problem}" if os.environ.get("GITHUB_ACTIONS") else problem)
    if problems:
        print(
            "CLAUDE.md: no model names or IDs and no links to Claude sessions in commits or PRs. "
            "Remove them from the PR description, or reword the commits.",
            file=sys.stderr,
        )
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
