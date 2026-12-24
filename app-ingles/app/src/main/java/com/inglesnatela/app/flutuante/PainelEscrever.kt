package com.inglesnatela.app.flutuante

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.inglesnatela.app.AtividadePrincipal
import com.inglesnatela.app.Pecas
import com.inglesnatela.app.R
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.texto.TipoDeToken
import com.inglesnatela.app.nucleo.texto.tokenizar
import com.inglesnatela.app.pecas
import com.inglesnatela.app.telas.BotaoCurto
import com.inglesnatela.app.telas.BotaoPequeno
import com.inglesnatela.app.telas.Cores
import com.inglesnatela.app.telas.LocalPecas
import com.inglesnatela.app.telas.LocalPedirMicrofone
import com.inglesnatela.app.telas.MicrofoneDaAtividade
import com.inglesnatela.app.telas.ModeloDeTraducao
import com.inglesnatela.app.telas.Tema
import com.inglesnatela.app.telas.Toque
import com.inglesnatela.app.telas.copiar
import com.inglesnatela.app.telas.nome
import com.inglesnatela.app.telas.rememberPraticaDeFala
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * O painel que sobe por cima do app em que a pessoa está. Serve para escrever em inglês e para mostrar a
 * tradução de um texto que ela selecionou ou compartilhou.
 */
class PainelEscrever : ComponentActivity() {
    class Guardado(app: Application, recebido: String?) : AndroidViewModel(app) {
        val modelo = ModeloDoPainel(app.pecas, viewModelScope, recebido)
    }

    private val guardado by viewModels<Guardado> { viewModelFactory { initializer { Guardado(application, recebido()) } } }
    private val microfone = MicrofoneDaAtividade(this)

    private fun recebido(): String? = when (intent.action) {
        Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
        Intent.ACTION_SEND -> intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
        else -> null
    }?.toString()?.trim()?.takeIf { it.isNotEmpty() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val barras = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(barras, barras)
        // Só dá para trocar um texto que está sendo escrito.
        val podeTrocar = intent.action == Intent.ACTION_PROCESS_TEXT && !intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)
        setContent {
            CompositionLocalProvider(LocalPecas provides pecas, LocalPedirMicrofone provides microfone) {
                LifecycleResumeEffect(Unit) {
                    pecas.semBotao.value = true
                    onPauseOrDispose { pecas.semBotao.value = false }
                }
                Tema { Painel(guardado.modelo, ::finish, if (podeTrocar) ::trocar else null) }
            }
        }
    }

    private fun trocar(texto: String) {
        setResult(Activity.RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, texto))
        finish()
    }

    companion object {
        /** Abre o painel vazio, para escrever. */
        fun pedido(contexto: Context) = Intent(contexto, PainelEscrever::class.java)
    }
}

/** [recebido] é o texto que veio de outro app; sem ele o painel tem uma caixa para escrever. */
@Stable
class ModeloDoPainel(pecas: Pecas, escopo: CoroutineScope, val recebido: String?) {
    val traducao = ModeloDeTraducao(pecas, escopo, senao = if (recebido == null) Lingua.PT else Lingua.EN)
    /** A palavra que está aberta no lugar da frase. */
    var toque: Toque? by mutableStateOf(null)
    /** Uma palavra sozinha não tem frase para onde voltar. */
    val soPalavra = recebido != null && tokenizar(recebido).filter { it.tipo != TipoDeToken.OUTRO }.let { it.size == 1 && it[0].tipo == TipoDeToken.PALAVRA }

    init {
        if (soPalavra) escopo.launch {
            val lingua = withContext(pecas.fundo) { pecas.cerebro().detector.entreInglesEPortugues(recebido!!, senao = Lingua.EN) }
            toque = Toque(recebido!!, tokenizar(recebido).first { it.tipo == TipoDeToken.PALAVRA }.inicio, lingua)
        } else if (recebido != null) traducao.escrever(recebido, espera = 0)
    }
}

@Composable
private fun Painel(modelo: ModeloDoPainel, aoFechar: () -> Unit, aoTrocar: ((String) -> Unit)?) = BoxWithConstraints(Modifier.fillMaxSize()) {
    // Escurece pouco: quem responde a uma mensagem quer continuar lendo a mensagem.
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)).clickable(remember { MutableInteractionSource() }, null, onClick = aoFechar).clearAndSetSemantics { })
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(6.dp), Alignment.BottomCenter) {
        val nome = if (modelo.recebido == null) "Escrever em inglês" else "Tradução"
        Surface(
            Modifier.widthIn(max = 440.dp).fillMaxWidth().heightIn(max = this@BoxWithConstraints.maxHeight * 0.55f).testTag("painel").semantics { paneTitle = nome },
            shape = RoundedCornerShape(16.dp), color = Cores.Superficie, contentColor = Cores.Texto, border = BorderStroke(1.dp, Cores.Linha), shadowElevation = 8.dp,
        ) {
            val toque = modelo.toque
            BackHandler(toque != null && !modelo.soPalavra) { modelo.toque = null }
            key(toque) { if (toque != null) Palavra(modelo, toque, aoFechar) else Frase(modelo, aoFechar, aoTrocar) }
        }
    }
}

