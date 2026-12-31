package com.droiddeck.launcher.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.ceil
import kotlin.math.sqrt
import kotlinx.coroutines.delay

private const val NOUS = "AZEROTH POCKET "
private const val EUX = "DROIDDECK THANK YOU "
private const val LIGNES = 26

private class Colonne(val mot: String, val teinte: Int, val decale: Int, val longueur: Int, val vitesse: Float, val phase: Float)

/**
 * La pluie de lettres du chargement, en fond des menus : or et bleu, plus lente et plus discrète pour qu'on lise bien.
 * Une image toutes les 80 ms, et plus rien dès que l'appli n'est plus à l'écran (donc jamais pendant le jeu).
 * Elle ne prend pas les touches. Animations coupées dans Android : elle reste immobile.
 */
@Composable
internal fun PluieAzeroth(force: Float) {
    val temps = remember { mutableFloatStateOf(20f) }
    if (Motion.scale != 0f) LaunchedEffect(Unit) {
        while (true) {
            delay(80)
            withFrameNanos { }
            temps.floatValue = (temps.floatValue + 0.08f) % 36_000f
        }
    }
    Spacer(
        Modifier.fillMaxSize().clipToBounds().drawWithCache {
            val pas = size.height / LIGNES
            val lettre = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                textSize = pas * 0.80f
            }
            val hasard = java.util.Random(77)
            val colonnes = List(if (pas < 1f) 0 else ceil(size.width / pas).toInt()) { i ->
                val eux = i % 7 == 3
                Colonne(
                    if (eux) EUX else NOUS,
                    if (eux) 0x96EBFF else if (hasard.nextFloat() < 0.33f) 0x6FAAFF else 0xF6CF72,
                    hasard.nextInt(15), 8 + hasard.nextInt(9), 2.2f + hasard.nextFloat() * 3.2f, hasard.nextFloat() * 60f,
                )
            }
            val un = CharArray(1)
            onDrawBehind {
                val s = temps.floatValue
                drawIntoCanvas { toile ->
                    val c = toile.nativeCanvas
                    colonnes.forEachIndexed { i, col ->
                        val x = (i + 0.5f) * pas
                        val cycle = LIGNES + col.longueur + 8
                        val haut = ((s * col.vitesse + col.phase) % cycle).toInt()
                        for (k in 0 until col.longueur) {
                            val l = haut - k
                            if (l < 0 || l >= LIGNES) continue
                            un[0] = col.mot[(l + col.decale) % col.mot.length]
                            if (un[0] == ' ') continue
                            val reste = 1f - k / col.longueur.toFloat()
                            val a = (if (k == 0) 1.25f else reste * sqrt(reste)) * force
                            lettre.color = (if (k == 0) 0xFFF6D8 else col.teinte) or ((a * 255).toInt().coerceIn(0, 255) shl 24)
                            c.drawText(un, 0, 1, x, (l + 0.78f) * pas, lettre)
                        }
                    }
                }
            }
        },
    )
}
