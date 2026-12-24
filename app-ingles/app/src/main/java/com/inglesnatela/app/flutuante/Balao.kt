package com.inglesnatela.app.flutuante

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inglesnatela.app.R
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.dicionario.PalavraTocada
import com.inglesnatela.app.nucleo.traducao.Origem
import com.inglesnatela.app.telas.AcoesCurtas
import com.inglesnatela.app.telas.BotaoVazado
import com.inglesnatela.app.telas.Cores
import com.inglesnatela.app.telas.Explicacao
import com.inglesnatela.app.telas.Expressoes
import com.inglesnatela.app.telas.FraseTraduzida
import com.inglesnatela.app.telas.Icone
import com.inglesnatela.app.telas.Letras
import com.inglesnatela.app.telas.LinhaDoSom
import com.inglesnatela.app.telas.LinhaEmIngles
import com.inglesnatela.app.telas.LocalPecas
import com.inglesnatela.app.telas.PalavraPorPalavra
import com.inglesnatela.app.telas.PraticaDeFala
import com.inglesnatela.app.telas.RestoDaPalavra
import com.inglesnatela.app.telas.ResultadoDaFala
import com.inglesnatela.app.telas.TextoTocavel
import com.inglesnatela.app.telas.Toque
import com.inglesnatela.app.telas.copiar
import com.inglesnatela.app.telas.cor
import com.inglesnatela.app.telas.escrita
import com.inglesnatela.app.telas.fraseEmVolta
import com.inglesnatela.app.telas.nome
import com.inglesnatela.app.telas.rememberPraticaDeFala
import com.inglesnatela.app.telas.respostaDe
import com.inglesnatela.app.telas.salvoAgora

/** Em uma frase maior que isto só o inglês aparece de início; a tradução dela já está na tela. */
private const val FRASE_CURTA = 90

/** Acima disto o "Palavra por palavra" ficaria comprido demais. */
private const val CABE_PALAVRA_POR_PALAVRA = 400

/**
 * Uma frase no menor espaço possível: o inglês, como se fala, o português e os botões. [tudo] mostra o resto.
 * [canto] fica no alto, à direita, e [fim] na ponta da linha dos botões.
 */
@Composable
fun FraseCurta(frase: FraseTraduzida, tudo: Boolean, aoTocar: (Toque) -> Unit, origemDoSalvo: String, canto: @Composable () -> Unit, fim: @Composable () -> Unit) = Column {
    val pratica = rememberPraticaDeFala(frase.en)
    TextoDaFrase(frase, tudo, aoTocar, pratica, canto = canto)
    AcoesDaFrase(frase, pratica, origemDoSalvo, fim = fim)
    if (tudo) RestoDaFrase(frase, aoTocar)
}

@Composable
fun TextoDaFrase(frase: FraseTraduzida, tudo: Boolean, aoTocar: (Toque) -> Unit, pratica: PraticaDeFala, comPortugues: Boolean = tudo || frase.curta, canto: @Composable () -> Unit) = Column {
    val lendo by LocalPecas.current.leitor.lendo.collectAsStateWithLifecycle()
    Row(Modifier.fillMaxWidth()) {
        TextoTocavel(frase.en, Letras.InglesCurto, { aoTocar(Toque(frase.en, it, Lingua.EN)) }, Modifier.weight(1f).padding(top = 7.dp), aceso = lendo?.takeIf { it.texto == frase.en }?.trecho, cores = pratica.cores)
        canto()
    }
    if (tudo || frase.curta) LinhaDoSom(frase.en, Modifier.padding(end = 8.dp), Letras.SomCurto)
    if (comPortugues) TextoTocavel(frase.pt, MaterialTheme.typography.bodyMedium, { aoTocar(Toque(frase.pt, it, Lingua.PT)) }, Modifier.fillMaxWidth().padding(top = 2.dp, end = 8.dp))
    if (frase.origem == Origem.IGUAL) Explicacao("Parece um nome, ou não há o que traduzir.")
    ResultadoDaFala(pratica, Modifier.padding(top = 4.dp, end = 8.dp))
}

