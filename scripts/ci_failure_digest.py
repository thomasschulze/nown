#!/usr/bin/env python3
"""Summarises why a CI job failed, in a block that survives log truncation.

The workflows run on Gitea Actions; a bridge outside this repository copies
the result to GitHub, including only the tail of the job log. Post-job steps
(Gradle job summary, checkout cleanup) fill that tail, and Gradle itself does
not print which test failed or why. This script collects the cause from the
build outputs and prints it in one short block:

- failed and erroring JUnit tests (unit tests and instrumented tests) with
  their message and the first lines of the stack trace,
- Android Lint errors and warnings,
- Kotlin compiler errors and Gradle's "What went wrong" sections from a
  captured Gradle log (spotlessCheck, compilation, configuration).

Output:

- stdout: the digest between DIGEST_BEGIN and DIGEST_END, so a log reader can
  cut out exactly this block instead of taking the tail of the log,
- $GITHUB_STEP_SUMMARY (when set): the same digest as Markdown,
- workflow commands (::error file=...,line=...) for annotations.

Absolute paths of the checkout are made relative, which also keeps runner
paths out of the digest. The script never fails the job: it exits 0 even when
it finds nothing or cannot read a file.

    ci_failure_digest.py --title "Android CI" \
        --junit app/build/test-results --lint app/build/reports \
        --gradle-log "$RUNNER_TEMP/gradle.log"
"""
import argparse
import os
import re
import sys
import xml.etree.ElementTree as ET

DIGEST_BEGIN = "=== NOWN FAILURE DIGEST BEGIN ==="
DIGEST_END = "=== NOWN FAILURE DIGEST END ==="

MAX_TESTS = 20
MAX_STACK_LINES = 12
MAX_LINT_ISSUES = 30
MAX_COMPILER_ERRORS = 30
MAX_GRADLE_SECTION_LINES = 25
MAX_ANNOTATIONS = 40

# Lint severities that fail the build here: warningsAsErrors makes warnings fatal.
FAILING_LINT_SEVERITIES = {"Fatal", "Error", "Warning"}

# Kotlin compiler diagnostics: "e: file:///path/File.kt:12:5 message"; older
# versions print "e: /path/File.kt: (12, 5): message".
KOTLIN_ERROR = re.compile(
    r"^e: (?:file://)?(?P<file>[^\s:]+\.kts?)(?::(?P<line>\d+):(?P<col>\d+)|: \((?P<line2>\d+), (?P<col2>\d+)\):?)\s*(?P<message>.*)$",
)
# Log lines from the runner carry an ISO timestamp prefix.
TIMESTAMP_PREFIX = re.compile(r"^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?Z ?")
# A stack frame "at com.nown.app.Foo.bar(Foo.kt:12)".
STACK_FRAME = re.compile(r"at (?P<cls>[\w.$]+)\.[\w$<>]+\((?P<file>[\w$]+\.(?:kt|java)):(?P<line>\d+)\)")


def relative(path, root):
    """Path relative to the checkout; other absolute paths keep only their name."""
    if not path:
        return path
    path = path.removeprefix("file://")
    root = os.path.abspath(root)
    absolute = os.path.abspath(path) if not os.path.isabs(path) else path
    if absolute == root or absolute.startswith(root + os.sep):
        return os.path.relpath(absolute, root)
    if os.path.isabs(path):
        return os.path.basename(path)
    return path


def scrub(text, root):
    """Replaces the checkout path in free text so runner paths stay out of the digest."""
    root = os.path.abspath(root)
    text = text.replace("file://" + root + "/", "").replace(root + "/", "")
    return text


def xml_files(roots):
    for root in roots:
        if os.path.isfile(root) and root.endswith(".xml"):
            yield root
            continue
        for directory, _, names in os.walk(root):
            for name in sorted(names):
                if name.endswith(".xml"):
                    yield os.path.join(directory, name)


def parse_xml(path):
    try:
        return ET.parse(path).getroot()
    except (ET.ParseError, OSError):
        return None


