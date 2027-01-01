package com.nuvio.tv.updater

import com.nuvio.tv.data.remote.dto.GitHubAssetDto
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import okhttp3.ResponseBody.Companion.toResponseBody

class TvUpdateTest {
    @Test fun resumeOnlyUsesTheCorrectRange() {
        val directory = java.nio.file.Files.createTempDirectory("resume").toFile()
        try {
            val digest = "f".repeat(64)
            val dest = File(directory, "tv.apk")
            val partial = File(directory, "tv.apk.$digest.part")
            for (status in listOf(206, 200, 416)) {
                partial.writeText("abc")
                val client = okhttp3.OkHttpClient.Builder().addInterceptor { chain ->
                    assertEquals("bytes=3-", chain.request().header("Range"))
                    okhttp3.Response.Builder().request(chain.request()).protocol(okhttp3.Protocol.HTTP_1_1)
                        .code(status).message("Test").header("Content-Range","bytes 3-5/6")
                        .body((if (status == 200) "abcdef" else "def").toResponseBody()).build()
                }.build()
                val result = kotlinx.coroutines.runBlocking {
                    ApkDownloader(client).download("https://example.org/tv", dest, { _, _ -> }, digest)
                }
                if (status == 416) assertTrue(result.isFailure)
                else assertEquals("abcdef", result.getOrThrow().readText())
                assertFalse(partial.exists())
                dest.delete()
            }
        } finally { directory.deleteRecursively() }
    }

    @Test fun twoPointZeroReceivesPatchUpdates() {
        assertTrue(VersionUtils.isRemoteNewer("v2.0.0", "1.2.0-beta.10"))
        assertEquals(VersionUtils.parse("v2.0.0"), VersionUtils.parse("2.0"))
        assertFalse(VersionUtils.isRemoteNewer("v2.0.0", "2.0"))
        assertTrue(VersionUtils.isRemoteNewer("v2.0.1", "2.0"))
    }

    @Test fun earlyQaBuildReceivesTheSixRevisions() {
        assertFalse(VersionUtils.isRemoteNewer("v2.0.1", "2.0.1"))
        assertTrue(VersionUtils.isRemoteNewer("v2.0.2", "2.0.1"))
        assertFalse(VersionUtils.isRemoteNewer("v2.0.2", "2.0.2"))
    }

    @Test fun keepsEditionAndDevicePreference() {
        val devices = listOf("arm64-v8a", "armeabi-v7a")
        val choices = listOf("armeabi-v7a-small", "arm64-v8a-compact", "arm64-v8a-small")
            .map { GitHubAssetDto("NuvCloudTV-$it.apk", "https://example.org") }
        val beta = GitHubAssetDto("NuvCloudTV-Beta-arm64-v8a-small.apk", "https://example.org")
        assertNull(AbiSelector.choose(listOf(beta), devices, true))
        assertEquals(choices[2], AbiSelector.choose(choices, devices, true))
        assertEquals(choices[1], AbiSelector.choose(choices, devices, false))
        assertNull(AbiSelector.choose(choices, listOf("x86"), true))
        assertNull(AbiSelector.choose(choices.take(1), devices, false))
        assertNull(AbiSelector.choose(choices.takeLast(1), listOf("armeabi-v7a"), true))
    }

    @Test fun universalTvApkUpdatesBothArmEditions() {
        val apk = GitHubAssetDto("NuvCloudTV-universal-compact.apk", "https://example.org")
        for (abi in listOf("arm64-v8a", "armeabi-v7a")) {
            for (small in listOf(true, false)) {
                assertEquals(apk, AbiSelector.choose(listOf(apk), listOf(abi), small))
            }
        }
        assertNull(AbiSelector.choose(listOf(apk), listOf("x86"), true))
    }

    @Test fun corruptedDownloadsAreRejected() {
        val file = File.createTempFile("update", ".apk")
        try {
            val digest = "sha256:e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
            assertTrue(verifyDigest(file, digest))
            file.writeText("changed")
            assertFalse(verifyDigest(file, digest))
        } finally { file.delete() }
    }
}