@Composable
fun AcoesDaFrase(frase: FraseTraduzida, pratica: PraticaDeFala, origemDoSalvo: String, modifier: Modifier = Modifier, fim: @Composable () -> Unit) {
    val banco = LocalPecas.current.banco
    val salvo = salvoAgora(frase.en, frase.pt)
    AcoesCurtas(frase.en, pratica, salvo != null, { if (salvo != null) banco.tirar(salvo.id) else banco.salvar(frase.en, frase.pt, origemDoSalvo) }, modifier.recuadas(), fim = fim)
}

@Composable
fun RestoDaFrase(frase: FraseTraduzida, aoTocar: (Toque) -> Unit) = Column(Modifier.padding(top = 4.dp, end = 8.dp, bottom = 10.dp), Arrangement.spacedBy(10.dp)) {
    val contexto = LocalContext.current
    if (frase.outras.isNotEmpty()) Explicacao("Também pode ser: ${frase.outras.take(4).joinToString(", ")}")
    if (frase.expressoes.isNotEmpty()) Expressoes(frase.expressoes)
    if (frase.en.length <= CABE_PALAVRA_POR_PALAVRA && ' ' in frase.en) PalavraPorPalavra(frase.en, aoTocar)
    FlowRow(Modifier.recuadas(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Copiar(Lingua.EN) { copiar(contexto, frase.en) }
        Copiar(Lingua.PT) { copiar(contexto, frase.pt) }
    }
}

private val FraseTraduzida.curta get() = en.length <= FRASE_CURTA

@Composable
private fun Copiar(lingua: Lingua, aoTocar: () -> Unit) = Row(Modifier.clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = aoTocar).heightIn(min = 36.dp).padding(horizontal = 10.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
    Icone(R.drawable.ic_copiar, null, cor = lingua.cor, tamanho = 16.dp)
    Text("Copiar em ${lingua.nome}", color = lingua.cor, style = MaterialTheme.typography.labelMedium)
}

/** Uma palavra no menor espaço possível: ela em inglês, como se fala, o que quer dizer ali e os botões. */
@Composable
fun PalavraCurta(toque: Toque, tudo: Boolean, aoAbrirNoDicionario: (palavra: String, lingua: Lingua) -> Unit, canto: @Composable () -> Unit = {}, fim: @Composable () -> Unit) = Column {
    val resposta = respostaDe(toque)
    val tocada = resposta?.tocada
    if (tocada == null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (resposta == null) LinearProgressIndicator(Modifier.weight(1f).padding(horizontal = 4.dp), color = Cores.Portugues, trackColor = Cores.Elevada) else Explicacao("Toque em cima de uma palavra.", Modifier.weight(1f))
        canto()
    } else Achada(tocada, toque, tudo, aoAbrirNoDicionario, canto, fim)
}

@Composable
private fun Achada(tocada: PalavraTocada, toque: Toque, tudo: Boolean, aoAbrirNoDicionario: (String, Lingua) -> Unit, canto: @Composable () -> Unit, fim: @Composable () -> Unit) {
    val pecas = LocalPecas.current
    val principal = tocada.verbetes.firstOrNull()
    val doIngles = toque.lingua == Lingua.EN
    val escrita = principal?.escrita ?: tocada.palavra
    val traducoes = (listOfNotNull(tocada.significado) + tocada.verbetes.flatMap { v -> v.traducoes.map { it.texto } }).distinctBy { it.lowercase() }
    // Quem toca em uma palavra em português quer a palavra em inglês: é ela que fica grande e fala.
    val ingles = if (doIngles) escrita else traducoes.firstOrNull()
    Row(Modifier.fillMaxWidth()) {
        FlowRow(Modifier.weight(1f).padding(top = 5.dp), Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Text(ingles ?: escrita, style = Letras.PalavraCurta)
            if (ingles != null) LinhaDoSom(ingles, estilo = Letras.SomCurto)
        }
        canto()
    }
    val outras = traducoes.drop(1).take(3).joinToString(", ")
    val portugues = if (doIngles) traducoes.firstOrNull() else escrita
    if (ingles == null || portugues == null) Explicacao("“${tocada.palavra}” não está no dicionário.", Modifier.padding(end = 8.dp))
    else FlowRow(Modifier.padding(end = 8.dp), Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        Text(portugues, style = MaterialTheme.typography.titleMedium)
        if (outras.isNotEmpty()) Explicacao(if (doIngles) outras else "ou $outras")
    }
    // "turned" sozinha é "virar"; em "turned down the offer" o que vale é a expressão.
    tocada.expressao?.let { e -> Text(buildAnnotatedString { withStyle(SpanStyle(color = Cores.Som)) { append(e.nome) }; append(": ${e.sentido}") }, Modifier.padding(end = 8.dp), style = MaterialTheme.typography.bodyMedium) }
    if (ingles != null) {
        val pratica = rememberPraticaDeFala(ingles)
        // No treino vale a palavra de dicionário, com a frase para lembrar de onde ela veio.
        val paraSalvar = if (doIngles) principal?.palavra ?: ingles else ingles
        val salvo = portugues?.let { salvoAgora(paraSalvar, it) }
        ResultadoDaFala(pratica, Modifier.padding(top = 4.dp, end = 8.dp))
        AcoesCurtas(
            ingles, pratica, salvo != null, portugues?.let { pt -> { if (salvo != null) pecas.banco.tirar(salvo.id) else pecas.banco.salvar(paraSalvar, pt, "toque", if (doIngles) fraseEmVolta(toque) else null) } },
            Modifier.recuadas(), nomeAoSalvar = paraSalvar, fim = fim,
        )
    }
    if (tudo) Column(Modifier.padding(top = 4.dp, end = 8.dp, bottom = 10.dp), Arrangement.spacedBy(12.dp)) {
        principal?.procurada?.let { Explicacao("${it.tipo} de ${principal.palavra}") }
        if (tocada.naFrase != null && tocada.naFrase != portugues) Explicacao("Na tradução: “${tocada.naFrase}”")
        if (doIngles) RestoDaPalavra(tocada, aoAbrirNoDicionario)
        else {
            HorizontalDivider(color = Cores.Linha)
            Column { for (t in traducoes.take(6)) LinhaEmIngles(t, tocada.palavra, { aoAbrirNoDicionario(t, Lingua.EN) }) }
            if (principal != null) BotaoVazado("Ver tudo no dicionário", { aoAbrirNoDicionario(principal.palavra, Lingua.PT) }, Modifier.fillMaxWidth(), R.drawable.ic_dicionario)
        }
    }
}

/** Os botões têm uma folga em volta do desenho; começando antes, os desenhos ficam na linha do texto. */
private fun Modifier.recuadas() = layout { peca, limites ->
    val folga = 10.dp.roundToPx()
    val p = peca.measure(limites.copy(minWidth = limites.maxWidth + folga, maxWidth = limites.maxWidth + folga))
    layout(p.width - folga, p.height) { p.place(-folga, 0) }
}

/** Mostra ou esconde o que não coube no cartão pequeno. O nome avisa quando há uma expressão para aprender. */
@Composable
fun BotaoMais(frase: FraseTraduzida, tudo: Boolean, aoTocar: () -> Unit) = BotaoMais(tudo, if (frase.expressoes.isEmpty()) "mais" else "expressão", aoTocar)

@Composable
fun BotaoMais(tudo: Boolean, nome: String, aoTocar: () -> Unit) = Row(
    Modifier.clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = aoTocar).heightIn(min = 36.dp).padding(horizontal = 10.dp),
    Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
) {
    val cor = if (nome == "mais" || tudo) Cores.Apagado else Cores.Som
    Text(if (tudo) "menos" else nome, color = cor, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
    Icone(R.drawable.ic_abrir, null, Modifier.rotate(if (tudo) 180f else 0f), cor = cor, tamanho = 14.dp)
}
