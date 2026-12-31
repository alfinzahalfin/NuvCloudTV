package com.nuvio.tv.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.SearchResponse
import com.nuvio.tv.R
import com.nuvio.tv.ui.screens.profile.ProfilePinOverlay
import com.nuvio.tv.ui.screens.profile.ProfilePinOverlayState
import com.nuvio.tv.ui.screens.search.CloudBrowserModel
import com.nuvio.tv.ui.screens.search.CloudDetails
import com.nuvio.tv.ui.screens.search.CloudList
import kotlinx.coroutines.launch

/** A supervised, in-app picker. It does not control Android or other apps. */
@Composable
internal fun FamilySession(model: CloudBrowserModel, api: MainAPI, id: Boolean, titles: List<SearchResponse>,
    onPlay: (String) -> Unit, leave: () -> Unit) {
    val profiles by model.profiles.profiles.collectAsState()
    val activeId by model.profiles.activeProfileId.collectAsState()
    val profile = profiles.find { it.id == activeId } ?: return
    val locked = stringResource(R.string.profile_pin_locked)
    val invalid = stringResource(R.string.profile_pin_invalid)
    val networkRequired = stringResource(R.string.error_network_required)
    val scope = rememberCoroutineScope()
    var picked by remember { mutableStateOf<SearchResponse?>(null) }
    var unlock by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val selected = picked
    when {
        unlock -> Dialog(onDismissRequest = { if (!busy) unlock = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color(0xFF0E1826))) {
                ProfilePinOverlay(
                    state = ProfilePinOverlayState.Unlock(profile), isWorking = busy, errorMessage = error,
                    onClearError = { error = null }, onDismiss = { if (!busy) unlock = false },
                    onSubmit = { pin ->
                        if (!busy) {
                            busy = true
                            scope.launch {
                                try {
                                    model.profileSync.verifyProfilePin(activeId, pin).fold(
                                        onSuccess = {
                                            when {
                                                it.unlocked -> leave()
                                                it.retryAfterSeconds > 0 -> error = locked.format(it.retryAfterSeconds)
                                                else -> error = invalid
                                            }
                                        },
                                        onFailure = { error = networkRequired }
                                    )
                                } finally { busy = false }
                            }
                        }
                    }
                )
            }
        }
        selected != null -> CloudDetails(selected, api, model.runner, id, { picked = null }) {
            picked = null
            onPlay(it)
        }
        else -> CloudList(if (id) "Sesi anak" else "Kids session", { unlock = true },
            titles.map { it.name } + if (id) "Keluar dengan PIN" else "Exit with PIN") { i ->
            if (i == titles.size) unlock = true else picked = titles[i]
        }
    }
}
