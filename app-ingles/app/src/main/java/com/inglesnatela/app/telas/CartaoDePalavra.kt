package com.inglesnatela.app.telas

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inglesnatela.app.R
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.dicionario.Classe
import com.inglesnatela.app.nucleo.dicionario.Exemplo
import com.inglesnatela.app.nucleo.dicionario.PalavraTocada
import com.inglesnatela.app.nucleo.dicionario.Verbete
import com.inglesnatela.app.nucleo.pronuncia.Dica
import com.inglesnatela.app.nucleo.pronuncia.Sotaque
import com.inglesnatela.app.nucleo.texto.separarFrases
import kotlinx.coroutines.withContext

/** O que o dicionário achou; [tocada] é nula quando não há palavra naquele lugar. */
class Resposta(val tocada: PalavraTocada?)

/** Procura a palavra tocada; é nulo enquanto procura. */
@Composable
fun respostaDe(toque: Toque): Resposta? {
    val pecas = LocalPecas.current
    val resposta by produceState<Resposta?>(null, toque) { value = withContext(pecas.fundo) { Resposta(pecas.cerebro().sentido.daPalavra(toque.texto, toque.posicao, toque.lingua)) } }
    return resposta
}

/** O cartão de uma palavra só: o que ela quer dizer naquela frase, como se fala e os outros sentidos. */
@Composable
fun CartaoDePalavra(toque: Toque, aoAbrirNoDicionario: (palavra: String, lingua: Lingua) -> Unit, modifier: Modifier = Modifier) {
    val r = respostaDe(toque)
    Column(modifier, Arrangement.spacedBy(14.dp)) {
        when {
            r == null -> Box(Modifier.fillMaxWidth().heightIn(min = 180.dp), Alignment.Center) { CircularProgressIndicator(color = Cores.Portugues) }
            r.tocada == null -> Explicacao("Toque em cima de uma palavra.")
            toque.lingua == Lingua.EN -> PalavraEmIngles(r.tocada, fraseEmVolta(toque), aoAbrirNoDicionario)
            else -> PalavraEmPortugues(r.tocada, aoAbrirNoDicionario)
        }
    }
}

/** Só a frase onde a palavra está, para guardar junto com ela. */
fun fraseEmVolta(toque: Toque): String? = separarFrases(toque.texto).firstOrNull { toque.posicao in it.inicio..it.fim }?.texto?.takeIf { ' ' in it.trim() }

@Composable
private fun ColumnScope.PalavraEmIngles(tocada: PalavraTocada, frase: String?, aoAbrirNoDicionario: (String, Lingua) -> Unit) {
    val principal = tocada.verbetes.firstOrNull()
    val escrita = principal?.escrita ?: tocada.palavra
    // No treino vale a palavra de dicionário, com a frase para lembrar de onde ela veio.
    val paraSalvar = principal?.palavra ?: tocada.palavra
    val significado = tocada.significado
    CabecalhoDaPalavra(escrita, principal, significado, paraSalvar, frase, "toque")

    if (significado != null && frase != null) Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("nesta frase", color = Cores.Portugues, style = MaterialTheme.typography.labelMedium)
        Text(significado, style = MaterialTheme.typography.titleLarge)
        if (tocada.naFrase != null && !tocada.naFrase.equals(significado, ignoreCase = true)) Explicacao("Na tradução: “${tocada.naFrase}”")
    }
    tocada.expressao?.let { CartaoDeExpressao(it.nome, it.sentido, it.exemplo) }
    RestoDaPalavra(tocada, aoAbrirNoDicionario)
}

