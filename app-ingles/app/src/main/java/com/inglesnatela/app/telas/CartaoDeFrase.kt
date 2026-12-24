package com.inglesnatela.app.telas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inglesnatela.app.R
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.dicionario.Pedaco
import com.inglesnatela.app.nucleo.texto.TipoDeToken
import com.inglesnatela.app.nucleo.texto.tokenizar
import com.inglesnatela.app.nucleo.traducao.ExpressaoAchada
import com.inglesnatela.app.nucleo.traducao.Origem
import kotlinx.coroutines.withContext

/** Acima disto o texto usa letra menor e a pronúncia só aparece quando pedida. */
private const val TEXTO_LONGO = 180

/** Acima disto o "Palavra por palavra" ficaria lento e comprido demais; aí é só tocar na palavra. */
private const val CABE_PALAVRA_POR_PALAVRA = 400

/**
 * Uma frase nas duas línguas, com voz, pronúncia, treino de fala e salvar. O app usa na tela Traduzir e o
 * botão flutuante usa por cima dos outros apps. Sem [comPortugues] mostra só o inglês, para quando o português já está à vista.
 */
@Composable
fun CartaoDeFrase(frase: FraseTraduzida, aoTocar: (Toque) -> Unit, modifier: Modifier = Modifier, inglesPrimeiro: Boolean = true, comPortugues: Boolean = true, origemDoSalvo: String = "traduzir") = Column(modifier, Arrangement.spacedBy(14.dp)) {
    if (!comPortugues) ParteEmIngles(frase, aoTocar, origemDoSalvo)
    else if (inglesPrimeiro) {
        ParteEmIngles(frase, aoTocar, origemDoSalvo)
        HorizontalDivider(color = Cores.Linha)
        ParteEmPortugues(frase, aoTocar)
    } else {
        ParteEmPortugues(frase, aoTocar)
        HorizontalDivider(color = Cores.Linha)
        ParteEmIngles(frase, aoTocar, origemDoSalvo)
    }
    if (frase.expressoes.isNotEmpty()) Expressoes(frase.expressoes)
    if (frase.en.length <= CABE_PALAVRA_POR_PALAVRA && ' ' in frase.en) PalavraPorPalavra(frase.en, aoTocar)
}

@Composable
private fun ParteEmIngles(frase: FraseTraduzida, aoTocar: (Toque) -> Unit, origemDoSalvo: String) {
    val pecas = LocalPecas.current
    val contexto = LocalContext.current
    val lendo by pecas.leitor.lendo.collectAsStateWithLifecycle()
    val pratica = rememberPraticaDeFala(frase.en)
    val salvo = salvoAgora(frase.en, frase.pt)
    val longo = frase.en.length > TEXTO_LONGO
    var verSom by rememberSaveable(frase.en) { mutableStateOf(!longo) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CabecalhoDaLingua(Lingua.EN) { copiar(contexto, frase.en) }
        TextoTocavel(
            frase.en, if (longo) Letras.InglesLongo else Letras.Ingles, { aoTocar(Toque(frase.en, it, Lingua.EN)) }, Modifier.fillMaxWidth(),
            aceso = lendo?.takeIf { it.texto == frase.en }?.trecho, cores = pratica.cores,
        )
        if (verSom) LinhaDoSom(frase.en) else Text("Ver a pronúncia", Modifier.clickable { verSom = true }.padding(vertical = 8.dp), color = Cores.Som, style = MaterialTheme.typography.labelLarge)
        ResultadoDaFala(pratica)
        AcoesDoIngles(frase.en, pratica, salvo != null, { if (salvo != null) pecas.banco.tirar(salvo.id) else pecas.banco.salvar(frase.en, frase.pt, origemDoSalvo) })
    }
}

@Composable
private fun ParteEmPortugues(frase: FraseTraduzida, aoTocar: (Toque) -> Unit) {
    val contexto = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CabecalhoDaLingua(Lingua.PT) { copiar(contexto, frase.pt) }
        TextoTocavel(frase.pt, if (frase.pt.length > TEXTO_LONGO) MaterialTheme.typography.bodyLarge else Letras.Portugues, { aoTocar(Toque(frase.pt, it, Lingua.PT)) }, Modifier.fillMaxWidth())
        if (frase.outras.isNotEmpty()) Explicacao("Também pode ser: ${frase.outras.take(4).joinToString(", ")}")
        if (frase.origem == Origem.IGUAL) Explicacao("Parece um nome, ou não há o que traduzir.")
    }
}

