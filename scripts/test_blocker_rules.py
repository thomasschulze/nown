#!/usr/bin/env python3
"""Tests for scripts/check_blocker_rules.py.

    python3 -m unittest discover -s scripts -p 'test_*.py'
"""
import os
import subprocess
import sys
import tempfile
import unittest

SCRIPTS = os.path.dirname(os.path.abspath(__file__))
SCRIPT = os.path.join(SCRIPTS, "check_blocker_rules.py")
sys.path.insert(0, SCRIPTS)

import check_blocker_rules as rules  # noqa: E402 (path set above)

SERVICE = rules.SRC + "blocking/service/NownAccessibilityService.kt"
PROFILE = rules.SRC + "device/DeviceProfile.kt"
FEATURE = rules.SRC + "feature/session/ActiveSessionScreen.kt"
UTIL = rules.SRC + "core/util/Timing.kt"

SERVICE_CODE = """package com.nown.app.blocking.service

class NownAccessibilityService {
    fun kick() {
        handler.postDelayed({ kickMonitor() }, HOME_TRANSITION_GRACE_MS)
    }

    companion object {
        private const val IDLE_MONITOR_MS = 1_000L
        private const val HOME_TRANSITION_GRACE_MS = 650L
    }
}
"""

PROFILE_CODE = """enum class ReliabilityProfile(val usagePollIntervalMs: Long, val accessibilityPollIntervalMs: Long) {
    STANDARD(
        usagePollIntervalMs = 240L,
        accessibilityPollIntervalMs = 180L,
    ),
    HYPER_OS(
        usagePollIntervalMs = 110L,
        accessibilityPollIntervalMs = 100L,
    ),
}
"""

POLICY_TEST_CODE = """import org.junit.Assert.assertEquals

class OverlayPolicyTest {
    @Test
    fun blocks() {
        assertEquals(SignalDecision.Block(blocked), signal(blocked))
        assertEquals(SignalDecision.Ignore, signal(systemUi))
    }
}
"""

CONFIG = """<accessibility-service xmlns:android="http://schemas.android.com/apk/res/android"
    android:accessibilityEventTypes="typeWindowStateChanged|typeWindowsChanged"
    android:notificationTimeout="0" />
"""


def values(*files):
    result = {}
    for path, text in files:
        for key, entry in rules.timing_values(path, text).items():
            result.setdefault(key, []).append(entry)
    return result


def levels(findings):
    return [level for level, _, _ in findings]


class TimingValuesTest(unittest.TestCase):
    def test_reads_constants_and_enum_arguments(self):
        found = {**rules.timing_values(SERVICE, SERVICE_CODE), **rules.timing_values(PROFILE, PROFILE_CODE)}
        self.assertEqual(found["IDLE_MONITOR_MS"], (SERVICE, 1000))
        self.assertEqual(found["HOME_TRANSITION_GRACE_MS"], (SERVICE, 650))
        self.assertEqual(found["HYPER_OS.usagePollIntervalMs"], (PROFILE, 110))
        self.assertEqual(found["STANDARD.accessibilityPollIntervalMs"], (PROFILE, 180))

    def test_ignores_string_constants(self):
        self.assertEqual(rules.timing_values(UTIL, 'const val LOCK_END_MILLIS = "lock_end_millis"'), {})


class CompareTimingTest(unittest.TestCase):
    def test_changed_value_in_rule_1_file(self):
        before = values((SERVICE, SERVICE_CODE))
        after = values((SERVICE, SERVICE_CODE.replace("650L", "400L")))
        findings = rules.compare_timing(before, after)
        self.assertEqual(levels(findings), [rules.RULE_1])
        self.assertIn("650 ms → 400 ms", findings[0][2])

    def test_changed_poll_interval(self):
        before = values((PROFILE, PROFILE_CODE))
        after = values((PROFILE, PROFILE_CODE.replace("110L", "250L")))
        self.assertIn("HYPER_OS.usagePollIntervalMs", rules.compare_timing(before, after)[0][2])

    def test_added_and_removed_values(self):
        before = values((SERVICE, SERVICE_CODE))
        after = values((SERVICE, SERVICE_CODE.replace("IDLE_MONITOR_MS", "IDLE_POLL_MS")))
        messages = [message for _, _, message in rules.compare_timing(before, after)]
        self.assertTrue(any("`IDLE_MONITOR_MS` removed" in m for m in messages))
        self.assertTrue(any("`IDLE_POLL_MS` added" in m for m in messages))

    def test_moved_out_of_rule_1_file_with_same_value(self):
        before = values((SERVICE, SERVICE_CODE))
        moved = SERVICE_CODE.replace("        private const val HOME_TRANSITION_GRACE_MS = 650L\n", "")
        after = values((SERVICE, moved), (UTIL, "const val HOME_TRANSITION_GRACE_MS = 650L"))
        findings = rules.compare_timing(before, after)
        self.assertEqual(levels(findings), [rules.BLOCKER_AREA])
        self.assertIn("moved", findings[0][2])

    def test_moved_out_of_rule_1_file_with_new_value(self):
        before = values((SERVICE, SERVICE_CODE))
        moved = SERVICE_CODE.replace("        private const val HOME_TRANSITION_GRACE_MS = 650L\n", "")
        after = values((SERVICE, moved), (UTIL, "const val HOME_TRANSITION_GRACE_MS = 300L"))
        self.assertEqual(levels(rules.compare_timing(before, after)), [rules.RULE_1])

    def test_ignores_timing_in_feature_code(self):
        before = values((FEATURE, "private const val EMERGENCY_WAIT_MS = 60_000L"))
        after = values((FEATURE, "private const val EMERGENCY_WAIT_MS = 30_000L"))
        self.assertEqual(rules.compare_timing(before, after), [])