/** Os outros sentidos, um exemplo e como falar uma palavra em inglês. */
@Composable
fun ColumnScope.RestoDaPalavra(tocada: PalavraTocada, aoAbrirNoDicionario: (String, Lingua) -> Unit) {
    val pecas = LocalPecas.current
    val principal = tocada.verbetes.firstOrNull()
    val temOutros = tocada.verbetes.any { it.traducoes.isNotEmpty() }
    if (temOutros) {
        HorizontalDivider(color = Cores.Linha)
        for (v in tocada.verbetes.filter { it.traducoes.isNotEmpty() }) Significados(v, nome = v.palavra.takeIf { tocada.verbetes.size > 1 }, porClasse = 4)
    }
    if (tocada.significado == null && !temOutros) Explicacao("“${tocada.palavra}” não está no dicionário. Pode ser um nome, uma marca ou um erro de escrita.")

    val exemplo by produceState<Exemplo?>(null, principal) { value = principal?.let { v -> withContext(pecas.fundo) { pecas.cerebro().dicionario.exemplos(v).firstOrNull() } } }
    exemplo?.let { LinhaDeExemplo(it, null) }
    ComoFalar(principal?.escrita ?: tocada.palavra)
    if (principal != null) BotaoVazado("Ver tudo no dicionário", { aoAbrirNoDicionario(principal.palavra, Lingua.EN) }, Modifier.fillMaxWidth(), R.drawable.ic_dicionario)
}

@Composable
private fun ColumnScope.PalavraEmPortugues(tocada: PalavraTocada, aoAbrirNoDicionario: (String, Lingua) -> Unit) {
    val principal = tocada.verbetes.firstOrNull()
    Text(principal?.escrita ?: tocada.palavra, style = Letras.Palavra)
    principal?.procurada?.let { Explicacao("${it.tipo} de ${principal.palavra}") }
    val traducoes = (listOfNotNull(tocada.significado) + tocada.verbetes.flatMap { v -> v.traducoes.map { it.texto } }).distinct()
    if (traducoes.isEmpty()) Explicacao("“${tocada.palavra}” não está no dicionário.")
    else {
        Text("em inglês", color = Cores.Ingles, style = MaterialTheme.typography.labelMedium)
        Column { for (t in traducoes.take(6)) LinhaEmIngles(t, tocada.palavra, { aoAbrirNoDicionario(t, Lingua.EN) }) }
    }
    if (principal != null) BotaoVazado("Ver tudo no dicionário", { aoAbrirNoDicionario(principal.palavra, Lingua.PT) }, Modifier.fillMaxWidth(), R.drawable.ic_dicionario)
}

/** "went" quando a busca foi por ela, mesmo que o verbete seja "go". */
val Verbete.escrita get() = procurada?.palavra ?: palavra

/** A palavra grande, com nível, pronúncia e botões. */
@Composable
fun CabecalhoDaPalavra(escrita: String, verbete: Verbete?, significado: String?, paraSalvar: String, frase: String?, origem: String) {
    val pecas = LocalPecas.current
    val ajustes by pecas.preferencias.ajustes.collectAsStateWithLifecycle()
    val pratica = rememberPraticaDeFala(escrita)
    val traducao = significado ?: verbete?.traducoes?.firstOrNull()?.texto
    val salvo = traducao?.let { salvoAgora(paraSalvar, it) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Text(escrita, Modifier.weight(1f, fill = false), style = Letras.Palavra)
            verbete?.nivel?.let { Etiqueta("nível $it", Cores.Apagado) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            LinhaDoSom(escrita, estilo = Letras.SomGrande)
            val ipa by produceState<String?>(null, escrita, ajustes.sotaque) { value = withContext(pecas.fundo) { pecas.cerebro().dicionario.ipa(escrita, ajustes.sotaque) } }
            ipa?.let { Explicacao("/${it.substringBefore(',').trim('/', ' ')}/") }
        }
        verbete?.procurada?.let { Explicacao("${it.tipo} de ${verbete.palavra}") }
    }
    ResultadoDaFala(pratica)
    AcoesDoIngles(
        escrita, pratica, salvo != null, traducao?.let { t -> { if (salvo != null) pecas.banco.tirar(salvo.id) else pecas.banco.salvar(paraSalvar, t, origem, frase) } }, nomeAoSalvar = paraSalvar,
    )
}