def junit_failures(roots, repo_root):
    """Failed or erroring test cases from JUnit XML reports, de-duplicated."""
    seen = set()
    result = []
    for path in xml_files(roots):
        root = parse_xml(path)
        if root is None or root.tag not in ("testsuite", "testsuites"):
            continue
        for case in root.iter("testcase"):
            for kind in ("failure", "error"):
                problem = case.find(kind)
                if problem is None:
                    continue
                cls = case.get("classname", "")
                name = case.get("name", "")
                if (cls, name) in seen:
                    continue
                seen.add((cls, name))
                details = (problem.text or "").strip()
                message = (problem.get("message") or "").strip()
                if not message and details:
                    message = details.splitlines()[0]
                result.append(
                    {
                        "class": cls,
                        "name": name,
                        "kind": kind,
                        "message": scrub(message, repo_root),
                        "stack": relevant_stack(
                            [scrub(line.rstrip(), repo_root) for line in details.splitlines()],
                            cls,
                        ),
                        "location": test_location(cls, details, repo_root),
                    },
                )
    return result


def relevant_stack(lines, cls):
    """Stack trace up to the test's own last frame; JUnit and reflection frames below it are noise.

    "Caused by" headers after that point are kept because they often name the
    real problem. Without a frame of the test class the trace stays whole.
    """
    outer = cls.split("$")[0]
    last = None
    for index, line in enumerate(lines):
        match = STACK_FRAME.search(line)
        if match and match.group("cls").split("$")[0] == outer:
            last = index
    if last is None:
        return lines
    kept = lines[: last + 1]
    kept += [line for line in lines[last + 1 :] if line.lstrip().startswith("Caused by:")]
    return kept


def test_location(cls, details, repo_root):
    """Source file and line of the failing test, from the first frame in the test class."""
    outer = cls.split("$")[0]
    for match in STACK_FRAME.finditer(details):
        if match.group("cls").split("$")[0] != outer:
            continue
        package = outer.rsplit(".", 1)[0].replace(".", "/") if "." in outer else ""
        for source_set in ("test", "androidTest", "main"):
            for language in ("java", "kotlin"):
                candidate = os.path.join("app", "src", source_set, language, package, match.group("file"))
                if os.path.isfile(os.path.join(repo_root, candidate)):
                    return candidate, int(match.group("line"))
        return None
    return None


def lint_issues(roots, repo_root):
    result = []
    for path in xml_files(roots):
        root = parse_xml(path)
        if root is None or root.tag != "issues":
            continue
        for issue in root.iter("issue"):
            severity = issue.get("severity", "")
            if severity not in FAILING_LINT_SEVERITIES:
                continue
            location = issue.find("location")
            file = relative(location.get("file"), repo_root) if location is not None else None
            line = location.get("line") if location is not None else None
            result.append(
                {
                    "id": issue.get("id", ""),
                    "severity": severity,
                    "message": scrub(issue.get("message", ""), repo_root),
                    "file": file,
                    "line": int(line) if line and line.isdigit() else None,
                },
            )
    return result


def read_log(path):
    if not path:
        return []
    try:
        with open(path, encoding="utf-8", errors="replace") as handle:
            return [TIMESTAMP_PREFIX.sub("", line.rstrip("\n")) for line in handle]
    except OSError:
        return []


def compiler_errors(lines, repo_root):
    result = []
    seen = set()
    for line in lines:
        match = KOTLIN_ERROR.match(line.strip())
        if not match:
            continue
        line_number = match.group("line") or match.group("line2")
        entry = (relative(match.group("file"), repo_root), int(line_number), match.group("message").strip())
        if entry in seen:
            continue
        seen.add(entry)
        result.append({"file": entry[0], "line": entry[1], "message": scrub(entry[2], repo_root)})
    return result


def gradle_sections(lines, repo_root):
    """Each "* What went wrong:" block up to the next "* ..." heading."""
    sections = []
    current = None
    for line in lines:
        stripped = line.strip()
        if stripped == "* What went wrong:":
            current = []
            sections.append(current)
            continue
        if current is None:
            continue
        if stripped.startswith("* ") or stripped.startswith("BUILD FAILED"):
            current = None
            continue
        current.append(scrub(line.rstrip(), repo_root))
    return [trim_blank(section) for section in sections if any(part.strip() for part in section)]


def trim_blank(lines):
    while lines and not lines[0].strip():
        lines = lines[1:]
    while lines and not lines[-1].strip():
        lines = lines[:-1]
    return lines


def capped(lines, limit):
    if len(lines) <= limit:
        return lines
    return lines[:limit] + [f"... ({len(lines) - limit} more lines)"]


def escape_data(value):
    return value.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")


