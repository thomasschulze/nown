#!/usr/bin/env python3
"""Hook for the CLAUDE.md attribution rule: no model names or IDs and no links
to Claude sessions in commits or PRs.

- PreToolUse Bash: denies `git commit`, `git merge`, `git tag` and
  `gh pr create/edit` whose message (inline or from -F / --file / --body-file)
  breaks the rule.
- PreToolUse GitHub MCP create/update pull request: denies a title or body that
  breaks the rule.
- PostToolUse GitHub MCP create pull request: the tool can append a footer with
  a session link after the agent's text, which no PreToolUse check can see, so
  the agent is told to read the PR back and remove it.

The rules live in scripts/check_attribution.py, shared with the "Attribution"
workflow, which also checks commits made outside Claude Code. It runs on Gitea
and does not see PR titles or descriptions. Like guard_edits.py, the hook fails open: if its input or the shared
rules cannot be read, the tool call goes through and CI still checks.
"""
import json
import os
import re
import sys

COMMAND = re.compile(r"\bgit\b(?:\s+-C\s+\S+)*\s+(?:commit|merge|tag)\b|\bgh\s+pr\s+(?:create|edit)\b")
MESSAGE_FILE = re.compile(r"(?:^|\s)(?:-F|--file|--body-file)(?:=|\s+)(['\"]?)([^\s'\"]+)\1")

POST_CREATE_REMINDER = (
    "The GitHub tool may have appended a footer with a link to this Claude session to the PR "
    "description. CLAUDE.md forbids session links in PRs: read the PR back and, if the footer is "
    "there, remove it with update_pull_request."
)


def emit(event, **fields):
    print(json.dumps({"hookSpecificOutput": {"hookEventName": event, **fields}}))
    sys.exit(0)


def deny(problems):
    listed = "; ".join(f"{description}: {match}" for description, match in problems)
    emit(
        "PreToolUse",
        permissionDecision="deny",
        permissionDecisionReason=(
            "CLAUDE.md: no model names or IDs and no links to Claude sessions in commits or PRs "
            f"({listed}). This rule overrides default attribution trailers and footers; remove them "
            "and retry. A plain 'Co-Authored-By: Claude <noreply@anthropic.com>' is fine."
        ),
    )


def load_rules(root):
    sys.path.insert(0, os.path.join(root, "scripts"))
    from check_attribution import findings  # noqa: E402 (path set above)

    return findings


def bash_text(command, cwd):
    if not COMMAND.search(command):
        return None
    parts = [command]
    for _, path in MESSAGE_FILE.findall(command):
        if path == "-":
            continue
        full = path if os.path.isabs(path) else os.path.join(cwd, path)
        try:
            with open(full, encoding="utf-8") as handle:
                parts.append(handle.read())
        except OSError:
            pass
    return "\n".join(parts)


def main():
    try:
        payload = json.load(sys.stdin)
    except ValueError:
        sys.exit(0)

    event = payload.get("hook_event_name")
    tool = payload.get("tool_name") or ""
    tool_input = payload.get("tool_input") or {}
    cwd = payload.get("cwd") or os.getcwd()
    root = os.environ.get("CLAUDE_PROJECT_DIR") or cwd

    if event == "PostToolUse":
        if tool.endswith("create_pull_request"):
            emit("PostToolUse", additionalContext=POST_CREATE_REMINDER)
        sys.exit(0)

    if tool == "Bash":
        text = bash_text(tool_input.get("command") or "", cwd)
    elif tool.endswith(("create_pull_request", "update_pull_request")):
        text = "\n".join(str(tool_input.get(key) or "") for key in ("title", "body"))
    else:
        text = None
    if not text:
        sys.exit(0)

    try:
        findings = load_rules(root)
    except ImportError:
        sys.exit(0)

    problems = findings(text)
    if problems:
        deny(problems)
    sys.exit(0)


if __name__ == "__main__":
    main()
