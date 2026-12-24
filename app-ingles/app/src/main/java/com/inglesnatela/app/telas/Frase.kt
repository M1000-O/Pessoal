package com.inglesnatela.app.telas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inglesnatela.app.Pecas
import com.inglesnatela.app.R
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.traducao.ExpressaoAchada
import com.inglesnatela.app.nucleo.traducao.Origem
import com.inglesnatela.app.nucleo.traducao.Traducao
import com.inglesnatela.app.nucleo.treino.Salvo
import com.inglesnatela.app.voz.EstadoDaVoz
import kotlinx.coroutines.withContext

/** As peças do app para qualquer parte da tela, dentro dele ou por cima de outros apps. */
val LocalPecas = staticCompositionLocalOf<Pecas> { error("Falta LocalPecas em volta da tela") }

/** O que a pessoa tocou: a palavra que está em [posicao] do [texto]. */
data class Toque(val texto: String, val posicao: Int, val lingua: Lingua)

/** Um texto traduzido do jeito que o cartão mostra: inglês e português nos seus lugares, em qualquer sentido. */
data class FraseTraduzida(val en: String, val pt: String, val de: Lingua, val origem: Origem, val expressoes: List<ExpressaoAchada>, val outras: List<String>) {
    val recebida get() = if (de == Lingua.EN) en else pt
    val traduzida get() = if (de == Lingua.EN) pt else en
}

fun Traducao.emFrase() = FraseTraduzida(
    en = if (de == Lingua.EN) original.trim() else traduzido.trim(), pt = if (de == Lingua.EN) traduzido.trim() else original.trim(), de = de, origem = origem, expressoes = expressoes, outras = outras,
)

/** Se este par já está salvo; acompanha mudanças feitas em outra tela. */
@Composable
fun salvoAgora(en: String, pt: String): Salvo? {
    val banco = LocalPecas.current.banco
    val salvos by banco.salvos.collectAsStateWithLifecycle()
    return remember(salvos, en, pt) { banco.achar(en, pt) }
}

/** O inglês escrito com letras que um brasileiro lê: "áim lúkin fóruard". */
@Composable
fun LinhaDoSom(ingles: String, modifier: Modifier = Modifier, estilo: TextStyle = Letras.Som) {
    val pecas = LocalPecas.current
    val ajustes by pecas.preferencias.ajustes.collectAsStateWithLifecycle()
    val som by produceState("", ingles, ajustes.sotaque) { value = withContext(pecas.fundo) { pecas.cerebro().som(ingles, ajustes.sotaque) } }
    Text(som.ifEmpty { " " }, modifier.semantics { if (som.isNotEmpty()) contentDescription = "Pronúncia: $som" }, color = Cores.Som, style = estilo)
}

