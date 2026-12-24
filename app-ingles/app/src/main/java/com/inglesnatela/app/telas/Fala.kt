package com.inglesnatela.app.telas

import android.Manifest
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.inglesnatela.app.Pecas
import com.inglesnatela.app.R
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.pronuncia.Dica
import com.inglesnatela.app.nucleo.pronuncia.PalavraFalada
import com.inglesnatela.app.nucleo.pronuncia.compararFala
import com.inglesnatela.app.nucleo.pronuncia.dicasDeSom
import com.inglesnatela.app.pecas
import com.inglesnatela.app.voz.ErroDeFala
import com.inglesnatela.app.voz.EstadoDaVoz
import com.inglesnatela.app.voz.EventoDeFala
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Quem sabe pedir a permissão do microfone; dentro do app e por cima dos outros o jeito é diferente. */
fun interface PedirMicrofone {
    fun pedir(depois: () -> Unit)
}

val LocalPedirMicrofone = staticCompositionLocalOf { PedirMicrofone { it() } }

/** Pede de dentro de uma [atividade]; tem que ser criado junto com ela. */
class MicrofoneDaAtividade(private val atividade: ComponentActivity) : PedirMicrofone {
    private var depois: (() -> Unit)? = null
    private val permissao = atividade.registerForActivityResult(ActivityResultContracts.RequestPermission()) { depois.also { depois = null }?.invoke() }

    override fun pedir(depois: () -> Unit) {
        if (atividade.pecas.ouvinte.temPermissao) return depois()
        this.depois = depois
        permissao.launch(Manifest.permission.RECORD_AUDIO)
    }
}

/** A pessoa lê [texto] em voz alta e o app marca as palavras que saíram certas. */
@Stable
class PraticaDeFala(val texto: String, private val pecas: Pecas, private val escopo: CoroutineScope, private val microfone: PedirMicrofone) {
    val disponivel = pecas.ouvinte.disponivel
    var ouvindo by mutableStateOf(false)
        private set
    /** O que o aparelho está entendendo enquanto a pessoa ainda fala. */
    var parcial by mutableStateOf("")
        private set
    var erro: ErroDeFala? by mutableStateOf(null)
        private set
    var palavras: List<PalavraFalada>? by mutableStateOf(null)
        private set
    private var escuta: Job? = null

    /** Quanto do texto saiu certo, de 0 a 1. */
    val acerto: Float? get() = palavras?.let { p -> if (p.isEmpty()) 0f else p.count { it.certa }.toFloat() / p.size }

    /** As palavras já conferidas, pintadas no lugar em que estão no texto. */
    val cores: List<Pair<IntRange, Color>> get() {
        var de = 0
        return palavras.orEmpty().mapNotNull { p ->
            val i = texto.indexOf(p.texto, de).takeIf { it >= 0 } ?: return@mapNotNull null
            de = i + p.texto.length
            (i until de) to if (p.certa) Cores.Certo else Cores.Erro
        }
    }

    fun alternar() = if (ouvindo) parar() else if (pecas.ouvinte.temPermissao) ouvir() else microfone.pedir { if (pecas.ouvinte.temPermissao) ouvir() else erro = ErroDeFala.SEM_PERMISSAO }

    fun parar() {
        escuta?.cancel()
        ouvindo = false
        parcial = ""
    }

    private fun ouvir() {
        // A voz do app não pode entrar no microfone.
        pecas.leitor.parar()
        palavras = null
        erro = null
        parcial = ""
        ouvindo = true
        escuta = escopo.launch {
            val sotaque = pecas.preferencias.ajustes.value.sotaque
            val dicionario = pecas.cerebro().dicionario
            pecas.ouvinte.ouvir(Lingua.EN, sotaque).collect { evento ->
                when (evento) {
                    EventoDeFala.Pronto -> Unit
                    is EventoDeFala.Parcial -> parcial = evento.texto
                    is EventoDeFala.Erro -> erro = evento.motivo
                    is EventoDeFala.Ouvido -> palavras = withContext(pecas.fundo) { compararFala(texto, evento.hipoteses) { dicionario.ipa(it, sotaque) } }
                }
            }
            ouvindo = false
            parcial = ""
        }
    }
}