/** As traduções juntas por classe: "verbo  ver, enxergar". */
@Composable
fun Significados(verbete: Verbete, nome: String?, porClasse: Int, modifier: Modifier = Modifier) = Column(modifier, Arrangement.spacedBy(8.dp)) {
    if (nome != null) Text(nome, style = MaterialTheme.typography.titleMedium)
    for ((classe, traducoes) in verbete.traducoes.groupBy { it.classe }) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        NomeDaClasse(classe)
        Text(traducoes.take(porClasse).joinToString(", ") { it.texto }, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun NomeDaClasse(classe: Classe) {
    if (classe.nome.isNotEmpty()) Text(classe.nome, Modifier.widthIn(min = 92.dp).padding(top = 3.dp), color = Cores.Apagado, style = MaterialTheme.typography.labelMedium)
}

/** Uma palavra em inglês dentro de uma lista: tocar abre, e os botões ouvem e salvam. */
@Composable
fun LinhaEmIngles(ingles: String, portugues: String, aoTocar: () -> Unit, classe: Classe? = null) {
    val pecas = LocalPecas.current
    val salvo = salvoAgora(ingles, portugues)
    Row(Modifier.fillMaxWidth().clickable(onClick = aoTocar).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(ingles, style = MaterialTheme.typography.titleLarge)
                if (classe != null && classe.nome.isNotEmpty()) Text(classe.nome, color = Cores.Apagado, style = MaterialTheme.typography.labelMedium)
            }
            LinhaDoSom(ingles)
        }
        BotaoDesenho(R.drawable.ic_ouvir, "Ouvir $ingles", { pecas.leitor.falar(ingles, Lingua.EN) }, cor = Cores.Ingles)
        BotaoDesenho(
            if (salvo != null) R.drawable.ic_salvo else R.drawable.ic_salvar, if (salvo != null) "Salvo: $ingles" else "Salvar $ingles",
            { if (salvo != null) pecas.banco.tirar(salvo.id) else pecas.banco.salvar(ingles, portugues, "dicionario") }, cor = if (salvo != null) Cores.Portugues else Cores.Texto,
        )
    }
}

@Composable
fun LinhaDeExemplo(exemplo: Exemplo, aoTocar: ((Toque) -> Unit)?) {
    val pecas = LocalPecas.current
    val lendo by pecas.leitor.lendo.collectAsStateWithLifecycle()
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            TextoTocavel(exemplo.en, MaterialTheme.typography.bodyLarge, aoTocar?.let { { posicao -> it(Toque(exemplo.en, posicao, Lingua.EN)) } }, aceso = lendo?.takeIf { it.texto == exemplo.en }?.trecho)
            Explicacao(exemplo.pt)
        }
        BotaoDesenho(R.drawable.ic_ouvir, "Ouvir o exemplo", { pecas.leitor.falar(exemplo.en, Lingua.EN) }, cor = Cores.Ingles)
    }
}

/** As dicas de pronúncia de uma palavra, para quem fala português. */
@Composable
fun ComoFalar(palavra: String) {
    val pecas = LocalPecas.current
    val ajustes by pecas.preferencias.ajustes.collectAsStateWithLifecycle()
    val dicas by produceState(emptyList<Dica>(), palavra, ajustes.sotaque) { value = withContext(pecas.fundo) { dicas(pecas, palavra) } }
    if (dicas.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("como falar", color = Cores.Som, style = MaterialTheme.typography.labelMedium)
        for (d in dicas) Column {
            Text(d.titulo, style = MaterialTheme.typography.titleMedium)
            Explicacao(d.texto)
        }
        Explicacao(if (ajustes.sotaque == Sotaque.AMERICANO) "Sotaque americano" else "Sotaque britânico")
    }
}
