package com.droiddeck.launcher.ui

import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.droiddeck.launcher.frontend.SteamFeatured

/**
 * Azeroth Pocket : le fond de l'accueil. Les actus WoW (Wowhead et Icy Veins) en cartes paysage, sur un mur incliné
 * qui défile lentement (colonnes en sens alternés). Toucher une carte ouvre l'article.
 */
@Composable
internal fun MurActus(actus: List<SteamFeatured.Actu>, periodeMs: Int = 170_000) {
    if (actus.isEmpty()) return
    val still = Motion.scale == 0f
    val drift = remember { mutableFloatStateOf(0f) }
    if (!still) LaunchedEffect(Unit) {
        var vu = 0L
        while (true) withFrameNanos { now ->
            if (vu == 0L) vu = now
            else if (IdleFrames.due(now)) {
                drift.floatValue = ((drift.floatValue + (now - vu) / (periodeMs * 1_000_000.0 * Motion.scale)) % 1.0).toFloat()
                vu = now
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val capW: Dp = 300.dp
        val capH: Dp = 169.dp
        val gap: Dp = 16.dp
        val tilt = Math.toRadians(13.0)
        val cos = kotlin.math.cos(tilt).toFloat()
        val sin = kotlin.math.sin(tilt).toFloat()
        val wallW = (maxWidth * cos + maxHeight * sin) * 1.1f
        val wallH = maxOf(maxHeight * 2.0f, (maxWidth * sin + maxHeight * cos) * 1.1f)
        val columns = ((wallW + gap) / (capW + gap)).toInt() + 1
        val perRun = ((wallH + gap) / (capH + gap)).toInt() + 1
        val run = (capH + gap) * perRun
        val n = actus.size
        Row(
            horizontalArrangement = Arrangement.spacedBy(gap),
            modifier = Modifier
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .offset(x = -(wallW - maxWidth) / 2, y = -(wallH - maxHeight) / 2)
                .requiredSize(wallW, wallH)
                .graphicsLayer { rotationZ = -13f },
        ) {
            repeat(columns) { c ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(gap),
                    modifier = Modifier.width(capW).wrapContentHeight(Alignment.Top, unbounded = true).height(run * 2 - gap)
                        .graphicsLayer {
                            val shift = if (still) 0f else run.toPx() * drift.floatValue
                            translationY = if (c % 2 == 0) -shift else shift - run.toPx()
                        },
                ) {
                    for (i in 0 until perRun * 2) CarteActu(actus[(c * 3 + (i % perRun) * 2) % n], capW, capH)
                }
            }
        }
    }
}

@Composable
private fun CarteActu(x: SteamFeatured.Actu, w: Dp, h: Dp) {
    val ctx = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val forme = RoundedCornerShape(12.dp)
    Box(
        Modifier.size(w, h).clip(forme).background(Color(0xFF1B1E26)).clickable {
            if (x.lien.isNotEmpty()) runCatching {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(x.lien)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        },
    ) {
        if (x.image.isNotEmpty()) Image(
            painter = rememberAsyncImagePainter(remember(x.image) { ImageRequest.Builder(ctx).data(x.image).size(600, 338).build() }),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))))
                .padding(start = 10.dp, end = 10.dp, top = 22.dp, bottom = 8.dp),
        ) {
            val quand = if (x.quand > 0) " · " + DateUtils.getRelativeTimeSpanString(x.quand, System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS) else ""
            Text(x.source.uppercase() + quand, fontSize = 10.sp, color = colors.primary, fontWeight = FontWeight.SemiBold)
            Text(x.titre, fontSize = 13.sp, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp)
        }
    }
}
