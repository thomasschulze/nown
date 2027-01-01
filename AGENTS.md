# Agent instructions

Read [CLAUDE.md](CLAUDE.md) in full before you change anything. Despite its name
its rules apply to every coding agent and contributor, whatever the tool, and it
says which pages in `docs/` to read for which change.

Claude Code loads the following by itself. With another tool, do it by hand:

- **Hooks do not run for you.** Before editing `blocking/detector`,
  `blocking/service`, `device/DeviceProfile.kt`,
  `accessibility_service_config.xml`, `OverlayPolicy` or `OverlayPolicyTest`,
  check hard rules 1 and 2 and ask the owner to confirm the edit. Before committing, check the message for links to agent sessions.
- **Skills and subagents are plain Markdown.** Read and follow
  `.claude/skills/new-screen/SKILL.md` for a new screen or card,
  `.claude/skills/device-checklist/SKILL.md` for the device-test part of a PR,
  and `.claude/agents/blocker-guard.md` before a PR that touches `app/src/main`,
  Gradle files or ProGuard rules.

Before editing, look at the branch and the working tree, and leave changes that
are not yours as they are.
