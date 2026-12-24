package com.inglesnatela.app.flutuante

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.inglesnatela.app.R
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.telas.BotaoPequeno
import com.inglesnatela.app.telas.Cores
import kotlin.math.min

/** Até onde o cartão pode crescer, e se ele fica embaixo ou em cima do que foi tocado. */
class LugarDoCartao(val area: Area, val embaixo: Boolean)

/** Colado no que foi [tocado], sem tampar: embaixo, ou em cima quando embaixo não cabe. Nunca passa de metade da tela. */
fun lugarDoCartao(livre: Area, tocado: Area, folga: Int, largura: Int): LugarDoCartao {
    val abaixo = livre.base - tocado.base - folga
    val acima = tocado.topo - livre.topo - folga
    val maximo = livre.altura / 2
    val embaixo = abaixo >= maximo || abaixo >= acima
    // Quando o texto tocado ocupa quase a tela toda, é melhor tampar um pedaço dele do que mostrar um cartão sem altura.
    val altura = (if (embaixo) abaixo else acima).coerceIn(livre.altura / 4, maximo)
    val topo = if (embaixo) min(tocado.base + folga, livre.base - altura) else maxOf(tocado.topo - folga - altura, livre.topo)
    val esquerda = (tocado.meioX - largura / 2).coerceIn(livre.esquerda, livre.direita - largura)
    return LugarDoCartao(Area(esquerda, topo, esquerda + largura, topo + altura), embaixo)
}

/** Acima disto a frase não cabe em uma linha do cartão estreito. */
private const val CABE_NO_ESTREITO = 30

/** A frase ou a palavra tocada, em um cartão pequeno ao lado dela. [livre] já é sem a coluna do botão. */
@Composable
fun CartaoFlutuante(cartao: Cartao, livre: Area, controle: ControleDaTela, aoAbrirNoDicionario: (palavra: String, lingua: Lingua) -> Unit) {
    val estreito = cartao is Cartao.Palavra || (cartao as Cartao.Frase).frase.en.length <= CABE_NO_ESTREITO
    val lugar = with(LocalDensity.current) {
        val beirada = 6.dp.roundToPx()
        val semBeirada = livre.copy(esquerda = livre.esquerda + beirada, direita = livre.direita - beirada)
        lugarDoCartao(semBeirada, cartao.lugar, folga = beirada, largura = min(semBeirada.largura, (if (estreito) 270.dp else 340.dp).roundToPx()))
    }
    Box(Modifier.em(lugar.area), if (lugar.embaixo) Alignment.TopCenter else Alignment.BottomCenter) {
        Surface(Modifier.fillMaxWidth().testTag("cartao"), shape = RoundedCornerShape(16.dp), color = Cores.Superficie, contentColor = Cores.Texto, border = BorderStroke(1.dp, Cores.Linha), shadowElevation = 8.dp) {
            // Cada cartão começa pequeno e do alto, e não de onde o anterior parou.
            key(cartao) {
                var tudo by remember { mutableStateOf(false) }
                val canto: @Composable () -> Unit = {
                    Row {
                        if ((cartao as? Cartao.Palavra)?.volta != null) BotaoPequeno(R.drawable.ic_voltar, "Voltar para a frase", controle::voltar)
                        BotaoPequeno(R.drawable.ic_fechar, "Fechar o cartão", controle::fecharCartao)
                    }
                }
                Box(Modifier.verticalScroll(rememberScrollState()).padding(start = 14.dp, end = 4.dp, top = 3.dp, bottom = 3.dp)) {
                    when (cartao) {
                        is Cartao.Palavra -> PalavraCurta(cartao.toque, tudo, aoAbrirNoDicionario, canto) { BotaoMais(tudo, "mais") { tudo = !tudo } }
                        is Cartao.Frase -> FraseCurta(cartao.frase, tudo, { controle.abrirPalavra(it.texto, it.posicao, it.lingua) }, "toque", canto) { BotaoMais(cartao.frase, tudo) { tudo = !tudo } }
                    }
                }
            }
        }
    }
}