class LiteralChangesTest(unittest.TestCase):
    def test_inlined_delay(self):
        diff = "@@ -5 +5 @@\n-        handler.postDelayed(r, GRACE_MS)\n+        handler.postDelayed(r, 300L)\n"
        findings = rules.literal_changes(SERVICE, diff)
        self.assertEqual(levels(findings), [rules.RULE_1])
        self.assertIn("none → 300", findings[0][2])

    def test_ignores_unchanged_literals_and_constant_lines(self):
        diff = (
            "-    if (count > 100) return\n+    if (count > 100) {\n+        return\n+    }\n"
            "-    private const val A_MS = 1L\n+    private const val A_MS = 2L\n"
        )
        self.assertEqual(rules.literal_changes(SERVICE, diff), [])


class AccessibilityConfigTest(unittest.TestCase):
    def test_reports_changed_attributes(self):
        findings = rules.compare_accessibility_config(CONFIG, CONFIG.replace('"0"', '"100"'))
        self.assertEqual(levels(findings), [rules.RULE_1])
        self.assertIn("notificationTimeout", findings[0][2])

    def test_unchanged_config(self):
        self.assertEqual(rules.compare_accessibility_config(CONFIG, CONFIG), [])


class AssertionChangesTest(unittest.TestCase):
    def test_changed_expectation(self):
        after = POLICY_TEST_CODE.replace("SignalDecision.Ignore, signal(systemUi)", "SignalDecision.Block(systemUi), signal(systemUi)")
        self.assertEqual(levels(rules.assertion_changes(POLICY_TEST_CODE, after)), [rules.RULE_2])

    def test_removed_expectation(self):
        after = POLICY_TEST_CODE.replace("        assertEquals(SignalDecision.Ignore, signal(systemUi))\n", "")
        self.assertEqual(levels(rules.assertion_changes(POLICY_TEST_CODE, after)), [rules.RULE_2])

    def test_added_tests_only(self):
        after = POLICY_TEST_CODE.replace("    }\n}", "        assertEquals(SignalDecision.Ignore, signal(own))\n    }\n}")
        self.assertEqual(levels(rules.assertion_changes(POLICY_TEST_CODE, after)), [rules.NOT_AFFECTED])

    def test_rewrapped_assertion_is_unchanged(self):
        after = POLICY_TEST_CODE.replace(
            "assertEquals(SignalDecision.Block(blocked), signal(blocked))",
            "assertEquals(\n            SignalDecision.Block(blocked),\n            signal(blocked),\n        )",
        )
        self.assertEqual(levels(rules.assertion_changes(POLICY_TEST_CODE, after)), [rules.NOT_AFFECTED])


class NormalizedTest(unittest.TestCase):
    def test_formatting_changes_are_equal(self):
        rewrapped = PROFILE_CODE.replace("    STANDARD(\n        usagePollIntervalMs", "    STANDARD(usagePollIntervalMs")
        self.assertEqual(rules.normalized(PROFILE_CODE), rules.normalized(rewrapped + "// comment\n"))

    def test_value_changes_are_not_equal(self):
        self.assertNotEqual(rules.normalized(PROFILE_CODE), rules.normalized(PROFILE_CODE.replace("110L", "111L")))


class VerdictTest(unittest.TestCase):
    def test_strongest_level_wins(self):
        findings = [(rules.BLOCKER_AREA, "a", ""), (rules.RULE_2, "b", ""), (rules.NOT_AFFECTED, "c", "")]
        self.assertEqual(rules.verdict(findings), rules.RULE_2)

    def test_no_findings(self):
        self.assertEqual(rules.verdict([]), rules.NOT_AFFECTED)


