package com.inglesnatela.app.telas

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inglesnatela.app.R

/** As cores do painel. Azul marca o inglês, verde-água o português e âmbar a pronúncia, em todas as telas. */
object Cores {
    val Fundo = Color(0xFF0B0F17)
    val Superficie = Color(0xFF10161F)
    val Elevada = Color(0xFF182130)
    val Linha = Color(0xFF26313F)
    val Texto = Color(0xFFE8EEF7)
    val Apagado = Color(0xFF93A1B5)
    val Portugues = Color(0xFF1FB6B6)
    val Ingles = Color(0xFF5B9CFA)
    val Som = Color(0xFFF5B342)
    val Certo = Color(0xFF57C785)
    val Erro = Color(0xFFF0785C)
}

@OptIn(ExperimentalTextApi::class)
private fun letra(arquivo: Int, vararg pesos: FontWeight) =
    FontFamily(pesos.map { Font(arquivo, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight))) })

private val Grotesk = letra(R.font.space_grotesk, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)
private val Inter = letra(R.font.inter, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold)

object Letras {
    /** A palavra que está sendo estudada. */
    val Palavra = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.4).sp)
    val Ingles = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.Medium, fontSize = 21.sp, lineHeight = 29.sp)
    /** Texto comprido em inglês. */
    val InglesLongo = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 27.sp)
    val Portugues = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 26.sp)
    val Som = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 22.sp)
    /** Nos cartões por cima dos outros apps, que precisam ser pequenos. */
    val PalavraCurta = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 25.sp)
    val InglesCurto = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.Medium, fontSize = 15.5.sp, lineHeight = 21.sp)
    val SomCurto = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp)
    val SomGrande = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp)
}

private val letrasDoSistema = Typography().run {
    copy(
        headlineMedium = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.3).sp),
        titleLarge = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
        titleMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 23.sp),
        bodyLarge = TextStyle(fontFamily = Inter, fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontFamily = Inter, fontSize = 14.5.sp, lineHeight = 21.sp),
        bodySmall = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 18.sp),
        labelLarge = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, lineHeight = 20.sp),
        labelMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 12.5.sp, lineHeight = 16.sp),
        labelSmall = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 11.5.sp, lineHeight = 15.sp),
    )
}

private val esquema = darkColorScheme(
    primary = Cores.Portugues, onPrimary = Cores.Fundo, primaryContainer = Color(0xFF123B40), onPrimaryContainer = Color(0xFFB9F0F0),
    secondary = Cores.Ingles, onSecondary = Cores.Fundo, secondaryContainer = Color(0xFF1B2F4D), onSecondaryContainer = Color(0xFFD5E5FF),
    tertiary = Cores.Som, onTertiary = Cores.Fundo, tertiaryContainer = Color(0xFF3D2F14), onTertiaryContainer = Color(0xFFFFE2AE),
    background = Cores.Fundo, onBackground = Cores.Texto, surface = Cores.Fundo, onSurface = Cores.Texto,
    surfaceVariant = Cores.Elevada, onSurfaceVariant = Cores.Apagado,
    surfaceContainerLowest = Cores.Fundo, surfaceContainerLow = Cores.Superficie, surfaceContainer = Cores.Superficie, surfaceContainerHigh = Cores.Elevada, surfaceContainerHighest = Color(0xFF1F2A3B),
    outline = Color(0xFF3A475A), outlineVariant = Cores.Linha, error = Cores.Erro, onError = Cores.Fundo, scrim = Color.Black,
)

@Composable
fun Tema(conteudo: @Composable () -> Unit) = MaterialTheme(
    colorScheme = esquema,
    typography = letrasDoSistema,
    shapes = Shapes(small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(18.dp)),
    content = { ComLetraDoApp(conteudo) },
)

/** A letra do celular multiplicada pela escolha feita no app. Só muda o que é medido em `sp`. */
private data class MedidaDoApp(val doCelular: Density, val letra: Float) : Density {
    override val density get() = doCelular.density
    override val fontScale get() = doCelular.fontScale * letra
    override fun TextUnit.toDp(): Dp = with(doCelular) { toDp() } * letra
    override fun Dp.toSp(): TextUnit = with(doCelular) { (this@toSp / letra).toSp() }
}

/** Para um lugar apertado, como o menu: a letra cresce com a do celular só até [maximo] vezes. */
@Composable
fun ComLetraAte(maximo: Float, conteudo: @Composable () -> Unit) {
    val medida = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(medida.density, minOf(medida.fontScale, maximo)), content = conteudo)
}

/**
 * Põe o texto no tamanho escolhido em Ajustes. Menus e folhas abrem em janela própria, e ali o Android
 * volta à letra do celular: o conteúdo deles precisa passar por aqui de novo.
 */
@Composable
fun ComLetraDoApp(conteudo: @Composable () -> Unit) {
    val ajustes by LocalPecas.current.preferencias.ajustes.collectAsStateWithLifecycle()
    val medida = LocalDensity.current
    val doCelular = (medida as? MedidaDoApp)?.doCelular ?: medida
    CompositionLocalProvider(LocalDensity provides if (ajustes.letra == 1f) doCelular else MedidaDoApp(doCelular, ajustes.letra), content = conteudo)
}
