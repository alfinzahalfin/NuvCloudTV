package com.nuvio.tv.ui.screens.home

import android.view.KeyEvent
import com.lagradost.cloudstream3.MovieSearchResponse
import com.lagradost.cloudstream3.TvType
import com.nuvio.tv.ui.screens.search.CloudButton
import com.nuvio.tv.ui.screens.search.CloudCastCard
import com.nuvio.tv.ui.screens.search.CloudDetailPage
import com.nuvio.tv.ui.screens.search.CloudEpisodeCard
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.nuvio.tv.domain.model.ScraperInfo
import org.junit.Rule
import org.junit.Test
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.ResponseBody.Companion.toResponseBody

class ProviderRemoteTest {
    @get:Rule val compose = createComposeRule()
    private val device = InstrumentationRegistry.getInstrumentation()
    private fun press(key: Int) {
        device.sendKeyDownUpSync(key)
        compose.waitForIdle()
    }

    data class ProviderData(val id: String, val season: Int? = null, val episode: Int? = null, val detailPath: String? = null)

    @Suppress("DEPRECATION", "DEPRECATION_ERROR")
    @Test fun movieDetailsWaitForRemotePlayBeforeSelecting() {
        var requests = 0
        compose.setContent {
            com.nuvio.tv.ui.theme.NuvioTheme {
                val hit = MovieSearchResponse(name = "Test", url = "opaque:1",
                    apiName = "Test", type = TvType.Movie, posterUrl = null)
                CloudDetailPage(hit, null, null, emptyList(), null, null, "Test",
                    close = {}, options = emptyList(), start = 0, id = true, progress = null,
                    related = null, showTrailer = false,
                    controls = { play -> CloudButton("Putar", click = play) },
                    select = { requests++ })
            }
        }
        compose.onNodeWithText("Putar").assertIsFocused()
        compose.runOnIdle { org.junit.Assert.assertEquals(0, requests) }
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        compose.runOnIdle { org.junit.Assert.assertEquals(1, requests) }
    }

    @Suppress("DEPRECATION", "DEPRECATION_ERROR")
    @Test fun redesignedSeriesDetailFocusesEpisodeCardAndSelectsWithRemote() {
        var picked = -1
        compose.setContent {
            com.nuvio.tv.ui.theme.NuvioTheme {
                val hit = MovieSearchResponse(name = "Serial Demo", url = "opaque:series",
                    apiName = "Test", type = TvType.TvSeries, posterUrl = null)
                CloudDetailPage(
                    hit = hit,
                    info = null,
                    plot = "Sinopsis demo",
                    cast = emptyList(),
                    poster = null,
                    backdrop = null,
                    caption = "Test",
                    close = {},
                    options = listOf("S1  E1  Pilot", "S1  E2  Next"),
                    start = 0,
                    id = true,
                    progress = 40,
                    related = null,
                    showTrailer = false,
                    controls = { play -> CloudButton("Lanjutkan", active = true, click = play) },
                    select = { picked = it },
                    genres = listOf("Drama", "Mystery"),
                    yearText = "2026",
                    runtimeText = "45m",
                    ratingText = "8.4",
                    providerName = "Test",
                    typeLabel = "TvSeries",
                    episodeCards = listOf(
                        CloudEpisodeCard("S1  E1  Pilot", runtimeText = "45m", progress = 40),
                        CloudEpisodeCard("S1  E2  Next", runtimeText = "42m", watched = true)
                    ),
                    castCards = listOf(CloudCastCard("Aktor Satu"))
                )
            }
        }
        compose.onNodeWithText("S1  E1  Pilot").assertIsDisplayed().assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        compose.onNodeWithText("S1  E2  Next").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        compose.runOnIdle { org.junit.Assert.assertEquals(1, picked) }
    }

    @Test fun providerNextToClockCanReachTabsAndContent() {
        val content = FocusRequester()
        compose.setContent {
            com.nuvio.tv.ui.theme.NuvioTheme {
                androidx.compose.foundation.layout.Column {
                    androidx.compose.foundation.layout.Row {
                        com.nuvio.tv.ClockAndProvider(Modifier, { CloudButton("Provider") {} }, {},
                            { content.requestFocus() })
                        CloudButton("Beranda") {}
                    }
                    CloudButton("Kategori", Modifier.focusRequester(content)) {}
                }
            }
        }
        val provider = compose.onNodeWithText("Provider")
        provider.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        compose.onNodeWithText("Beranda").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        provider.assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        compose.onNodeWithText("Kategori").assertIsFocused()
    }