/** O mesmo recuo do cartão que abre em cima da tela traduzida. */
private val RECUO = PaddingValues(start = 14.dp, end = 4.dp, top = 3.dp, bottom = 3.dp)

@Composable
private fun Palavra(modelo: ModeloDoPainel, toque: Toque, aoFechar: () -> Unit) = Box(Modifier.verticalScroll(rememberScrollState()).padding(RECUO)) {
    val contexto = LocalContext.current
    var tudo by rememberSaveable { mutableStateOf(false) }
    PalavraCurta(toque, tudo, { palavra, lingua -> contexto.startActivity(AtividadePrincipal.naPalavra(contexto, palavra, lingua).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }, canto = {
        if (!modelo.soPalavra) BotaoPequeno(R.drawable.ic_voltar, "Voltar para a frase", { modelo.toque = null })
        BotaoPequeno(R.drawable.ic_fechar, "Fechar", aoFechar)
    }) { BotaoMais(tudo, "mais") { tudo = !tudo } }
}

@Composable
private fun Frase(modelo: ModeloDoPainel, aoFechar: () -> Unit, aoTrocar: ((String) -> Unit)?) = Column(Modifier.padding(RECUO)) {
    val traducao = modelo.traducao
    val frase = traducao.frase
    val escrevendo = modelo.recebido == null
    val pratica = rememberPraticaDeFala(frase?.en.orEmpty())
    var tudo by rememberSaveable { mutableStateOf(false) }
    val fechar: @Composable () -> Unit = { BotaoPequeno(R.drawable.ic_fechar, "Fechar", aoFechar) }
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        if (escrevendo) Escrita(traducao, fechar)
        traducao.erroDeFala?.let { Text(it.aviso, Modifier.padding(end = 8.dp, bottom = 6.dp), color = Cores.Erro, style = MaterialTheme.typography.bodyMedium) }
        if (traducao.traduzindo || (escrevendo && frase != null)) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(4.dp).padding(end = 10.dp), Alignment.Center) {
                if (traducao.traduzindo) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Cores.Portugues, trackColor = Cores.Elevada) else HorizontalDivider(color = Cores.Linha)
            }
            if (!escrevendo && frase == null) fechar()
        }
        if (frase != null) {
            // O que a pessoa acabou de escrever em português já está na caixa.
            TextoDaFrase(frase, tudo, { modelo.toque = it }, pratica, comPortugues = !escrevendo || frase.de == Lingua.EN, canto = if (escrevendo) ({}) else fechar)
            if (tudo) RestoDaFrase(frase) { modelo.toque = it }
        }
    }
    // Fora da parte que rola, porque com o teclado aberto sobra pouca altura.
    if (frase != null) AcoesDaFrase(frase, pratica, "escrever", Modifier.padding(end = 6.dp)) {
        BotaoMais(frase, tudo) { tudo = !tudo }
        Levar(traducao, aoFechar, aoTrocar)
    }
}

/** Uma linha para escrever ou falar em português; cresce até quatro. */
@Suppress("DEPRECATION") // O campo novo guarda o texto dentro dele, e aqui a voz também escreve no texto.
@Composable
private fun Escrita(traducao: ModeloDeTraducao, fechar: @Composable () -> Unit) = Row(Modifier.fillMaxWidth()) {
    val microfone = LocalPedirMicrofone.current
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { foco.requestFocus() }
    val estilo = MaterialTheme.typography.bodyLarge.copy(color = Cores.Texto)
    val ouvindo = traducao.ouvindo != null
    BasicTextField(
        traducao.texto, { traducao.escrever(it) }, Modifier.weight(1f).focusRequester(foco).padding(vertical = 7.dp).semantics { contentDescription = "Texto para traduzir" },
        textStyle = estilo, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences), maxLines = 4, cursorBrush = SolidColor(Cores.Portugues),
    ) { campo ->
        Box {
            if (traducao.texto.isEmpty()) Text(if (ouvindo) "Ouvindo…" else "Escreva em português", color = if (ouvindo) Cores.Som else Cores.Apagado, style = estilo)
            campo()
        }
    }
    if (LocalPecas.current.ouvinte.disponivel) BotaoPequeno(
        if (ouvindo) R.drawable.ic_parar else R.drawable.ic_falar, if (ouvindo) "Parar de ouvir" else "Falar em português",
        { if (ouvindo) traducao.pararDeOuvir() else microfone.pedir { traducao.ouvir(Lingua.PT) } }, cor = if (ouvindo) Cores.Erro else Cores.Som,
    )
    fechar()
}

/** O passo que falta: levar a tradução para o app de onde a pessoa veio. */
@Composable
private fun Levar(traducao: ModeloDeTraducao, aoFechar: () -> Unit, aoTrocar: ((String) -> Unit)?) {
    val contexto = LocalContext.current
    val escopo = rememberCoroutineScope()
    val lingua = traducao.de.oposta.nome
    val levar: () -> Unit = {
        escopo.launch {
            val texto = traducao.terminada().traduzida
            if (aoTrocar != null) aoTrocar(texto) else { copiar(contexto, texto); aoFechar() }
        }
    }
    if (aoTrocar != null) BotaoCurto("Trocar", "Trocar pelo $lingua", levar, R.drawable.ic_trocar) else BotaoCurto("Copiar", "Copiar o $lingua", levar, R.drawable.ic_copiar)
}
