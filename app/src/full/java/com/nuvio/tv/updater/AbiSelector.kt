package com.nuvio.tv.updater

import android.os.Build
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.data.remote.dto.GitHubAssetDto

internal object AbiSelector {
    fun chooseBestApkAsset(assets: List<GitHubAssetDto>): GitHubAssetDto? =
        choose(assets, Build.SUPPORTED_ABIS?.toList().orEmpty(), small = !BuildConfig.SPEECH_SYNC)

    internal fun choose(assets: List<GitHubAssetDto>, supported: List<String>, small: Boolean): GitHubAssetDto? {
        val variant = if (small) "small" else "compact"
        for (abi in supported + "universal") {
            assets.firstOrNull { it.name.equals("NuvCloudTV-$abi-$variant.apk", true) }?.let { return it }
            if (!small) {
                assets.firstOrNull { it.name.equals("app-full-$abi-release.apk", true) }?.let { return it }
            }
        }
        if (small && supported.any { it == "arm64-v8a" || it == "armeabi-v7a" }) {
            return assets.firstOrNull { it.name.equals("NuvCloudTV-universal-compact.apk", true) }
        }
        return null
    }
}