def escape_property(value):
    return escape_data(value).replace(":", "%3A").replace(",", "%2C")


def annotation(level, title, message, file=None, line=None):
    properties = [f"title={escape_property(title)}"]
    if file:
        properties.insert(0, f"file={escape_property(file)}")
        if line:
            properties.insert(1, f"line={line}")
    return f"::{level} {','.join(properties)}::{escape_data(message)}"


def build_digest(title, tests, lint, compiler, sections):
    """Returns (markdown lines, annotation commands)."""
    out = [f"## {title}: failure digest", ""]
    notes = []

    if tests:
        out.append(f"### Failed tests ({len(tests)})")
        out.append("")
        for test in tests[:MAX_TESTS]:
            short_class = test["class"].rsplit(".", 1)[-1]
            out.append(f"- `{short_class}.{test['name']}` ({test['kind']}): {test['message'] or 'no message'}")
            stack = capped([line for line in test["stack"] if line.strip()], MAX_STACK_LINES)
            if stack:
                out.append("")
                out.append("  ```")
                out.extend(f"  {line}" for line in stack)
                out.append("  ```")
            location = test["location"] or (None, None)
            notes.append(
                annotation(
                    "error",
                    f"Test failed: {short_class}.{test['name']}",
                    test["message"] or test["kind"],
                    *location,
                ),
            )
        if len(tests) > MAX_TESTS:
            out.append(f"- ... and {len(tests) - MAX_TESTS} more failed tests")
        out.append("")

    if compiler:
        out.append(f"### Compiler errors ({len(compiler)})")
        out.append("")
        for error in compiler[:MAX_COMPILER_ERRORS]:
            out.append(f"- `{error['file']}:{error['line']}`: {error['message']}")
            notes.append(annotation("error", "Kotlin compiler", error["message"], error["file"], error["line"]))
        if len(compiler) > MAX_COMPILER_ERRORS:
            out.append(f"- ... and {len(compiler) - MAX_COMPILER_ERRORS} more")
        out.append("")

    if lint:
        out.append(f"### Lint issues ({len(lint)})")
        out.append("")
        for issue in lint[:MAX_LINT_ISSUES]:
            where = f"`{issue['file']}:{issue['line']}`" if issue["line"] else f"`{issue['file'] or '?'}`"
            out.append(f"- {issue['severity']} `{issue['id']}` at {where}: {issue['message']}")
            notes.append(
                annotation("error", f"Lint {issue['id']}", issue["message"], issue["file"], issue["line"]),
            )
        if len(lint) > MAX_LINT_ISSUES:
            out.append(f"- ... and {len(lint) - MAX_LINT_ISSUES} more")
        out.append("")

    if sections:
        out.append("### Gradle: what went wrong")
        out.append("")
        for section in sections:
            out.append("```")
            out.extend(capped(section, MAX_GRADLE_SECTION_LINES))
            out.append("```")
            out.append("")

    if not (tests or compiler or lint or sections):
        out.append(
            "No failed tests, lint issues or Gradle errors found in the build outputs. "
            "The failure happened outside Gradle (setup, runner, emulator); see the failed step's log.",
        )
        out.append("")

    return out, notes[:MAX_ANNOTATIONS]


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--title", default="CI")
    parser.add_argument("--junit", action="append", default=[], help="JUnit XML file or directory (repeatable)")
    parser.add_argument("--lint", action="append", default=[], help="Lint XML file or directory (repeatable)")
    parser.add_argument("--gradle-log", help="captured Gradle console output")
    parser.add_argument("--repo-root", default=os.getcwd())
    parser.add_argument("--no-annotations", action="store_true")
    args = parser.parse_args(argv)

    repo_root = os.path.abspath(args.repo_root)
    log = read_log(args.gradle_log)
    digest, notes = build_digest(
        args.title,
        junit_failures(args.junit, repo_root),
        lint_issues(args.lint, repo_root),
        compiler_errors(log, repo_root),
        gradle_sections(log, repo_root),
    )
    text = "\n".join(digest).rstrip() + "\n"

    print(DIGEST_BEGIN)
    print(text, end="")
    print(DIGEST_END)

    if not args.no_annotations:
        for note in notes:
            print(note)

    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        try:
            with open(summary, "a", encoding="utf-8") as handle:
                handle.write(text + "\n")
        except OSError:
            pass
    return 0


if __name__ == "__main__":
    sys.exit(main())
