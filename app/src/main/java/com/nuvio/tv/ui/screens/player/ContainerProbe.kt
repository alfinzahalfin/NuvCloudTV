package com.nuvio.tv.ui.screens.player

/** Only used after playback has failed. Do not trust a .mp4 path over response bytes. */
internal fun detectContainer(bytes: ByteArray): String? {
    val start = String(bytes, Charsets.ISO_8859_1)
    val text = start.removePrefix("ï»¿").trimStart()
    return when {
        text.startsWith("<!doctype html", true) || text.startsWith("<html", true) -> "text/html"
        start.startsWith("ftyp", 4) -> "video/mp4"
        start.startsWith("\u001aE\u00df\u00a3") -> if (start.contains("webm")) "video/webm" else "video/x-matroska"
        bytes.size > 376 && bytes[0] == 0x47.toByte() && bytes[188] == bytes[0] && bytes[376] == bytes[0] -> "video/mp2t"
        else -> null
    }
}
