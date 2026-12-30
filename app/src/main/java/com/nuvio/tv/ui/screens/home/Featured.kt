package com.nuvio.tv.ui.screens.home

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.core.runtime.TvPerformance
import com.nuvio.tv.domain.model.MetaPreview
import kotlinx.coroutines.delay

@Composable
internal fun featuredEnabled() = LocalContext.current.getSharedPreferences("tv_options", 0).getBoolean("featured", false)

internal data class FeatureSlide(val title: String, val art: String?, val meta: String, val description: String = "")

internal fun MetaPreview.featureSlide() = FeatureSlide(name, background ?: landscapePoster ?: poster,
    listOfNotNull(genres.take(2).joinToString(" / ").ifBlank { null }, releaseInfo, runtime).joinToString("  ·  "),
    description.orEmpty())

@Composable
internal fun FeaturedCard(slides: List<FeatureSlide>, modifier: Modifier, initial: Int = 0,
    changed: (Int, Boolean) -> Unit = { _, _ -> }, open: (Int) -> Unit) {
    if (slides.isEmpty()) return
    val prefs = LocalContext.current.getSharedPreferences("tv_options", 0)
    val saver = prefs.getBoolean("saver", false)
    val autoRotate = !saver && TvPerformance.current(LocalContext.current).autoRotate
    var index by remember(slides.first().title) { mutableIntStateOf(initial) }
    val pos = index.coerceIn(slides.indices)
    var focused by remember { mutableStateOf(false) }
    val latestChanged by rememberUpdatedState(changed)
    LaunchedEffect(pos, slides, focused, autoRotate) {
        latestChanged(pos, focused)
        if (!focused && autoRotate && slides.size > 1) {
            delay(prefs.getInt("interval", 9).coerceIn(6,30) * 1000L)
            index = (pos + 1) % slides.size
        }
    }
    val slide = slides[pos]
    val shape = RoundedCornerShape(20.dp)
    val white = Color(0xFFF7F5FC)
    val id = LocalContext.current.resources.configuration.locales[0].language in listOf("in","id")
    Box(modifier.fillMaxWidth().clip(shape).background(Color(0xFF191722))
        .border(if (focused) 3.dp else 1.dp, white.copy(alpha = if (focused) .88f else .18f), shape)
        .onFocusChanged { focused = it.isFocused }
        .onPreviewKeyEvent {
            val delta = when(it.key) { Key.DirectionLeft -> -1; Key.DirectionRight -> 1; else -> 0 }
            if (delta == 0) false else {
                if (it.type == KeyEventType.KeyDown && it.nativeKeyEvent.repeatCount == 0)
                    index = (pos + delta + slides.size) % slides.size
                true
            }
        }.clickable { open(pos) }) {
        if (!saver && slide.art != null) AsyncImage(slide.art, null, Modifier.align(Alignment.CenterEnd)
            .fillMaxWidth(.74f).fillMaxHeight(), contentScale = ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to Color(0xFF191722),
            .30f to Color(0xFF191722), .65f to Color(0x77191722), 1f to Color.Transparent))
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xA5000000)))))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth(.63f).padding(horizontal = 24.dp, vertical = 16.dp)) {
            if (slide.meta.isNotBlank()) Text(slide.meta, color = white.copy(.75f), fontSize = 12.sp, maxLines = 1)
            Text(slide.title, color = white, fontWeight = FontWeight.SemiBold, fontSize = 23.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (slide.description.isNotBlank()) Text(slide.description, color = white.copy(.84f), fontSize = 13.sp,
                lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(10.dp))
            Text(if (id) "▷   Lihat detail" else "▷   View details", color = Color(0xFF17151D), fontSize = 12.sp,
                modifier = Modifier.background(white, RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 8.dp))
        }
        Row(Modifier.align(Alignment.BottomEnd).padding(19.dp).background(Color(0x66000000), RoundedCornerShape(50))
            .padding(7.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            slides.indices.forEach { i -> Box(Modifier.size(6.dp).background(white.copy(if (i == pos) 1f else .32f), RoundedCornerShape(50))) }
        }
    }
}
