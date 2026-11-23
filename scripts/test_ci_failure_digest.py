#!/usr/bin/env python3
"""Tests for scripts/ci_failure_digest.py.

    python3 -m unittest discover -s scripts -p 'test_ci_failure_digest.py'
"""
import contextlib
import io
import os
import sys
import tempfile
import unittest

SCRIPTS = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, SCRIPTS)

import ci_failure_digest as digest  # noqa: E402 (path set above)

JUNIT_FAILURE = """<?xml version="1.0" encoding="UTF-8"?>
<testsuite name="com.nown.app.ci.ProbeTest" tests="2" failures="1" errors="0">
  <testcase name="passes" classname="com.nown.app.ci.ProbeTest" time="0.01"/>
  <testcase name="fails" classname="com.nown.app.ci.ProbeTest" time="0.02">
    <failure message="java.lang.AssertionError: Intentional failure" type="java.lang.AssertionError">java.lang.AssertionError: Intentional failure
\tat org.junit.Assert.fail(Assert.java:89)
\tat com.nown.app.ci.ProbeTest.fails(ProbeTest.kt:9)
</failure>
  </testcase>
</testsuite>
"""

JUNIT_ERROR = """<?xml version="1.0" encoding="UTF-8"?>
<testsuites>
  <testsuite name="Smoke">
    <testcase name="overlayAppears" classname="com.nown.app.e2e.BlockingSmokeTest">
      <error>java.lang.IllegalStateException: overlay missing
\tat com.nown.app.e2e.BlockingSmokeTest.overlayAppears(BlockingSmokeTest.kt:40)</error>
    </testcase>
  </testsuite>
</testsuites>
"""

LINT = """<?xml version="1.0" encoding="UTF-8"?>
<issues format="6" by="lint">
  <issue id="UnusedResources" severity="Warning" message="The resource `R.string.old` appears to be unused">
    <location file="{root}/app/src/main/res/values/strings.xml" line="12" column="13"/>
  </issue>
  <issue id="GradleDependency" severity="Information" message="A newer version is available">
    <location file="{root}/app/build.gradle.kts" line="3"/>
  </issue>
</issues>
"""

GRADLE_LOG = """2026-11-18T17:37:01.0000000Z > Task :app:compileDebugKotlin FAILED
2026-11-18T17:37:01.1000000Z e: file://{root}/app/src/main/java/com/nown/app/Foo.kt:12:5 Unresolved reference 'bar'.
2026-11-18T17:37:01.1000000Z e: file://{root}/app/src/main/java/com/nown/app/Foo.kt:12:5 Unresolved reference 'bar'.
2026-11-18T17:37:02.0000000Z
2026-11-18T17:37:02.0000000Z FAILURE: Build failed with an exception.
2026-11-18T17:37:02.0000000Z
2026-11-18T17:37:02.0000000Z * What went wrong:
2026-11-18T17:37:02.0000000Z Execution failed for task ':app:compileDebugKotlin'.
2026-11-18T17:37:02.0000000Z > Compilation error. See log for more details
2026-11-18T17:37:02.0000000Z
2026-11-18T17:37:02.0000000Z * Try:
2026-11-18T17:37:02.0000000Z > Run with --info option to get more log output.
2026-11-18T17:37:02.0000000Z
2026-11-18T17:37:02.0000000Z * Exception is:
2026-11-18T17:37:02.0000000Z org.gradle.api.tasks.TaskExecutionException: Execution failed
2026-11-18T17:37:02.0000000Z BUILD FAILED in 1m
"""


