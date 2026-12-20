package com.nuvio.app.features.details

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class FilmAffinityHttpTest {
    @Test
    fun onlyDisplayValidScoresForTheRequestedMovie() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("7.9"))
            server.enqueue(MockResponse().setResponseCode(204))
            server.enqueue(MockResponse().setResponseCode(503).setBody("9.0"))
            server.enqueue(MockResponse().setBody("11.1"))
            val base = server.url("/").toString()
            assertEquals("7,9", filmAffinityRating(base, "tt0133093"))
            assertEquals("/movie/tt0133093", server.takeRequest().path)
            assertNull(filmAffinityRating(base, "tt0068646"))
            assertNull(filmAffinityRating(base, "tt15006566"))
            assertNull(filmAffinityRating(base, "tt1375666"))
        }
    }
}
