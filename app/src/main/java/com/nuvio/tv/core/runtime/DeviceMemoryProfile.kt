package com.nuvio.tv.core.runtime

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.util.Log
import com.nuvio.tv.ui.screens.player.NuvioExoPlayerPerformanceHelper

/**
 * Centralized hardware memory tier profile used to keep 1 GB and 2 GB Android TV
 * devices smooth and free of OOM kills without penalizing higher-RAM hardware.
 */
object DeviceMemoryProfile {
    private const val TAG = "DeviceMemoryProfile"

    // Aligned with NuvioExoPlayerPerformanceHelper.getFriendlyRamLabel and TrailerVideoPolicy:
    // marketed 1 GB devices report ~0.85–1.05 GiB; 2 GB devices report ~1.7–2.1 GiB.
    internal const val ONE_GB_THRESHOLD_BYTES = 1_235L * 1024L * 1024L   // ~1.15 GiB + margin
    internal const val TWO_GB_THRESHOLD_BYTES = 2_355L * 1024L * 1024L   // ~2.3 GiB
    internal const val THREE_GB_THRESHOLD_BYTES = 3_277L * 1024L * 1024L // ~3.2 GiB

    private const val MB = 1024L * 1024L

    enum class Tier(val providerLimit: Int, val extensionDownloadLimit: Int) {
        /** 1 GB RAM class TV sticks / boxes (or low-RAM flagged devices ≤ 1.45 GiB). */
        ULTRA_LOW(3, 2),
        /** 1.5–2 GB RAM class TVs and budget streaming sticks. */
        LOW(5, 3),
        /** 3 GB RAM class devices (e.g., Shield Tube). */
        MID(8, 6),
        /** 4 GB+ RAM devices or unknown RAM fallback. */
        STANDARD(10, 10)
    }

    data class Snapshot(
        val tier: Tier,
        val totalRamBytes: Long,
        val isLowRamDeviceFlag: Boolean,
        val isUltraLowRam: Boolean,
        val isLowRam: Boolean,
        val allowLiveBlur: Boolean,
        val allowArtGlowSampling: Boolean,
        val allowPlaceholderShimmer: Boolean,
        val allowImageCrossfade: Boolean,
        val allowVerticalImagePrefetch: Boolean,
        val imageCachePercent: Double,
        val imageCacheMaxBytesCap: Long,
        val imageDiskCacheBytes: Long,
        val imageBitmapParallelism: Int,
        val imageMaxRequests: Int,
        val imageMaxRequestsPerHost: Int,
        val heroBackdropScaleFactor: Float,
        val posterPrefetchDistance: Int,
        val nestedPrefetchItemCount: Int,
        val trailerTargetBufferMb: Int,
        val trailerMinBufferMs: Int,
        val trailerMaxBufferMs: Int,
        val trailerPlaybackBufferMs: Int,
        val trailerRebufferMs: Int,
        val trailerInitialBitrateEstimate: Long,
        val eagerHomeCatalogCount: Int
    )

    private val defaultSnapshot = snapshotFor(
        totalRamBytes = 0L,
        isLowRamDeviceFlag = false
    )

    @Volatile
    private var snapshot: Snapshot? = null

    fun init(context: Context) {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isLowRamFlag = activityManager?.isLowRamDevice ?: false
        val totalRamBytes = NuvioExoPlayerPerformanceHelper.getDevicePhysicalRamBytes(context)
        snapshot = snapshotFor(totalRamBytes = totalRamBytes, isLowRamDeviceFlag = isLowRamFlag)
        Log.i(TAG, "Device memory profile: $snapshot")
    }