class DigestTestCase(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = self.tmp.name
        self.addCleanup(self.tmp.cleanup)

    def write(self, relative_path, content):
        path = os.path.join(self.root, relative_path)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w", encoding="utf-8") as handle:
            handle.write(content.replace("{root}", self.root))
        return path

    def run_digest(self, *args):
        stdout = io.StringIO()
        summary = os.path.join(self.root, "summary.md")
        env = {"GITHUB_STEP_SUMMARY": summary}
        with contextlib.redirect_stdout(stdout), patched_env(env):
            code = digest.main(["--repo-root", self.root, *args])
        with open(summary, encoding="utf-8") as handle:
            return code, stdout.getvalue(), handle.read()


@contextlib.contextmanager
def patched_env(values):
    old = {key: os.environ.get(key) for key in values}
    os.environ.update(values)
    try:
        yield
    finally:
        for key, value in old.items():
            if value is None:
                os.environ.pop(key, None)
            else:
                os.environ[key] = value


class JUnitTest(DigestTestCase):
    def test_reports_failed_test_with_message_and_source_location(self):
        self.write("app/src/test/java/com/nown/app/ci/ProbeTest.kt", "class ProbeTest\n")
        self.write("app/build/test-results/testDebugUnitTest/TEST-ProbeTest.xml", JUNIT_FAILURE)

        code, out, summary = self.run_digest("--title", "Android CI", "--junit", os.path.join(self.root, "app/build"))

        self.assertEqual(code, 0)
        self.assertIn("### Failed tests (1)", summary)
        self.assertIn("`ProbeTest.fails` (failure): java.lang.AssertionError: Intentional failure", summary)
        self.assertIn("ProbeTest.kt:9", summary)
        self.assertNotIn("passes", summary)
        self.assertIn(
            "::error file=app/src/test/java/com/nown/app/ci/ProbeTest.kt,line=9,"
            "title=Test failed%3A ProbeTest.fails::java.lang.AssertionError: Intentional failure",
            out,
        )

    def test_error_without_message_uses_first_stack_line_and_testsuites_root(self):
        self.write("results/connected/TEST-smoke.xml", JUNIT_ERROR)

        _, out, summary = self.run_digest("--junit", os.path.join(self.root, "results"))

        self.assertIn("`BlockingSmokeTest.overlayAppears` (error): java.lang.IllegalStateException: overlay missing", summary)
        # The source file does not exist in the checkout, so the annotation has no file.
        self.assertIn("::error title=Test failed%3A BlockingSmokeTest.overlayAppears::", out)

    def test_same_test_in_two_reports_is_listed_once(self):
        self.write("a/TEST-1.xml", JUNIT_FAILURE)
        self.write("b/TEST-1.xml", JUNIT_FAILURE)

        _, _, summary = self.run_digest("--junit", os.path.join(self.root, "a"), "--junit", os.path.join(self.root, "b"))

        self.assertIn("### Failed tests (1)", summary)

    def test_long_stack_traces_are_capped(self):
        frames = "\n".join(f"\tat com.example.Frame.call{i}(Frame.kt:{i})" for i in range(40))
        self.write("r/TEST-long.xml", JUNIT_FAILURE.replace("\tat org.junit.Assert.fail(Assert.java:89)", frames))

        _, _, summary = self.run_digest("--junit", os.path.join(self.root, "r"))

        self.assertIn("more lines)", summary)
        self.assertNotIn("call39", summary)

    def test_frames_below_the_test_are_dropped_but_causes_kept(self):
        tail = (
            "\tat com.nown.app.ci.ProbeTest.fails(ProbeTest.kt:9)\n"
            "\tat java.base/java.lang.reflect.Method.invoke(Method.java:565)\n"
            "\tat org.junit.runners.ParentRunner.runLeaf(ParentRunner.java:366)\n"
            "Caused by: java.io.IOException: disk full\n"
            "\tat com.example.Io.write(Io.kt:3)\n"
        )
        self.write(
            "r/TEST-cause.xml",
            JUNIT_FAILURE.replace("\tat com.nown.app.ci.ProbeTest.fails(ProbeTest.kt:9)\n", tail),
        )

        _, _, summary = self.run_digest("--junit", os.path.join(self.root, "r"))

        self.assertIn("ProbeTest.kt:9", summary)
        self.assertIn("Caused by: java.io.IOException: disk full", summary)
        self.assertNotIn("Method.invoke", summary)
        self.assertNotIn("ParentRunner", summary)

    def test_unreadable_xml_is_ignored(self):
        self.write("r/TEST-broken.xml", "<testsuite><testcase")

        code, _, summary = self.run_digest("--junit", os.path.join(self.root, "r"))

        self.assertEqual(code, 0)
        self.assertIn("No failed tests", summary)


class LintTest(DigestTestCase):
    def test_reports_failing_severities_with_relative_paths(self):
        self.write("app/build/reports/lint-results-debug.xml", LINT)

        _, out, summary = self.run_digest("--lint", os.path.join(self.root, "app/build/reports"))

        self.assertIn("### Lint issues (1)", summary)
        self.assertIn("Warning `UnusedResources` at `app/src/main/res/values/strings.xml:12`", summary)
        self.assertNotIn("GradleDependency", summary)
        self.assertNotIn(self.root, summary)
        self.assertIn("::error file=app/src/main/res/values/strings.xml,line=12,title=Lint UnusedResources::", out)

    def test_junit_directory_ignores_lint_xml_and_vice_versa(self):
        self.write("reports/lint-results-debug.xml", LINT)
        self.write("reports/TEST-1.xml", JUNIT_FAILURE)

        _, _, summary = self.run_digest("--junit", os.path.join(self.root, "reports"))

        self.assertIn("### Failed tests (1)", summary)
        self.assertNotIn("Lint issues", summary)


class GradleLogTest(DigestTestCase):
    def test_compiler_errors_and_what_went_wrong(self):
        log = self.write("gradle.log", GRADLE_LOG)

        _, out, summary = self.run_digest("--gradle-log", log)

        self.assertIn("### Compiler errors (1)", summary)
        self.assertIn("`app/src/main/java/com/nown/app/Foo.kt:12`: Unresolved reference 'bar'.", summary)
        self.assertIn("Execution failed for task ':app:compileDebugKotlin'.", summary)
        self.assertNotIn("Run with --info", summary)
        self.assertNotIn("TaskExecutionException", summary)
        self.assertNotIn("2026-11-18T", summary)
        self.assertNotIn(self.root, summary)
        self.assertIn("::error file=app/src/main/java/com/nown/app/Foo.kt,line=12,title=Kotlin compiler::", out)

    def test_old_kotlin_error_format(self):
        log = self.write("gradle.log", "e: /x/app/src/main/java/A.kt: (3, 7): Type mismatch\n")

        _, _, summary = self.run_digest("--gradle-log", log)

        self.assertIn("`A.kt:3`: Type mismatch", summary)

    def test_spotless_section(self):
        log = self.write(
            "gradle.log",
            "* What went wrong:\nExecution failed for task ':spotlessKotlinCheck'.\n"
            "> The following files had format violations:\n      app/src/main/java/A.kt\n\n* Try:\n",
        )

        _, _, summary = self.run_digest("--gradle-log", log)

        self.assertIn("':spotlessKotlinCheck'", summary)
        self.assertIn("app/src/main/java/A.kt", summary)

    def test_missing_log_is_not_an_error(self):
        code, _, summary = self.run_digest("--gradle-log", os.path.join(self.root, "missing.log"))

        self.assertEqual(code, 0)
        self.assertIn("failure happened outside Gradle", summary)


class OutputTest(DigestTestCase):
    def test_digest_is_framed_by_markers(self):
        self.write("r/TEST-1.xml", JUNIT_FAILURE)

        _, out, _ = self.run_digest("--junit", os.path.join(self.root, "r"))

        begin = out.index(digest.DIGEST_BEGIN)
        end = out.index(digest.DIGEST_END)
        self.assertLess(begin, end)
        self.assertIn("Failed tests", out[begin:end])
        # Annotations follow the block so a reader that cuts the block gets clean Markdown.
        self.assertGreater(out.index("::error"), end)

    def test_no_annotations_flag(self):
        self.write("r/TEST-1.xml", JUNIT_FAILURE)

        _, out, _ = self.run_digest("--no-annotations", "--junit", os.path.join(self.root, "r"))

        self.assertNotIn("::error", out)

    def test_annotation_escaping(self):
        line = digest.annotation("error", "a:b,c", "50%\nnext", "dir/a,b.kt", 3)

        self.assertEqual(line, "::error file=dir/a%2Cb.kt,line=3,title=a%3Ab%2Cc::50%25%0Anext")


if __name__ == "__main__":
    unittest.main()
