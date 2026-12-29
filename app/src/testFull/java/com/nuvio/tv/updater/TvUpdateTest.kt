package com.nuvio.tv.updater

import com.nuvio.tv.data.remote.dto.GitHubAssetDto
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class TvUpdateTest {
    @Test fun twoPointZeroReceivesPatchUpdates() {
        assertTrue(VersionUtils.isRemoteNewer("v2.0.0", "1.2.0-beta.10"))
        assertEquals(VersionUtils.parse("v2.0.0"), VersionUtils.parse("2.0"))
        assertFalse(VersionUtils.isRemoteNewer("v2.0.0", "2.0"))
        assertTrue(VersionUtils.isRemoteNewer("v2.0.1", "2.0"))
    }

    @Test fun keepsEditionAndDevicePreference() {
        val devices = listOf("arm64-v8a", "armeabi-v7a")
        val choices = listOf("armeabi-v7a-small", "arm64-v8a-compact", "arm64-v8a-small")
            .map { GitHubAssetDto("NuvCloudTV-$it.apk", "https://example.org") }
        assertEquals(choices[2], AbiSelector.choose(choices, devices, true))
        assertEquals(choices[1], AbiSelector.choose(choices, devices, false))
        assertNull(AbiSelector.choose(choices, listOf("x86"), true))
        assertNull(AbiSelector.choose(choices.take(1), devices, false))
        assertNull(AbiSelector.choose(choices.takeLast(1), listOf("armeabi-v7a"), true))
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
