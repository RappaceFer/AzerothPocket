package com.droiddeck.launcher.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.droiddeck.launcher.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Azeroth Pocket : le thème « Azeroth », or ancien sur nuit étoilée.
 * Tout est dessiné une seule fois (drawWithCache), rien ne bouge : aucun coût pendant l'utilisation ni pendant le jeu.
 */
internal val PaletteAzeroth = Palette(
    Themes.AZEROTH, R.string.theme_azeroth, R.string.theme_azeroth_detail,
    background = Color(0xFF070B18), surface = Color(0xFF0E1529), surfaceVariant = Color(0xFF17213C), line = Color(0xFF3A3426), line2 = Color(0xFF6A5630),
    onBackground = Color(0xFFF8EFDC), onSurfaceVariant = Color(0xFFB3AB98),
    primary = Color(0xFFF6CF72), primary2 = Color(0xFFD1933A), onPrimary = Color(0xFF241503), signal = Color(0xFFF0C05A),
    good = Color(0xFF5FD68A),
)

internal val Palette.azeroth: Boolean get() = id == Themes.AZEROTH

private val OR_HAUT = Color(0xFFFFF0C2)
private val OR = Color(0xFFF0C05A)
private val OR_BAS = Color(0xFFB9772A)

/** Les grands titres : lettres à empattements, dégradé d'or. */
internal val TitreAzeroth = TextStyle(
    brush = Brush.verticalGradient(listOf(OR_HAUT, OR, OR_BAS)), fontFamily = FontFamily.Serif,
)

/** Le trait d'or qui part d'un titre de groupe et s'éteint. */
internal val TraitAzeroth = Brush.horizontalGradient(listOf(OR.copy(alpha = 0.65f), OR.copy(alpha = 0.04f)))

/** Le bord des cartes : or en haut à gauche, presque éteint au milieu, un reflet en bas à droite. */
internal val BordAzeroth = Brush.linearGradient(
    0f to OR.copy(alpha = 0.60f), 0.35f to Color(0xFF3A3426), 0.75f to Color(0xFF2C2F42), 1f to OR.copy(alpha = 0.38f),
)

internal fun losange(cx: Float, cy: Float, r: Float) = Path().apply {
    moveTo(cx, cy - r); lineTo(cx + r, cy); lineTo(cx, cy + r); lineTo(cx - r, cy); close()
}

/** Une ombre douce derrière le titre et les boutons de l'accueil : les actus ne se mélangent plus au texte. */
internal fun Modifier.ombreAccueil(teinte: Color): Modifier = drawWithCache {
    val ombre = Brush.radialGradient(
        0f to teinte.copy(alpha = 0.90f), 0.45f to teinte.copy(alpha = 0.72f), 1f to Color.Transparent,
        center = Offset(size.width * 0.16f, size.height * 0.80f), radius = size.width * 0.44f,
    )
    onDrawBehind { drawRect(ombre) }
}

/** Le filet d'or au bord du menu de gauche. */
internal fun Modifier.filetAzeroth(actif: Boolean): Modifier = if (!actif) this else drawWithCache {
    val l = 1.5.dp.toPx()
    val filet = Brush.verticalGradient(listOf(OR.copy(alpha = 0.05f), OR.copy(alpha = 0.75f), OR.copy(alpha = 0.05f)))
    onDrawWithContent {
        drawContent()
        drawRect(filet, Offset(size.width - l, 0f), Size(l, size.height))
    }
}

/** Un petit hasard à nous, toujours le même : le paysage est identique sur tous les appareils. */
private class Hasard(graine: Int) {
    private var s = graine.toLong()
    fun nextFloat(): Float { s = s * 16807 % 2147483647; return (s / 2147483647.0).toFloat() }
}

/** Une ligne de crêtes naturelle : on coupe chaque segment en deux en le décalant au hasard, de moins en moins. */
private fun crete(largeur: Float, haut: Float, amplitude: Float, rudesse: Float, graine: Int): List<Offset> {
    val hasard = Hasard(graine * 7919).also { it.nextFloat() }
    var y = List(5) { haut - amplitude * hasard.nextFloat() }
    var ecart = amplitude * 0.55f
    repeat(6) {
        val suite = ArrayList<Float>(y.size * 2)
        for (i in 0 until y.size - 1) {
            suite.add(y[i])
            suite.add((y[i] + y[i + 1]) / 2 - ecart * (hasard.nextFloat() - 0.42f))
        }
        suite.add(y.last())
        y = suite
        ecart *= rudesse
    }
    return y.mapIndexed { i, v -> Offset(largeur * i / (y.size - 1), v) }
}

