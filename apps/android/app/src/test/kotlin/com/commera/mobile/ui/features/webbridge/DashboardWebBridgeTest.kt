package com.commera.mobile.ui.features.webbridge

import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.commera.mobile.core.webbridge.DashboardApiProxyRequest
import com.commera.mobile.core.webbridge.DashboardRequests
import com.commera.mobile.core.webbridge.WebBridgeMessage
import com.commera.mobile.ui.theme.CommeraTheme
import kotlinx.coroutines.MainScope
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class DashboardWebBridgeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun injectHeadScript_insertsIntoHeadAttributesOrPrependsFallback() {
        val plain = "<html><head><title>Flow</title></head><body></body></html>"
        val injectedPlain = DashboardWebScripts.injectHeadScript(plain, "window.x=1;")
        assertTrue(injectedPlain.startsWith("<html><head>\n<script>window.x=1;</script>\n<title>Flow</title>"))

        val withAttrs = "<!doctype html><html><head lang=\"en\"><meta charset=\"utf-8\"></head></html>"
        val injectedAttrs = DashboardWebScripts.injectHeadScript(withAttrs, "window.x=2;")
        assertTrue(injectedAttrs.contains("<head lang=\"en\">\n<script>window.x=2;</script>\n<meta"))

        val noHead = "<div id=\"app\">hi</div>"
        val injectedFallback = DashboardWebScripts.injectHeadScript(noHead, "window.x=3;")
        assertEquals("<script>window.x=3;</script>\n$noHead", injectedFallback)
    }

    @Test
    fun buildPreInjectScript_scopesFlowAndLiveShimsCorrectly() {
        val liveFlow = DashboardWebScripts.buildPreInjectScript(isFlowDestination = true, isLive = true, pageKey = "page-key")
        assertTrue(liveFlow.contains("window.commeraMobile"))
        assertTrue(liveFlow.contains("throwIfAborted"))
        assertTrue(liveFlow.contains("callApi"))
        assertTrue(liveFlow.contains("flowHandshake"))
        assertTrue(liveFlow.contains("get response()"))

        val liveDashboard = DashboardWebScripts.buildPreInjectScript(isFlowDestination = false, isLive = true, pageKey = "page-key")
        assertTrue(liveDashboard.contains("callApi"))
        assertFalse(liveDashboard.contains("flowHandshake"))
        assertTrue(liveDashboard.contains("'can_use_flow', { value: false }"))

        val demoScript = DashboardWebScripts.buildPreInjectScript(isFlowDestination = false, isLive = false, pageKey = "page-key")
        assertTrue(demoScript.contains("window.commeraMobile"))
        assertFalse(demoScript.contains("callApi"))
        assertFalse(demoScript.contains("flowHandshake"))
    }

    @Test
    fun bridgeIgnoresFramesThatWereNotHandedThePageKey() {
        val messages = mutableListOf<WebBridgeMessage>()
        val bridge = AndroidDashboardBridge(
            requests = null,
            apiClient = null,
            webViewProvider = { null },
            fallbackUrlProvider = { null },
            scope = MainScope(),
            onBridgeMessage = messages::add,
            onDashboardReady = {},
        )
        val back = """{"type":"back","payload":{}}"""

        bridge.postMessage("guess", back)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(messages.isEmpty())

        bridge.postMessage(bridge.pageKey, back)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(listOf<WebBridgeMessage>(WebBridgeMessage.NavigateBack), messages)
    }

    @Test
    fun buildProxyOkHttpRequest_supportsBodylessPostJsonPostAndGet() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
        server.start()

        try {
            val client = OkHttpClient.Builder().followRedirects(false).build()
            val url = server.url("/api/method/frappe.flow.api.list_sessions").toString()

            val bodylessPost = AndroidDashboardBridge.buildProxyOkHttpRequest(
                DashboardApiProxyRequest(
                    url = url,
                    method = "POST",
                    bodyBytes = null,
                    acceptHeader = "application/json",
                    contentTypeHeader = null,
                ),
                authorization = "Bearer tok-123",
            )
            client.newCall(bodylessPost).execute().close()
            val recorded1 = server.takeRequest(2, TimeUnit.SECONDS)!!
            assertEquals("POST", recorded1.method)
            assertEquals("0", recorded1.getHeader("Content-Length"))
            assertEquals("Bearer tok-123", recorded1.getHeader("Authorization"))
            assertEquals("application/json", recorded1.getHeader("Accept"))

            val jsonPost = AndroidDashboardBridge.buildProxyOkHttpRequest(
                DashboardApiProxyRequest(
                    url = url,
                    method = "POST",
                    bodyBytes = """{"session":"s1"}""".toByteArray(),
                    acceptHeader = null,
                    contentTypeHeader = "application/json",
                ),
                authorization = "token k:s",
            )
            client.newCall(jsonPost).execute().close()
            val recorded2 = server.takeRequest(2, TimeUnit.SECONDS)!!
            assertEquals("POST", recorded2.method)
            assertEquals("""{"session":"s1"}""", recorded2.body.readUtf8())
            assertEquals("token k:s", recorded2.getHeader("Authorization"))

            val getReq = AndroidDashboardBridge.buildProxyOkHttpRequest(
                DashboardApiProxyRequest(
                    url = server.url("/api/v2/method/test").toString(),
                    method = "GET",
                    bodyBytes = null,
                    acceptHeader = "application/json",
                    contentTypeHeader = null,
                ),
                authorization = "Bearer tok-123",
            )
            client.newCall(getReq).execute().close()
            val recorded3 = server.takeRequest(2, TimeUnit.SECONDS)!!
            assertEquals("GET", recorded3.method)
            assertNull(recorded3.getHeader("Content-Length"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun interceptMainFrameDocument_handlesHtmlRedirectsLoginExpiryAndHttpErrors() {
        val server = MockWebServer()
        server.start()
        try {
            val baseOrigin = server.url("/").toString().trimEnd('/')
            val requests = DashboardRequests(baseOrigin)
            val httpClient = OkHttpClient.Builder()
                .followRedirects(false)
                .followSslRedirects(false)
                .build()

            // 1. Non-dashboard URL returns null without issuing a request
            assertNull(
                AndroidDashboardBridge.interceptMainFrameDocument(
                    url = "$baseOrigin/about",
                    requests = requests,
                    authorization = "token k:s",
                    isFlowDestination = false,
                    pageKey = "page-key",
                    httpClient = httpClient,
                    onFailure = { error("Should not fail on ignored URL") },
                ),
            )
            assertEquals(0, server.requestCount)

            // 2. 200 text/html injects <head> shim and strips Set-Cookie
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setHeader("Content-Type", "text/html; charset=utf-8")
                    .setHeader("Set-Cookie", "sid=secret; HttpOnly")
                    .setBody("<html><head><title>Flow</title></head><body><div id=\"app\"></div></body></html>"),
            )
            var failureMessage: String? = null
            val okResp = AndroidDashboardBridge.interceptMainFrameDocument(
                url = "$baseOrigin/flow",
                requests = requests,
                authorization = "token k:s",
                isFlowDestination = true,
                pageKey = "page-key",
                httpClient = httpClient,
                onFailure = { failureMessage = it },
            )
            assertNotNull(okResp)
            assertNull(failureMessage)
            assertEquals(200, okResp!!.statusCode)
            assertFalse(okResp.responseHeaders.keys.any { it.equals("Set-Cookie", ignoreCase = true) })
            val patchedBody = okResp.data.bufferedReader().readText()
            assertTrue(patchedBody.contains("<script>"))
            assertTrue(patchedBody.contains("flowHandshake"))
            assertEquals("token k:s", server.takeRequest(2, TimeUnit.SECONDS)!!.getHeader("Authorization"))

            // 3. Same-origin 302 /flow -> /flow/ is followed and injected
            server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/flow/"))
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setHeader("Content-Type", "text/html")
                    .setBody("<html><head></head><body></body></html>"),
            )
            val redirectedResp = AndroidDashboardBridge.interceptMainFrameDocument(
                url = "$baseOrigin/flow",
                requests = requests,
                authorization = "token k:s",
                isFlowDestination = true,
                pageKey = "page-key",
                httpClient = httpClient,
                onFailure = { failureMessage = it },
            )
            assertNotNull(redirectedResp)
            assertNull(failureMessage)
            assertEquals(200, redirectedResp!!.statusCode)
            assertTrue(redirectedResp.data.bufferedReader().readText().contains("flowHandshake"))
            server.takeRequest(2, TimeUnit.SECONDS)
            assertEquals("/flow/", server.takeRequest(2, TimeUnit.SECONDS)!!.path)

            // 4. 302 -> /login reports expired session and blocks fallback fetch
            server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/login?redirect-to=%2Fflow"))
            val loginRedirectResp = AndroidDashboardBridge.interceptMainFrameDocument(
                url = "$baseOrigin/flow",
                requests = requests,
                authorization = "token k:s",
                isFlowDestination = true,
                pageKey = "page-key",
                httpClient = httpClient,
                onFailure = { failureMessage = it },
            )
            assertNotNull(loginRedirectResp)
            assertEquals(401, loginRedirectResp!!.statusCode)
            assertTrue(failureMessage?.contains("session has expired") == true)
            server.takeRequest(2, TimeUnit.SECONDS)

            server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/flow"))
            val dashboardToFlowResp = AndroidDashboardBridge.interceptMainFrameDocument(
                url = "$baseOrigin/commera/discounts",
                requests = requests,
                authorization = "token k:s",
                isFlowDestination = false,
                pageKey = "page-key",
                httpClient = httpClient,
                onFailure = { failureMessage = it },
            )
            assertEquals(403, dashboardToFlowResp!!.statusCode)
            server.takeRequest(2, TimeUnit.SECONDS)

            // 5. HTTP 500 triggers failure and avoids WebView double fetch
            failureMessage = null
            server.enqueue(MockResponse().setResponseCode(500).setBody("Server Error"))
            val errorResp = AndroidDashboardBridge.interceptMainFrameDocument(
                url = "$baseOrigin/flow",
                requests = requests,
                authorization = "token k:s",
                isFlowDestination = true,
                pageKey = "page-key",
                httpClient = httpClient,
                onFailure = { failureMessage = it },
            )
            assertNotNull(errorResp)
            assertEquals(500, errorResp!!.statusCode)
            assertEquals("The store returned an error (HTTP 500).", failureMessage)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun dashboardWebErrorState_rendersFailureAndTriggersRetry() {
        var retried = false
        composeRule.setContent {
            CommeraTheme {
                DashboardWebErrorState(
                    title = "Flow",
                    message = "The web view renderer stopped unexpectedly. Tap Try Again.",
                    onRetry = { retried = true },
                )
            }
        }

        composeRule.onNodeWithTag("webErrorTitle").assertIsDisplayed()
        composeRule.onNodeWithText("Couldn't open Flow").assertIsDisplayed()
        composeRule.onNodeWithText("The web view renderer stopped unexpectedly. Tap Try Again.").assertIsDisplayed()
        composeRule.onNodeWithTag("webTryAgainButton").performClick()
        assertTrue(retried)
    }
}