/** O nome da língua na cor dela, com o botão de copiar. */
@Composable
private fun CabecalhoDaLingua(lingua: Lingua, aoCopiar: () -> Unit) = Row(Modifier.fillMaxWidth().heightIn(max = 28.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
    Text(lingua.nome, color = lingua.cor, style = MaterialTheme.typography.labelMedium)
    BotaoDesenho(R.drawable.ic_copiar, "Copiar em ${lingua.nome}", aoCopiar, Modifier.offset(x = 14.dp), cor = Cores.Apagado)
}

@Composable
fun Expressoes(expressoes: List<ExpressaoAchada>) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    for (e in expressoes.distinctBy { it.nome }) CartaoDeExpressao(e.nome, e.sentido, e.exemplo)
}

/** Uma expressão explicada, com exemplo, voz e salvar. */
@Composable
fun CartaoDeExpressao(nome: String, sentido: String, exemplo: String?, modifier: Modifier = Modifier) {
    val pecas = LocalPecas.current
    val salvo = salvoAgora(nome, sentido)
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = Cores.Elevada, contentColor = Cores.Texto) {
        Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 12.dp), Arrangement.spacedBy(4.dp)) {
            Column(Modifier.weight(1f).padding(top = 4.dp), Arrangement.spacedBy(2.dp)) {
                Text("expressão", color = Cores.Som, style = MaterialTheme.typography.labelMedium)
                Text(nome, style = MaterialTheme.typography.titleLarge)
                LinhaDoSom(nome)
                Text(sentido, style = MaterialTheme.typography.bodyLarge)
                if (exemplo != null) Explicacao(exemplo, Modifier.padding(top = 4.dp))
            }
            Column {
                BotaoDesenho(R.drawable.ic_ouvir, "Ouvir $nome", { pecas.leitor.falar(nome, Lingua.EN) }, cor = Cores.Ingles)
                BotaoDesenho(
                    if (salvo != null) R.drawable.ic_salvo else R.drawable.ic_salvar, if (salvo != null) "Salvo: $nome" else "Salvar $nome",
                    { if (salvo != null) pecas.banco.tirar(salvo.id) else pecas.banco.salvar(nome, sentido, "toque", exemplo) }, cor = if (salvo != null) Cores.Portugues else Cores.Texto,
                )
            }
        }
    }
}

/** Um pedaço da frase com o que ele quer dizer; nomes e números não têm [significado]. */
private class Celula(val texto: String, val inicio: Int, val significado: String?)

/** A frase inteira em colunas: a palavra em inglês, como se fala e o que quer dizer ali. */
@Composable
fun PalavraPorPalavra(ingles: String, aoTocar: (Toque) -> Unit) {
    val pecas = LocalPecas.current
    var aberto by rememberSaveable(ingles) { mutableStateOf(false) }
    Column {
        Row(Modifier.fillMaxWidth().clickable { aberto = !aberto }.heightIn(min = 48.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Palavra por palavra", style = MaterialTheme.typography.titleMedium)
            Icone(R.drawable.ic_abrir, if (aberto) "Fechar" else "Abrir", Modifier.rotate(if (aberto) 180f else 0f), cor = Cores.Apagado)
        }
        AnimatedVisibility(aberto) {
            val celulas by produceState<List<Celula>?>(null, ingles) { value = withContext(pecas.fundo) { celulas(ingles, pecas.cerebro().sentido.palavraPorPalavra(ingles, Lingua.EN)) } }
            val prontas = celulas
            if (prontas == null) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 12.dp), color = Cores.Som, trackColor = Cores.Elevada)
            else FlowRow(Modifier.fillMaxWidth().padding(top = 4.dp), Arrangement.spacedBy(6.dp), Arrangement.spacedBy(6.dp)) {
                for (c in prontas) Surface({ aoTocar(Toque(ingles, c.inicio, Lingua.EN)) }, shape = MaterialTheme.shapes.small, color = if (c.significado == null) Color.Transparent else Cores.Elevada, contentColor = Cores.Texto) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                        Text(c.texto, style = MaterialTheme.typography.titleMedium)
                        LinhaDoSom(c.texto, estilo = MaterialTheme.typography.bodySmall)
                        Text(c.significado ?: " ", color = Cores.Portugues, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

private fun celulas(ingles: String, pedacos: List<Pedaco>): List<Celula> {
    val soltos = tokenizar(ingles).filter { t -> t.tipo in COM_SOM && pedacos.none { t.inicio < it.inicio + it.texto.length && t.fim > it.inicio } }.map { Celula(it.texto, it.inicio, null) }
    return (pedacos.map { Celula(it.texto, it.inicio, it.significado) } + soltos).sortedBy { it.inicio }
}

private val COM_SOM = setOf(TipoDeToken.PALAVRA, TipoDeToken.NUMERO)
