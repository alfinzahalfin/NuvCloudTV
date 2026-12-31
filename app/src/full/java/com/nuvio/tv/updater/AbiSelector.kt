package com.nuvio.tv.updater

import android.os.Build
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.data.remote.dto.GitHubAssetDto

internal object AbiSelector {
    fun chooseBestApkAsset(assets: List<GitHubAssetDto>): GitHubAssetDto? =
        choose(assets, Build.SUPPORTED_ABIS?.toList().orEmpty(), small = !BuildConfig.SPEECH_SYNC, beta = true)

    internal fun choose(assets: List<GitHubAssetDto>, supported: List<String>, small: Boolean, beta: Boolean = false): GitHubAssetDto? {
        val prefix = if (beta) "NuvCloudTV-Beta" else "NuvCloudTV"
        val variant = if (small) "small" else "compact"
        for (abi in supported + "universal") {
            assets.firstOrNull { it.name.equals("$prefix-$abi-$variant.apk", true) }?.let { return it }
            if (!small && !beta) {
                assets.firstOrNull { it.name.equals("app-full-$abi-release.apk", true) }?.let { return it }
            }
        }
        return null
    }
}