private fun ligne(points: List<Offset>, bas: Float? = null) = Path().apply {
    points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
    if (bas != null) { lineTo(points.last().x, bas); lineTo(points.first().x, bas); close() }
}

/** Le fond des pages : ciel de nuit, lueur arcanique, montagnes et sceau d'or très discret. */
@Composable
internal fun FondAzeroth() {
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val w = size.width
            val h = size.height
            val ciel = Brush.verticalGradient(0f to Color(0xFF101C42), 0.45f to Color(0xFF0A1127), 1f to Color(0xFF070A16))
            val arcane = Brush.radialGradient(listOf(Color(0xFF4A7DFF).copy(alpha = 0.26f), Color.Transparent), Offset(w * 0.80f, 0f), w * 0.60f)
            val violet = Brush.radialGradient(listOf(Color(0xFF8A4DFF).copy(alpha = 0.13f), Color.Transparent), Offset(w * 0.15f, h * 0.10f), w * 0.45f)
            val aube = Brush.radialGradient(listOf(Color(0xFFFFC765).copy(alpha = 0.42f), Color.Transparent), Offset(w * 0.52f, h * 0.90f), w * 0.46f)
            val hasard = Hasard(1994)
            val etoiles = List(110) {
                val force = hasard.nextFloat() * 0.45f + 0.10f
                Triple(Offset(hasard.nextFloat() * w, hasard.nextFloat() * h * 0.72f), (hasard.nextFloat() + 0.4f).dp.toPx(), force)
            }
            val fond = crete(w, h * 0.86f, h * 0.20f, 0.52f, 11)
            val milieu = crete(w, h * 0.93f, h * 0.17f, 0.50f, 29)
            val devant = crete(w, h * 0.99f, h * 0.12f, 0.46f, 47)
            val monts = listOf(
                Triple(ligne(fond, h), Brush.verticalGradient(listOf(Color(0xFF223364), Color(0xFF131C3C)), h * 0.62f, h), ligne(fond)),
                Triple(ligne(milieu, h), Brush.verticalGradient(listOf(Color(0xFF14204A), Color(0xFF0B1229)), h * 0.72f, h), ligne(milieu)),
                Triple(ligne(devant, h), Brush.verticalGradient(listOf(Color(0xFF0B1228), Color(0xFF060914)), h * 0.84f, h), ligne(devant)),
            )

            val c = Offset(w * 0.84f, h * 0.56f)
            val r = min(w, h) * 0.40f
            val fin = Stroke(1.dp.toPx())
            val epais = Stroke(2.dp.toPx())
            val sceau = Path()
            for (i in 0 until 48) {
                val a = i * 2 * PI / 48
                val long = if (i % 4 == 0) 0.915f else 0.945f
                sceau.moveTo(c.x + (r * long * cos(a)).toFloat(), c.y + (r * long * sin(a)).toFloat())
                sceau.lineTo(c.x + (r * 0.97f * cos(a)).toFloat(), c.y + (r * 0.97f * sin(a)).toFloat())
            }
            // une étoile à huit branches au centre
            val etoile = Path()
            for (i in 0 until 16) {
                val a = i * 2 * PI / 16 - PI / 2
                val d = r * if (i % 4 == 0) 0.66f else if (i % 2 == 0) 0.44f else 0.20f
                val x = c.x + (d * cos(a)).toFloat()
                val y = c.y + (d * sin(a)).toFloat()
                if (i == 0) etoile.moveTo(x, y) else etoile.lineTo(x, y)
            }
            etoile.close()
            val pierres = List(8) { i ->
                val a = i * 2 * PI / 8
                losange(c.x + (r * 0.80f * cos(a)).toFloat(), c.y + (r * 0.80f * sin(a)).toFloat(), r * 0.035f)
            }
            onDrawBehind {
                drawRect(ciel); drawRect(violet); drawRect(arcane)
                for ((ou, rayon, force) in etoiles) drawCircle(Color(0xFFFFF4DC), rayon, ou, alpha = force)
                drawCircle(OR, r, c, alpha = 0.16f, style = epais)
                drawCircle(OR, r * 0.90f, c, alpha = 0.10f, style = fin)
                drawCircle(OR, r * 0.70f, c, alpha = 0.12f, style = fin)
                drawPath(sceau, OR, alpha = 0.16f, style = fin)
                drawPath(etoile, OR, alpha = 0.035f)
                drawPath(etoile, OR, alpha = 0.14f, style = fin)
                for (p in pierres) drawPath(p, OR, alpha = 0.20f)
                drawRect(aube)
                monts.forEachIndexed { i, (corps, teinte, arete) ->
                    drawPath(corps, teinte)
                    drawPath(arete, OR, alpha = 0.38f - i * 0.12f, style = fin)
                }
            }
        },
    )
}
