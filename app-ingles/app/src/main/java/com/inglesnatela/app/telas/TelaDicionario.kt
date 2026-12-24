package com.inglesnatela.app.telas

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.inglesnatela.app.Pecas
import com.inglesnatela.app.R
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.dicionario.Exemplo
import com.inglesnatela.app.nucleo.dicionario.Sentido
import com.inglesnatela.app.nucleo.dicionario.Sugestao
import com.inglesnatela.app.nucleo.dicionario.Verbete
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Uma palavra aberta no dicionário, com todos os verbetes dela. */
data class Pagina(val palavra: String, val lingua: Lingua, val verbetes: List<Verbete>)

/** O que está na tela Dicionário: a busca e as páginas abertas, uma em cima da outra. */
@Stable
class ModeloDoDicionario(private val pecas: Pecas, private val escopo: CoroutineScope) {
    var busca by mutableStateOf("")
        private set
    /** Nulas enquanto a busca ainda não respondeu. */
    var sugestoes: List<Sugestao>? by mutableStateOf(null)
        private set
    var paginas: List<Pagina> by mutableStateOf(emptyList())
        private set
    private var tarefa: Job? = null

    fun escrever(novo: String) {
        busca = novo
        paginas = emptyList()
        tarefa?.cancel()
        if (novo.isBlank()) { sugestoes = null; return }
        tarefa = escopo.launch { sugestoes = withContext(pecas.fundo) { pecas.cerebro().dicionario.sugerir(novo, 30) } }
    }

    fun abrir(palavra: String, lingua: Lingua) {
        escopo.launch {
            val verbetes = withContext(pecas.fundo) { pecas.cerebro().dicionario.verbete(palavra, lingua) }
            if (verbetes.isNotEmpty()) paginas = paginas + Pagina(palavra, lingua, verbetes) else if (paginas.isEmpty()) escrever(palavra)
        }
    }

    fun voltar() { paginas = paginas.dropLast(1) }
}

@Composable
fun TelaDicionario(modelo: ModeloDoDicionario, aoTocar: (Toque) -> Unit, aoTraduzir: (String) -> Unit, modifier: Modifier = Modifier) = Column(modifier.fillMaxSize()) {
    val foco = LocalFocusManager.current
    val pagina = modelo.paginas.lastOrNull()
    BackHandler(pagina != null) { modelo.voltar() }
    fun abrir(palavra: String, lingua: Lingua) { foco.clearFocus(); modelo.abrir(palavra, lingua) }
    CampoDeTexto(
        modelo.busca, modelo::escrever, "Buscar em inglês ou português", Modifier.fillMaxWidth().padding(16.dp).semantics { contentDescription = "Buscar no dicionário" },
        teclado = KeyboardOptions(imeAction = ImeAction.Search), acoes = KeyboardActions { modelo.sugestoes?.firstOrNull()?.let { abrir(it.palavra, it.lingua) } },
        inicio = { if (pagina != null) BotaoDesenho(R.drawable.ic_voltar, "Voltar", modelo::voltar) else Icone(R.drawable.ic_buscar, null, cor = Cores.Apagado) },
        fim = { if (modelo.busca.isNotEmpty()) BotaoDesenho(R.drawable.ic_fechar, "Limpar a busca", { modelo.escrever("") }) },
    )
    val sugestoes = modelo.sugestoes
    when {
        pagina != null -> key(pagina) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp), Arrangement.spacedBy(14.dp)) {
                pagina.verbetes.forEachIndexed { i, v ->
                    if (i > 0) HorizontalDivider(color = Cores.Linha)
                    if (v.lingua == Lingua.EN) VerbeteEmIngles(v, aoTocar, ::abrir) else VerbeteEmPortugues(v, ::abrir)
                }
            }
        }
        sugestoes == null -> Convite(::abrir)
        sugestoes.isEmpty() -> Column(Modifier.padding(horizontal = 16.dp)) {
            Explicacao("Não achei “${modelo.busca.trim()}”. Confira a escrita ou traduza o texto inteiro.")
            TextButton({ aoTraduzir(modelo.busca) }) { Text("Traduzir “${modelo.busca.trim().take(30)}”") }
        }
        else -> LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) { items(sugestoes) { LinhaDeSugestao(it) { abrir(it.palavra, it.lingua) } } }
    }
}

/** Exemplos do que dá para procurar, para a tela não começar vazia. */
@Composable
private fun Convite(aoAbrir: (String, Lingua) -> Unit) = Column(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(10.dp)) {
    Explicacao("Procure uma palavra ou expressão, do jeito que ela aparecer: no passado, no plural ou sem acento.")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((palavra, lingua) in listOf("went" to Lingua.EN, "turn down" to Lingua.EN, "carga" to Lingua.PT, "load" to Lingua.EN)) AssistChip({ aoAbrir(palavra, lingua) }, { Text(palavra, style = MaterialTheme.typography.bodyLarge) })
    }
}