class EndToEndTest(unittest.TestCase):
    """Runs the script on a throwaway git repository."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.repo = self.tmp.name
        self.git("init", "-q", "-b", "main")
        self.git("config", "user.email", "test@example.com")
        self.git("config", "user.name", "Test")
        self.write(SERVICE, SERVICE_CODE)
        self.write(FEATURE, "private const val EMERGENCY_WAIT_MS = 60_000L\n")
        self.commit("base")
        self.base = self.git("rev-parse", "HEAD").strip()

    def tearDown(self):
        self.tmp.cleanup()

    def git(self, *args):
        return subprocess.run(["git", *args], cwd=self.repo, check=True, capture_output=True, text=True).stdout

    def write(self, path, text):
        full = os.path.join(self.repo, path)
        os.makedirs(os.path.dirname(full), exist_ok=True)
        with open(full, "w", encoding="utf-8") as handle:
            handle.write(text)

    def commit(self, message):
        self.git("add", "-A")
        self.git("commit", "-q", "-m", message)

    def run_check(self):
        result = subprocess.run(
            [sys.executable, SCRIPT, self.base, "HEAD"],
            cwd=self.repo,
            check=True,
            capture_output=True,
            text=True,
            env={key: value for key, value in os.environ.items() if key != "GITHUB_OUTPUT"},
        )
        return result.stdout

    def test_timing_change_is_rule_1(self):
        self.write(SERVICE, SERVICE_CODE.replace("650L", "400L"))
        self.commit("tweak")
        report = self.run_check()
        self.assertIn("**Blocker rules check: RULE 1**", report)
        self.assertIn("reproducible bug", report)
        self.assertTrue(report.startswith(rules.MARKER))

    def test_feature_change_is_not_affected(self):
        self.write(FEATURE, "private const val EMERGENCY_WAIT_MS = 30_000L\n")
        self.commit("feature")
        self.assertIn("**Blocker rules check: NOT AFFECTED**", self.run_check())

    def test_reformatted_rule_1_file_is_not_affected(self):
        self.write(SERVICE, SERVICE_CODE.replace("{ kickMonitor() }, HOME", "{ kickMonitor() },\n            HOME"))
        self.commit("format")
        report = self.run_check()
        self.assertIn("**Blocker rules check: NOT AFFECTED**", report)
        self.assertIn("formatting only", report)

    def test_other_code_change_in_rule_1_file_is_rule_1_area(self):
        self.write(SERVICE, SERVICE_CODE.replace("kickMonitor()", "kickMonitor(force = true)"))
        self.commit("change")
        self.assertIn("**Blocker rules check: BLOCKER AREA**", self.run_check())

    def test_changed_policy_expectation_is_rule_2(self):
        self.write(rules.POLICY_TEST, POLICY_TEST_CODE)
        self.commit("tests")
        self.base = self.git("rev-parse", "HEAD").strip()
        self.write(rules.POLICY_TEST, POLICY_TEST_CODE.replace("SignalDecision.Ignore, signal(systemUi)", "SignalDecision.Block(systemUi), signal(systemUi)"))
        self.commit("change expectation")
        report = self.run_check()
        self.assertIn("**Blocker rules check: RULE 2**", report)
        self.assertIn("whole `REGRESSION_TESTS.md` checklist", report)

    def test_policy_change_with_unchanged_expectations_is_blocker_area(self):
        self.write(rules.POLICY, "class OverlayPolicy { fun decide() = 1 }\n")
        self.commit("policy")
        self.base = self.git("rev-parse", "HEAD").strip()
        self.write(rules.POLICY, "class OverlayPolicy { fun decide() = 2 }\n")
        self.commit("policy change")
        self.assertIn("**Blocker rules check: BLOCKER AREA**", self.run_check())

    def test_binary_file_outside_the_rule_areas(self):
        with open(os.path.join(self.repo, "gradle-wrapper.jar"), "wb") as handle:
            handle.write(bytes(range(256)))
        self.commit("binary")
        self.assertIn("**Blocker rules check: NOT AFFECTED**", self.run_check())

    def test_writes_verdict_to_github_output(self):
        self.write(SERVICE, SERVICE_CODE.replace("650L", "400L"))
        self.commit("tweak")
        output = os.path.join(self.repo, "github_output")
        subprocess.run(
            [sys.executable, SCRIPT, self.base, "HEAD"],
            cwd=self.repo,
            check=True,
            capture_output=True,
            env={**os.environ, "GITHUB_OUTPUT": output},
        )
        with open(output, encoding="utf-8") as handle:
            self.assertEqual(handle.read(), "verdict=RULE 1\n")


if __name__ == "__main__":
    unittest.main()
