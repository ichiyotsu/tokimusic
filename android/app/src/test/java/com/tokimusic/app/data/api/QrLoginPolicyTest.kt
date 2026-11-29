package com.tokimusic.app.data.api

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** 本轮（0132）第 2 条：二维码轮询容错策略。 */
class QrLoginPolicyTest {

    @Test
    fun continuesBelowFailureLimitAndStopsAtIt() {
        assertTrue(QrLoginPolicy.shouldContinuePolling(0))
        assertTrue(QrLoginPolicy.shouldContinuePolling(QrLoginPolicy.MAX_CONSECUTIVE_POLL_FAILURES - 1))
        assertFalse(QrLoginPolicy.shouldContinuePolling(QrLoginPolicy.MAX_CONSECUTIVE_POLL_FAILURES))
        assertFalse(QrLoginPolicy.shouldContinuePolling(QrLoginPolicy.MAX_CONSECUTIVE_POLL_FAILURES + 3))
    }

    @Test
    fun networkAndServerGlitchesAreTransient() {
        assertTrue(QrLoginPolicy.isTransientPollFailure(ApiException(ApiErrorKind.Unreachable)))
        assertTrue(QrLoginPolicy.isTransientPollFailure(ApiException(ApiErrorKind.RateLimited)))
        assertTrue(QrLoginPolicy.isTransientPollFailure(ApiException(ApiErrorKind.HttpStatus, httpCode = 502)))
        assertTrue(QrLoginPolicy.isTransientPollFailure(ApiException(ApiErrorKind.Unknown)))
        assertTrue(QrLoginPolicy.isTransientPollFailure(IOException("socket closed")))
    }

    @Test
    fun loginStateAndProgrammingErrorsAreNotTransient() {
        assertFalse(QrLoginPolicy.isTransientPollFailure(ApiException(ApiErrorKind.NotLoggedIn)))
        assertFalse(QrLoginPolicy.isTransientPollFailure(IllegalStateException("bug")))
        assertFalse(QrLoginPolicy.isTransientPollFailure(NullPointerException()))
    }
}