    @Suppress("DEPRECATION", "DEPRECATION_ERROR")
    @Test fun catalogMovieAndSeriesDetailsOpenAndCloseWithOverflowingActions() {
        val selected = androidx.compose.runtime.mutableStateOf<TvType?>(null)
        compose.setContent {
            com.nuvio.tv.ui.theme.NuvioTheme {
                androidx.compose.foundation.layout.Column {
                    CloudButton("Poster film") { selected.value = TvType.Movie }
                    CloudButton("Poster serial") { selected.value = TvType.TvSeries }
                }
                selected.value?.let { type ->
                    val hit = MovieSearchResponse(name = "Detail $type", url = "opaque:1",
                        apiName = "Test", type = type, posterUrl = null)
                    CloudDetailPage(hit, null, "Plot", emptyList(), null, null, "Test",
                        close = { selected.value = null },
                        options = listOf(if (type == TvType.Movie) "Sumber film" else "Episode 1"),
                        start = 0, id = true, progress = null, related = null, showTrailer = false,
                        controls = { repeat(20) { index -> CloudButton("Pilihan $index") {} } },
                        select = {})
                }
            }
        }
        for ((poster, option) in listOf("Poster film" to "Sumber film", "Poster serial" to "Episode 1")) {
            compose.onNodeWithText(poster).performClick()
            compose.onNodeWithText(option).assertIsDisplayed()
            compose.onNodeWithText("Kembali").performScrollTo().assertIsDisplayed().performClick()
            compose.onNodeWithText(option).assertDoesNotExist()
            compose.onNodeWithText(poster).assertIsDisplayed()
        }
    }

    @Test fun phiseRepoCanReadCloudStreamJson() {
        val method = Class.forName("com.lagradost.cloudstream3.MainAPIKt").getMethod("getJson")
        val json = method.invoke(null) as kotlinx.serialization.json.Json
        org.junit.Assert.assertTrue(json.configuration.ignoreUnknownKeys)
        org.junit.Assert.assertEquals("2", json.parseToJsonElement("2").toString())
    }

    @Test fun cloudXLoadLinksJsonSignatureDecodesProviderData() {
        val utils = com.lagradost.cloudstream3.utils.AppUtils
        val parse = utils.javaClass.getMethod("parseJson", String::class.java, kotlin.reflect.KClass::class.java)
        val movie = parse.invoke(utils, """{"id":"demo","detailPath":"/movie"}""", ProviderData::class)
        org.junit.Assert.assertEquals(ProviderData("demo", detailPath = "/movie"), movie)
        val series = parse.invoke(utils, """{"id":"series","season":1,"episode":2}""", ProviderData::class)
        org.junit.Assert.assertEquals(ProviderData("series", 1, 2), series)
    }

    @Test fun dohHandlesHttpFailureWithoutExternalNetwork() {
        val client = okhttp3.OkHttpClient.Builder().addInterceptor { chain ->
            okhttp3.Response.Builder().request(chain.request()).protocol(okhttp3.Protocol.HTTP_1_1)
                .code(503).message("Unavailable").body("".toResponseBody()).build()
        }.build()
        val resolver = okhttp3.dnsoverhttps.DnsOverHttps.Builder().client(client)
            .url("https://dns.example.org/query".toHttpUrl()).post(true).build()
        try {
            resolver.lookup("example.org")
            org.junit.Assert.fail("HTTP 503 unexpectedly resolved")
        } catch (error: java.net.UnknownHostException) {
            org.junit.Assert.assertTrue(error.cause?.message.orEmpty().contains("503"))
        }
    }

    @Test fun testAndChangeDnsWithoutLosingFocus() {
        val context = device.targetContext
        compose.setContent {
            com.nuvio.tv.ui.theme.NuvioTheme {
                androidx.compose.foundation.layout.Column {
                    com.nuvio.tv.ui.screens.settings.NetworkPanel(context, false)
                }
            }
        }
        val button = compose.onNodeWithText("Network & DNS test")
        button.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        compose.onNode(hasText("Testing…") or hasText("Network & DNS test")).assertIsFocused()
        for (option in listOf("Google", "System")) {
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(option))
            compose.onNodeWithText(option).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
            compose.onNodeWithText(option).assertIsFocused()
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            compose.onNodeWithText("Extension DNS · $option").assertExists()
        }
        org.junit.Assert.assertEquals("System", context.getSharedPreferences("catalog_dns", 0).getString("resolver", null))
    }

    @Test fun moveAcrossRepositoriesAtRowFive() {
        val prefs = device.targetContext.getSharedPreferences("testProviderDrawer", 0)
        prefs.edit().clear().putString("repoFilter", "A").commit()
        val repos = listOf("A","B","C").associateWith { "Repo $it" }
        val items = repos.keys.flatMap { repo -> (1..(if (repo == "C") 2 else 7)).map { i ->
            ScraperInfo("$repo$i", "Provider $repo$i", "", "1", "", emptyList(), true, true, null, emptyList(), repo, null)
        } }
        compose.setContent {
            ProviderDrawer(items, repos, items[4], "Standard", false, { emptyList() }, {}, prefs, {}, {}, { _, _ -> })
        }
        fun expect(name: String) {
            compose.waitUntil(5000) {
                compose.onAllNodes(hasText("Provider $name") and isFocused()).fetchSemanticsNodes().isNotEmpty()
            }
        }
        expect("A5")
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        expect("B5")
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        expect("A5")
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        expect("B5")
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        expect("C2")
    }

    @Test fun featuredWrapsAndOpensTheDisplayedSlide() {
        val requester = FocusRequester()
        var choice = -1
        compose.setContent {
            FeaturedCard(listOf(FeatureSlide("First", null, ""), FeatureSlide("Second", null, "")),
                Modifier.focusRequester(requester)) { choice = it }
        }
        press(KeyEvent.KEYCODE_DPAD_UP)
        compose.runOnIdle { requester.requestFocus() }
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        compose.onNodeWithText("Second").assertIsDisplayed()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        compose.runOnIdle { org.junit.Assert.assertEquals(1, choice) }
    }
}
