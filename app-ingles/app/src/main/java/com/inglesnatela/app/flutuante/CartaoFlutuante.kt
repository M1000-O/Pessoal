package com.inglesnatela.app.flutuante

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.inglesnatela.app.R
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.telas.BotaoDesenho
import com.inglesnatela.app.telas.CartaoDeFrase
import com.inglesnatela.app.telas.CartaoDePalavra
import com.inglesnatela.app.telas.Cores

/** Até onde o cartão pode crescer, e se ele fica encostado embaixo ou em cima. */
class LugarDoCartao(val area: Area, val embaixo: Boolean)

/** Embaixo, perto do dedo, a não ser que ali ele tampasse o que foi [tocado]. Com a tela deitada, do outro lado. */
fun lugarDoCartao(livre: Area, tocado: Area, folga: Int): LugarDoCartao {
    if (livre.largura > livre.altura) {
        val largura = livre.largura * 9 / 20
        val naEsquerda = tocado.meioX >= livre.meioX
        return LugarDoCartao(if (naEsquerda) livre.copy(direita = livre.esquerda + largura) else livre.copy(esquerda = livre.direita - largura), embaixo = true)
    }
    val minimo = livre.altura * 2 / 5
    val maximo = livre.altura * 2 / 3
    val abaixo = livre.base - tocado.base - folga
    val acima = tocado.topo - livre.topo - folga
    val embaixo = abaixo >= minimo || abaixo >= acima
    // De um parágrafo que ocupa quase a tela toda, é melhor tampar um pouco do que mostrar um cartão sem altura.
    val altura = (if (embaixo) abaixo else acima).coerceIn(minimo, maximo)
    return LugarDoCartao(if (embaixo) livre.copy(topo = livre.base - altura) else livre.copy(base = livre.topo + altura), embaixo)
}

/** A frase ou a palavra tocada, por cima do outro app. */
@Composable
fun CartaoFlutuante(cartao: Cartao, livre: Area, controle: ControleDaTela, aoAbrirNoDicionario: (palavra: String, lingua: Lingua) -> Unit) {
    val lugar = lugarDoCartao(livre, cartao.lugar, with(LocalDensity.current) { 6.dp.roundToPx() })
    val volta = (cartao as? Cartao.Palavra)?.volta
    Box(Modifier.em(lugar.area).padding(8.dp), if (lugar.embaixo) Alignment.BottomCenter else Alignment.TopCenter) {
        Surface(
            Modifier.widthIn(max = 560.dp).fillMaxWidth(),
            shape = RoundedCornerShape(20.dp), color = Cores.Superficie, contentColor = Cores.Texto, border = BorderStroke(1.dp, Cores.Linha), shadowElevation = 12.dp,
        ) {
            Column {
                Row(Modifier.fillMaxWidth().padding(start = if (volta != null) 6.dp else 20.dp, end = 6.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                    if (volta != null) BotaoDesenho(R.drawable.ic_voltar, "Voltar para a frase", controle::voltar, cor = Cores.Apagado)
                    Text(if (cartao is Cartao.Palavra) "Palavra" else "Frase", Modifier.weight(1f), color = Cores.Apagado, style = MaterialTheme.typography.labelLarge)
                    BotaoDesenho(R.drawable.ic_fechar, "Fechar o cartão", controle::fecharCartao, cor = Cores.Apagado)
                }
                // Cada cartão começa do alto, e não de onde o anterior parou.
                key(cartao) {
                    Box(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
                        when (cartao) {
                            is Cartao.Palavra -> CartaoDePalavra(cartao.toque, aoAbrirNoDicionario)
                            is Cartao.Frase -> CartaoDeFrase(cartao.frase, { controle.abrirPalavra(it.texto, it.posicao, it.lingua) }, origemDoSalvo = "toque")
                        }
                    }
                }
            }
        }
    }
}
