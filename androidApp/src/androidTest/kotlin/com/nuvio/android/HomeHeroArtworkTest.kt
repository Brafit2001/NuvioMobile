package com.nuvio.android

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.components.HomeHeroSection
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class HomeHeroArtworkTest {
    @get:Rule val compose = createComposeRule()
    private val requests = ConcurrentLinkedQueue<String>()
    private val release = CountDownLatch(1)
    private val server = MockWebServer().apply {
        dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = requireNotNull(request.path)
                requests.add(path)
                if (path == "/broken") return MockResponse().setResponseCode(404)
                if (path.startsWith("/slow")) release.await(10, TimeUnit.SECONDS)
                val png = Buffer()
                Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(if (path == "/poster") Color.GREEN else Color.BLUE)
                    compress(Bitmap.CompressFormat.PNG, 100, png.outputStream())
                }
                return MockResponse().setHeader("Content-Type", "image/png").setBody(png)
            }
        }
        start()
    }

    @After
    fun close() {
        release.countDown()
        server.shutdown()
    }

    private fun item(path: String, logo: String? = null) = MetaPreview(
        id = path, name = path, type = "series",
        banner = server.url(path).toString(),
        logo = logo?.let { server.url(it).toString() },
        poster = server.url("/poster").toString(),
    )

    private fun show(vararg items: MetaPreview) {
        compose.setContent {
            NuvioTheme {
                HomeHeroSection(items.toList(), modifier = Modifier.testTag("hero"))
            }
        }
    }

    private fun backdrop() = compose.onNodeWithTag("hero").captureToImage().toPixelMap()[50, 50]

    private fun posterVisible() = backdrop().let { it.green > 0.8f && it.blue < 0.2f }

    @Test
    fun keepsVisiblePosterWhenDetailsSupplyALateBanner() {
        val details = item("/slow-banner")
        val current = mutableStateOf(details.copy(banner = null))
        compose.setContent {
            NuvioTheme {
                HomeHeroSection(listOf(current.value), modifier = Modifier.testTag("hero"))
            }
        }
        compose.waitUntil(3_000) { posterVisible() }
        compose.runOnIdle { current.value = details }
        compose.waitUntil(3_000) { "/slow-banner" in requests }
        assertTrue(posterVisible())
        release.countDown()
        compose.waitUntil(3_000) { backdrop().let { it.blue > 0.8f && it.green < 0.2f } }
        assertEquals(1, requests.count { it == "/poster" })
    }

    @Test
    fun brokenBannerUsesPoster() {
        show(item("/broken"))
        compose.waitUntil(3_000) { posterVisible() }
    }

    @Test
    fun slowArtworkShowsTitleAndPosterUntilTheOriginalsArrive() {
        show(item("/slow-banner", "/slow-logo"))
        compose.waitUntil(3_000) { "/slow-logo" in requests }
        compose.onNodeWithText("/slow-banner").assertIsDisplayed()
        compose.waitUntil(3_000) { posterVisible() }
        release.countDown()
        compose.waitUntil(3_000) { backdrop().let { it.blue > 0.8f && it.green < 0.2f } }
        compose.waitUntil(3_000) { compose.onAllNodesWithText("/slow-banner").fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun loadsAdjacentImagesBeforeSwiping() {
        show(item("/first"), item("/next", "/next-logo"), item("/other"), item("/last"))
        compose.waitUntil(3_000) { requests.containsAll(listOf("/next", "/next-logo", "/last")) }
        compose.onNodeWithText("/first").assertIsDisplayed()
        assertFalse("/other" in requests)

        compose.onNodeWithTag("hero").performTouchInput { swipeLeft() }
        compose.waitUntil(3_000) { "/other" in requests }
        assertEquals(1, requests.count { it == "/next" })
        assertEquals(1, requests.count { it == "/next-logo" })
    }
}
