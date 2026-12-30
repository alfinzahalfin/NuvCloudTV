package com.nuvio.tv.core.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceMemoryProfileTest {

    private val mb = 1024L * 1024L

    @Test
    fun `1 GB TV is classified as ULTRA_LOW with strict caps`() {
        val profile = DeviceMemoryProfile.snapshotFor(
            totalRamBytes = 934L * mb,
            isLowRamDeviceFlag = false
        )
        assertEquals(DeviceMemoryProfile.Tier.ULTRA_LOW, profile.tier)
        assertEquals(3, profile.tier.providerLimit)
        assertEquals(2, profile.tier.extensionDownloadLimit)
        assertTrue(profile.isUltraLowRam)
        assertTrue(profile.isLowRam)
        assertFalse(profile.allowLiveBlur)
        assertFalse(profile.allowArtGlowSampling)
        assertFalse(profile.allowPlaceholderShimmer)
        assertFalse(profile.allowImageCrossfade)
        assertFalse(profile.allowVerticalImagePrefetch)
        assertEquals(28L * mb, profile.imageCacheMaxBytesCap)
        assertEquals(75L * mb, profile.imageDiskCacheBytes)
        assertEquals(1, profile.imageBitmapParallelism)
        assertEquals(20, profile.trailerTargetBufferMb)
        assertEquals(2, profile.eagerHomeCatalogCount)
        assertEquals(0, profile.posterPrefetchDistance)
    }

    @Test
    fun `2 GB TV is classified as LOW with blur and glow disabled`() {
        val profile = DeviceMemoryProfile.snapshotFor(
            totalRamBytes = 1_850L * mb,
            isLowRamDeviceFlag = false
        )
        assertEquals(DeviceMemoryProfile.Tier.LOW, profile.tier)
        assertEquals(5, profile.tier.providerLimit)
        assertEquals(3, profile.tier.extensionDownloadLimit)
        assertFalse(profile.isUltraLowRam)
        assertTrue(profile.isLowRam)
        assertFalse(profile.allowLiveBlur)
        assertFalse(profile.allowArtGlowSampling)
        assertFalse(profile.allowVerticalImagePrefetch)
        assertEquals(48L * mb, profile.imageCacheMaxBytesCap)
        assertEquals(120L * mb, profile.imageDiskCacheBytes)
        assertEquals(2, profile.imageBitmapParallelism)
        assertEquals(28, profile.trailerTargetBufferMb)
        assertEquals(3, profile.eagerHomeCatalogCount)
    }

    @Test
    fun `isLowRamDevice flag forces ULTRA_LOW even when total RAM is unknown`() {
        val profile = DeviceMemoryProfile.snapshotFor(
            totalRamBytes = 0L,
            isLowRamDeviceFlag = true
        )
        assertEquals(DeviceMemoryProfile.Tier.ULTRA_LOW, profile.tier)
        assertEquals(3, profile.tier.providerLimit)
        assertEquals(2, profile.tier.extensionDownloadLimit)
        assertTrue(profile.isLowRam)
        assertFalse(profile.allowLiveBlur)
    }

    @Test
    fun `3 GB TV is classified as MID`() {
        val profile = DeviceMemoryProfile.snapshotFor(
            totalRamBytes = 2_880L * mb,
            isLowRamDeviceFlag = false
        )
        assertEquals(DeviceMemoryProfile.Tier.MID, profile.tier)
        assertEquals(8, profile.tier.providerLimit)
        assertEquals(6, profile.tier.extensionDownloadLimit)
        assertFalse(profile.isLowRam)
        assertTrue(profile.allowLiveBlur)
        assertEquals(64, profile.trailerTargetBufferMb)
    }

    @Test
    fun `4 GB+ and unknown RAM default to STANDARD`() {
        val fourGb = DeviceMemoryProfile.snapshotFor(
            totalRamBytes = 3_900L * mb,
            isLowRamDeviceFlag = false
        )
        val unknown = DeviceMemoryProfile.snapshotFor(
            totalRamBytes = 0L,
            isLowRamDeviceFlag = false
        )
        assertEquals(DeviceMemoryProfile.Tier.STANDARD, fourGb.tier)
        assertEquals(DeviceMemoryProfile.Tier.STANDARD, unknown.tier)
        assertTrue(fourGb.allowLiveBlur)
        assertEquals(100, fourGb.trailerTargetBufferMb)
        assertEquals(4, fourGb.imageBitmapParallelism)
    }
}