@Composable
private fun LinhaDeSugestao(s: Sugestao, aoTocar: () -> Unit) = Row(Modifier.fillMaxWidth().clickable(onClick = aoTocar).heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
        Text(s.palavra, style = MaterialTheme.typography.titleMedium)
        Text(s.resumo, color = Cores.Apagado, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Etiqueta(s.lingua.nome, s.lingua.cor)
}

@Composable
private fun ColumnScope.VerbeteEmIngles(v: Verbete, aoTocar: (Toque) -> Unit, aoAbrir: (String, Lingua) -> Unit) {
    CabecalhoDaPalavra(v.escrita, v, v.traducoes.firstOrNull()?.texto, v.palavra, null, "dicionario")
    if (v.procurada != null) TextButton({ aoAbrir(v.palavra, Lingua.EN) }) { Text("Abrir ${v.palavra}") }
    if (v.traducoes.isNotEmpty()) Significados(v, null, porClasse = 8)
    ComoFalar(v.escrita)
    Exemplos(v, aoTocar)
    if (v.expressoes.isNotEmpty()) Parte("Expressões com ${v.palavra}") { ListaQueAbre(v.expressoes, 6) { e -> Linha(e, { aoAbrir(e, Lingua.EN) }) } }
    if (v.sentidos.isNotEmpty()) Parte("Definições em inglês") { ListaQueAbre(v.sentidos, 3) { Definicao(it, aoTocar) } }
    if (v.formas.isNotEmpty()) Parte("Formas") { for ((tipo, formas) in v.formas.groupBy({ it.tipo }, { it.palavra })) Row(Modifier.padding(vertical = 4.dp), Arrangement.spacedBy(12.dp)) {
        Text(tipo, Modifier.weight(0.4f).padding(top = 3.dp), color = Cores.Apagado, style = MaterialTheme.typography.labelMedium)
        Column(Modifier.weight(0.6f)) { for (f in formas.distinct()) { Text(f, style = MaterialTheme.typography.bodyLarge); LinhaDoSom(f) } }
    } }
    if (v.sinonimos.isNotEmpty()) Parte("Parecidas") { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (s in v.sinonimos.take(12)) AssistChip({ aoAbrir(s, Lingua.EN) }, { Text(s, style = MaterialTheme.typography.bodyMedium) }) } }
}

@Composable
private fun VerbeteEmPortugues(v: Verbete, aoAbrir: (String, Lingua) -> Unit) {
    Column {
        Text(v.escrita, style = Letras.Palavra)
        v.procurada?.let { Explicacao("${it.tipo} de ${v.palavra}") }
    }
    Column {
        Text("em inglês", color = Cores.Ingles, style = MaterialTheme.typography.labelMedium)
        ListaQueAbre(v.traducoes, 8) { t -> LinhaEmIngles(t.texto, v.palavra, { aoAbrir(t.texto, Lingua.EN) }, t.classe) }
    }
    Exemplos(v, null)
    if (v.expressoes.isNotEmpty()) Parte("Expressões com ${v.palavra}") { ListaQueAbre(v.expressoes, 6) { e -> Linha(e, { aoAbrir(e, Lingua.PT) }) } }
}

@Composable
private fun Exemplos(v: Verbete, aoTocar: ((Toque) -> Unit)?) {
    val pecas = LocalPecas.current
    val exemplos by produceState(emptyList<Exemplo>(), v) { value = withContext(pecas.fundo) { pecas.cerebro().dicionario.exemplos(v) } }
    if (exemplos.isNotEmpty()) Parte("Exemplos") { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { ListaQueAbre(exemplos, 4) { LinhaDeExemplo(it, aoTocar) } } }
}

@Composable
private fun Definicao(s: Sentido, aoTocar: (Toque) -> Unit) = Column(Modifier.padding(vertical = 6.dp), Arrangement.spacedBy(2.dp)) {
    val marcas = (listOf(s.classe.nome) + s.marcas).filter { it.isNotEmpty() }
    if (marcas.isNotEmpty()) Text(marcas.joinToString(" · "), color = Cores.Apagado, style = MaterialTheme.typography.labelMedium)
    TextoTocavel(s.definicao, MaterialTheme.typography.bodyLarge, { aoTocar(Toque(s.definicao, it, Lingua.EN)) })
    if (s.traducoes.isNotEmpty()) Text(s.traducoes.joinToString(", "), color = Cores.Portugues, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun Parte(titulo: String, conteudo: @Composable ColumnScope.() -> Unit) = Column { TituloDaParte(titulo, Modifier); conteudo() }

/** Mostra os primeiros e deixa o resto atrás de "Ver mais". */
@Composable
private fun <T> ListaQueAbre(lista: List<T>, primeiros: Int, linha: @Composable (T) -> Unit) {
    var aberta by rememberSaveable(lista) { mutableStateOf(false) }
    for (x in if (aberta) lista else lista.take(primeiros)) linha(x)
    if (!aberta && lista.size > primeiros) TextButton({ aberta = true }) { Text("Ver mais ${lista.size - primeiros}") }
}