/** Botão com desenho em cima e nome embaixo, para caber quatro lado a lado. */
@Composable
fun RowScope.Acao(desenho: Int, nome: String, aoTocar: () -> Unit, cor: Color = Cores.Texto, descricao: String = nome, ativo: Boolean = true) =
    Surface(aoTocar, Modifier.weight(1f).semantics { contentDescription = descricao }, enabled = ativo, shape = MaterialTheme.shapes.small, color = Cores.Elevada) {
        Column(Modifier.heightIn(min = 56.dp).padding(horizontal = 2.dp, vertical = 8.dp), Arrangement.spacedBy(4.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            Icone(desenho, null, cor = if (ativo) cor else Cores.Apagado)
            Text(nome, color = if (ativo) cor else Cores.Apagado, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 1)
        }
    }

private class AcaoDoIngles(val desenho: Int, val nome: String, val cor: Color, val descricao: String = nome, val ativa: Boolean = true, val fazer: () -> Unit)

/** Ouvir, ouvir devagar, repetir em voz alta e salvar: o que se faz com qualquer texto em inglês. */
@Composable
private fun acoes(ingles: String, pratica: PraticaDeFala, salvo: Boolean, aoSalvar: (() -> Unit)?, nomeAoSalvar: String): List<AcaoDoIngles> {
    val pecas = LocalPecas.current
    val lendo by pecas.leitor.lendo.collectAsStateWithLifecycle()
    val voz by pecas.leitor.estado.collectAsStateWithLifecycle()
    val este = lendo?.takeIf { it.texto == ingles }
    val temVoz = voz == EstadoDaVoz.PRONTA || voz == EstadoDaVoz.CARREGANDO
    fun ler(devagar: Boolean) = if (este?.devagar == devagar) pecas.leitor.parar() else pecas.leitor.falar(ingles, Lingua.EN, devagar)
    return buildList {
        for (devagar in listOf(false, true)) {
            val lendoAssim = este?.devagar == devagar
            add(AcaoDoIngles(if (lendoAssim) R.drawable.ic_parar else if (devagar) R.drawable.ic_devagar else R.drawable.ic_ouvir, if (lendoAssim) "Parar" else if (devagar) "Devagar" else "Ouvir", Cores.Ingles, ativa = temVoz) { ler(devagar) })
        }
        if (pratica.disponivel) add(AcaoDoIngles(if (pratica.ouvindo) R.drawable.ic_parar else R.drawable.ic_repetir, if (pratica.ouvindo) "Parar" else "Repetir", if (pratica.ouvindo) Cores.Erro else Cores.Som, fazer = pratica::alternar))
        if (aoSalvar != null) {
            val nome = if (salvo) "Salvo" else "Salvar"
            add(AcaoDoIngles(if (salvo) R.drawable.ic_salvo else R.drawable.ic_salvar, nome, if (salvo) Cores.Portugues else Cores.Texto, "$nome $nomeAoSalvar".trim(), fazer = aoSalvar))
        }
    }
}

@Composable
private fun AvisoDeVoz() {
    val voz by LocalPecas.current.leitor.estado.collectAsStateWithLifecycle()
    if (voz == EstadoDaVoz.FALTA_VOZ || voz == EstadoDaVoz.SEM_MOTOR) FaltaVoz(voz)
}

@Composable
fun AcoesDoIngles(ingles: String, pratica: PraticaDeFala, salvo: Boolean, aoSalvar: (() -> Unit)?, modifier: Modifier = Modifier, nomeAoSalvar: String = "") = Column(modifier, Arrangement.spacedBy(8.dp)) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        for (a in acoes(ingles, pratica, salvo, aoSalvar, nomeAoSalvar)) Acao(a.desenho, a.nome, a.fazer, a.cor, a.descricao, a.ativa)
    }
    AvisoDeVoz()
}

/** As mesmas ações em uma linha fina, só com os desenhos. [fim] fica na outra ponta dela. */
@Composable
fun AcoesCurtas(ingles: String, pratica: PraticaDeFala, salvo: Boolean, aoSalvar: (() -> Unit)?, modifier: Modifier = Modifier, nomeAoSalvar: String = "", fim: @Composable () -> Unit) = Column(modifier) {
    var pediuVoz by remember(ingles) { mutableStateOf(false) }
    // Com a letra grande ou o celular estreito, a ponta desce para a linha de baixo em vez de ser espremida.
    FlowRow(Modifier.fillMaxWidth(), itemVerticalAlignment = Alignment.CenterVertically) {
        Row { for (a in acoes(ingles, pratica, salvo, aoSalvar, nomeAoSalvar)) BotaoPequeno(a.desenho, a.descricao, if (a.ativa) a.fazer else ({ pediuVoz = true }), cor = if (a.ativa) a.cor else Cores.Apagado) }
        Row(Modifier.weight(1f), Arrangement.End, Alignment.CenterVertically) { fim() }
    }
    // Falta espaço para avisar antes de a pessoa querer ouvir.
    if (pediuVoz) AvisoDeVoz()
}
