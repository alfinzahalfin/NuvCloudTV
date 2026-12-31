package com.lagradost.cloudstream3

import kotlinx.serialization.json.Json

// Separate from the app's addon and profile serializers.
internal val extensionJson = Json {
    encodeDefaults = true
    explicitNulls = false
    ignoreUnknownKeys = true
}
