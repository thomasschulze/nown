package com.nown.app.ci

import org.junit.Assert.fail
import org.junit.Test

class CiBridgeFailureProbeTest {
    @Test
    fun intentionalFailureIsReportedToGitHubPullRequest() {
        fail("Intentional failure to verify Gitea CI status and log forwarding")
    }
}
