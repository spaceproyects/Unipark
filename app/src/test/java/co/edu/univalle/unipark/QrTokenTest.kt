package co.edu.univalle.unipark

import co.edu.univalle.unipark.domain.QrToken
import org.junit.Assert.assertEquals
import org.junit.Test

class QrTokenTest {

    @Test
    fun testQrTokenRemainingMillis() {
        val now = 1000000L
        val expiresAt = 1060000L // 60 seconds later

        // 1. Synchronized clock (offset = 0)
        val tokenSync = QrToken("qr_data", "token_1", expiresAt, 0L)
        assertEquals(60000L, tokenSync.remainingMillis(now))

        // 2. Device clock ahead (offset = -5000ms, server time is 5s behind device)
        val tokenAhead = QrToken("qr_data", "token_1", expiresAt, -5000L)
        // deviceNow + offset = 1000000 - 5000 = 995000. Remaining = 1060000 - 995000 = 65000L
        assertEquals(65000L, tokenAhead.remainingMillis(now))

        // 3. Device clock behind (offset = +5000ms, server time is 5s ahead of device)
        val tokenBehind = QrToken("qr_data", "token_1", expiresAt, 5000L)
        // deviceNow + offset = 1000000 + 5000 = 1005000. Remaining = 1060000 - 1005000 = 55000L
        assertEquals(55000L, tokenBehind.remainingMillis(now))

        // 4. Expired token
        val tokenExpired = QrToken("qr_data", "token_1", 990000L, 0L)
        assertEquals(0L, tokenExpired.remainingMillis(now))
    }
}
