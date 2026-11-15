#!/usr/bin/env python3
"""PreToolUse hook for Edit/MultiEdit/Write: enforces CLAUDE.md hard rules.

- Rule 8: an edit that adds the INTERNET permission to a manifest is denied.
- Rules 1 and 2: edits to the blocker's detection, timing and policy code ask
  the user first, because those changes need a reproducible bug and a device
  test.

The hook fails open: if its input cannot be read it lets the edit through, so a
broken hook never blocks unrelated work. CI still runs ProjectRulesTest.
"""
import json
import os
import sys

NETWORK_PERMISSION = "android.permission.INTERNET"

SRC = "app/src/main/java/com/nown/app/"
TEST = "app/src/test/java/com/nown/app/"

TIMING_RULE = (
    "CLAUDE.md hard rule 1: foreground detection, polling intervals, blocking "
    "timings and device reliability profiles change only for a reproducible bug. "
    "Confirm only if this edit fixes one."
)
POLICY_RULE = (
    "CLAUDE.md hard rule 2: changing OverlayPolicy behaviour or OverlayPolicyTest "
    "expectations changes the blocking engine. Confirm only if the "
    "full device checklist from REGRESSION_TESTS.md is planned."
)

# (path prefix or exact path, reason)
GUARDED_PATHS = [
    (SRC + "blocking/detector/", TIMING_RULE),
    (SRC + "blocking/service/", TIMING_RULE),
    (SRC + "device/DeviceProfile.kt", TIMING_RULE),
    (SRC + "blocking/policy/OverlayPolicy.kt", POLICY_RULE),
    (TEST + "blocking/policy/OverlayPolicyTest.kt", POLICY_RULE),
]


def decide(decision, reason):
    print(json.dumps({
        "hookSpecificOutput": {
            "hookEventName": "PreToolUse",
            "permissionDecision": decision,
            "permissionDecisionReason": reason,
        }
    }))
    sys.exit(0)


def new_text(tool_input):
    parts = [tool_input.get("new_string"), tool_input.get("content")]
    parts += [edit.get("new_string") for edit in tool_input.get("edits") or []]
    return "\n".join(p for p in parts if isinstance(p, str))


def main():
    try:
        payload = json.load(sys.stdin)
    except ValueError:
        sys.exit(0)

    tool_input = payload.get("tool_input") or {}
    file_path = tool_input.get("file_path")
    if not isinstance(file_path, str):
        sys.exit(0)

    root = os.environ.get("CLAUDE_PROJECT_DIR") or payload.get("cwd") or os.getcwd()
    rel = os.path.relpath(os.path.abspath(file_path), os.path.abspath(root)).replace(os.sep, "/")

    if rel.endswith("AndroidManifest.xml") and NETWORK_PERMISSION in new_text(tool_input):
        decide("deny", "CLAUDE.md hard rule 8: Nown stays offline, no " + NETWORK_PERMISSION + ".")

    for guarded, reason in GUARDED_PATHS:
        if rel == guarded or (guarded.endswith("/") and rel.startswith(guarded)):
            decide("ask", reason)

    sys.exit(0)


if __name__ == "__main__":
    main()