    internal fun snapshotFor(
        totalRamBytes: Long,
        isLowRamDeviceFlag: Boolean
    ): Snapshot {
        val tier = when {
            totalRamBytes in 1 until ONE_GB_THRESHOLD_BYTES -> Tier.ULTRA_LOW
            totalRamBytes in 1 until TWO_GB_THRESHOLD_BYTES -> Tier.LOW
            isLowRamDeviceFlag -> Tier.ULTRA_LOW
            totalRamBytes in 1 until THREE_GB_THRESHOLD_BYTES -> Tier.MID
            else -> Tier.STANDARD
        }
        return when (tier) {
            Tier.ULTRA_LOW -> Snapshot(
                tier = tier,
                totalRamBytes = totalRamBytes,
                isLowRamDeviceFlag = isLowRamDeviceFlag,
                isUltraLowRam = true,
                isLowRam = true,
                allowLiveBlur = false,
                allowArtGlowSampling = false,
                allowPlaceholderShimmer = false,
                allowImageCrossfade = false,
                allowVerticalImagePrefetch = false,
                imageCachePercent = 0.10,
                imageCacheMaxBytesCap = 28L * MB,
                imageDiskCacheBytes = 75L * MB,
                imageBitmapParallelism = 1,
                imageMaxRequests = 10,
                imageMaxRequestsPerHost = 4,
                heroBackdropScaleFactor = 0.72f,
                posterPrefetchDistance = 0,
                nestedPrefetchItemCount = 1,
                trailerTargetBufferMb = 20,
                trailerMinBufferMs = 10_000,
                trailerMaxBufferMs = 30_000,
                trailerPlaybackBufferMs = 2_500,
                trailerRebufferMs = 5_000,
                trailerInitialBitrateEstimate = 8_000_000L,
                eagerHomeCatalogCount = 2
            )
            Tier.LOW -> Snapshot(
                tier = tier,
                totalRamBytes = totalRamBytes,
                isLowRamDeviceFlag = isLowRamDeviceFlag,
                isUltraLowRam = false,
                isLowRam = true,
                allowLiveBlur = false,
                allowArtGlowSampling = false,
                allowPlaceholderShimmer = true,
                allowImageCrossfade = false,
                allowVerticalImagePrefetch = false,
                imageCachePercent = 0.13,
                imageCacheMaxBytesCap = 48L * MB,
                imageDiskCacheBytes = 120L * MB,
                imageBitmapParallelism = 2,
                imageMaxRequests = 16,
                imageMaxRequestsPerHost = 6,
                heroBackdropScaleFactor = 0.85f,
                posterPrefetchDistance = 1,
                nestedPrefetchItemCount = 1,
                trailerTargetBufferMb = 28,
                trailerMinBufferMs = 15_000,
                trailerMaxBufferMs = 45_000,
                trailerPlaybackBufferMs = 3_000,
                trailerRebufferMs = 6_000,
                trailerInitialBitrateEstimate = 15_000_000L,
                eagerHomeCatalogCount = 3
            )
            Tier.MID -> Snapshot(
                tier = tier,
                totalRamBytes = totalRamBytes,
                isLowRamDeviceFlag = isLowRamDeviceFlag,
                isUltraLowRam = false,
                isLowRam = false,
                allowLiveBlur = true,
                allowArtGlowSampling = true,
                allowPlaceholderShimmer = true,
                allowImageCrossfade = true,
                allowVerticalImagePrefetch = true,
                imageCachePercent = 0.20,
                imageCacheMaxBytesCap = Long.MAX_VALUE,
                imageDiskCacheBytes = 200L * MB,
                imageBitmapParallelism = 3,
                imageMaxRequests = 24,
                imageMaxRequestsPerHost = 12,
                heroBackdropScaleFactor = 1f,
                posterPrefetchDistance = 1,
                nestedPrefetchItemCount = 2,
                trailerTargetBufferMb = 64,
                trailerMinBufferMs = 20_000,
                trailerMaxBufferMs = 75_000,
                trailerPlaybackBufferMs = 4_000,
                trailerRebufferMs = 8_000,
                trailerInitialBitrateEstimate = 35_000_000L,
                eagerHomeCatalogCount = 4
            )
            Tier.STANDARD -> Snapshot(
                tier = tier,
                totalRamBytes = totalRamBytes,
                isLowRamDeviceFlag = isLowRamDeviceFlag,
                isUltraLowRam = false,
                isLowRam = false,
                allowLiveBlur = true,
                allowArtGlowSampling = true,
                allowPlaceholderShimmer = true,
                allowImageCrossfade = true,
                allowVerticalImagePrefetch = true,
                imageCachePercent = 0.25,
                imageCacheMaxBytesCap = Long.MAX_VALUE,
                imageDiskCacheBytes = 200L * MB,
                imageBitmapParallelism = 4,
                imageMaxRequests = 32,
                imageMaxRequestsPerHost = 16,
                heroBackdropScaleFactor = 1f,
                posterPrefetchDistance = 1,
                nestedPrefetchItemCount = 2,
                trailerTargetBufferMb = 100,
                trailerMinBufferMs = 30_000,
                trailerMaxBufferMs = 120_000,
                trailerPlaybackBufferMs = 5_000,
                trailerRebufferMs = 10_000,
                trailerInitialBitrateEstimate = 50_000_000L,
                eagerHomeCatalogCount = 4
            )
        }
    }

    internal fun overrideForTesting(value: Snapshot?) {
        snapshot = value
    }

    val current: Snapshot
        get() = snapshot ?: defaultSnapshot

    val isUltraLowRam: Boolean get() = current.isUltraLowRam
    val isLowRam: Boolean get() = current.isLowRam
    val allowLiveBlur: Boolean get() = current.allowLiveBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val allowArtGlowSampling: Boolean get() = current.allowArtGlowSampling
    val allowPlaceholderShimmer: Boolean get() = current.allowPlaceholderShimmer
    val allowImageCrossfade: Boolean get() = current.allowImageCrossfade
    val allowVerticalImagePrefetch: Boolean get() = current.allowVerticalImagePrefetch
    val heroBackdropScaleFactor: Float get() = current.heroBackdropScaleFactor
    val posterPrefetchDistance: Int get() = current.posterPrefetchDistance
    val nestedPrefetchItemCount: Int get() = current.nestedPrefetchItemCount
    val eagerHomeCatalogCount: Int get() = current.eagerHomeCatalogCount
}