@Composable
fun rememberPraticaDeFala(texto: String): PraticaDeFala {
    val pecas = LocalPecas.current
    val microfone = LocalPedirMicrofone.current
    val escopo = rememberCoroutineScope()
    val pratica = remember(texto) { PraticaDeFala(texto, pecas, escopo, microfone) }
    DisposableEffect(pratica) { onDispose(pratica::parar) }
    return pratica
}

/** O que o app ouviu, quanto saiu certo e como melhorar as palavras que faltaram. */
@Composable
fun ResultadoDaFala(pratica: PraticaDeFala, modifier: Modifier = Modifier) {
    val pecas = LocalPecas.current
    val palavras = pratica.palavras
    val erro = pratica.erro
    if (!pratica.ouvindo && palavras == null && erro == null) return
    Column(modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(6.dp)) {
        when {
            pratica.ouvindo -> Text(pratica.parcial.ifEmpty { "Pode falar. Leia em voz alta." }, color = if (pratica.parcial.isEmpty()) Cores.Apagado else Cores.Texto, style = MaterialTheme.typography.bodyLarge)
            erro != null -> Text(erro.aviso, color = Cores.Erro, style = MaterialTheme.typography.bodyMedium)
            palavras != null -> {
                val certas = palavras.count { it.certa }
                Text(
                    if (certas == palavras.size) "Tudo certo. Boa pronúncia!" else "$certas de ${palavras.size} palavras certas",
                    color = if (certas == palavras.size) Cores.Certo else Cores.Texto, style = MaterialTheme.typography.titleMedium,
                )
                for (p in palavras.filter { !it.certa }.distinctBy { it.texto.lowercase() }.take(4)) PalavraParaMelhorar(p, pecas)
            }
        }
    }
}

@Composable
private fun PalavraParaMelhorar(p: PalavraFalada, pecas: Pecas) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    BotaoDesenho(R.drawable.ic_devagar, "Ouvir ${p.texto} devagar", { pecas.leitor.falar(p.texto, Lingua.EN, devagar = true) }, cor = Cores.Ingles, fundo = Cores.Elevada)
    Column(Modifier.weight(1f)) {
        Text(p.texto, style = MaterialTheme.typography.titleMedium)
        LinhaDoSom(p.texto)
        Explicacao(p.ouvida?.let { "Ouvi “$it”." } ?: "Não ouvi esta palavra.")
        val dica by produceState<Dica?>(null, p.texto) { value = withContext(pecas.fundo) { dicas(pecas, p.texto).firstOrNull() } }
        dica?.let { Explicacao("${it.titulo}: ${it.texto}") }
    }
}

suspend fun dicas(pecas: Pecas, palavra: String): List<Dica> {
    val sotaque = pecas.preferencias.ajustes.value.sotaque
    return pecas.cerebro().dicionario.ipa(palavra, sotaque)?.let { dicasDeSom(palavra, it, sotaque) }.orEmpty()
}

/** Aviso com o caminho para instalar a voz em inglês. */
@Composable
fun FaltaVoz(estado: EstadoDaVoz) {
    val contexto = LocalContext.current
    val semMotor = estado == EstadoDaVoz.SEM_MOTOR
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Explicacao(if (semMotor) "Este celular não tem leitor de texto. Instale o app Serviços de Fala do Google." else "Falta a voz em inglês neste celular.", Modifier.weight(1f))
        TextButton({ if (semMotor) abrirLoja(contexto, "com.google.android.tts") else instalarVoz(contexto) }) { Text(if (semMotor) "Abrir a loja" else "Baixar voz") }
    }
}

fun instalarVoz(contexto: Context) {
    if (!abrir(contexto, Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))) abrir(contexto, Intent("com.android.settings.TTS_SETTINGS"))
}
