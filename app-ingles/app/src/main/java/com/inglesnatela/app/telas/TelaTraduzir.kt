package com.inglesnatela.app.telas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.inglesnatela.app.Pecas
import com.inglesnatela.app.R
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.voz.ErroDeFala
import com.inglesnatela.app.voz.EventoDeFala
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** O que está na tela Traduzir. Fica fora dela para não se perder quando o celular gira. [senao] é a língua de um texto que não dá pista nenhuma. */
@Stable
class ModeloDeTraducao(private val pecas: Pecas, private val escopo: CoroutineScope, private val senao: Lingua = Lingua.EN) {
    var texto by mutableStateOf("")
        private set
    var de by mutableStateOf(Lingua.EN)
        private set
    var frase: FraseTraduzida? by mutableStateOf(null)
        private set
    var traduzindo by mutableStateOf(false)
        private set
    /** A língua que a pessoa está falando agora no microfone. */
    var ouvindo: Lingua? by mutableStateOf(null)
        private set
    var erroDeFala: ErroDeFala? by mutableStateOf(null)
        private set
    /** Nula enquanto o app descobre a língua sozinho. */
    private var escolhida: Lingua? = null
    private var tarefa: Job? = null
    private var escuta: Job? = null

    /** [espera] dá tempo de a pessoa digitar a próxima letra, em milésimos de segundo. */
    fun escrever(novo: String, lingua: Lingua? = null, espera: Long = if (lingua == null) 300 else 0) {
        texto = novo
        erroDeFala = null
        if (novo.isBlank() || lingua != null) escolhida = lingua
        traduzir(espera)
    }

    /** A tradução do que está escrito agora; espera por ela se a pessoa acabou de mexer no texto. */
    suspend fun terminada(): FraseTraduzida {
        if (emDia() == null) traduzir(0)
        return snapshotFlow(::emDia).filterNotNull().first()
    }

    private fun emDia() = frase?.takeIf { !traduzindo && it.recebida == texto.trim() }

    fun inverter() {
        de = de.oposta
        escolhida = de
        traduzir(0)
    }

    private fun traduzir(espera: Long) {
        tarefa?.cancel()
        val pedido = texto
        if (pedido.isBlank()) {
            frase = null
            traduzindo = false
            return
        }
        tarefa = escopo.launch {
            delay(espera)
            traduzindo = true
            val cerebro = pecas.cerebro()
            val lingua = escolhida ?: withContext(pecas.fundo) { cerebro.detector.entreInglesEPortugues(pedido, senao) }
            de = lingua
            frase = withContext(pecas.fundo) {
                cerebro.tradutor.inteiro(pedido, lingua, continuar = { isActive }) { parcial -> escopo.launch { if (isActive && texto == pedido && traduzindo) frase = parcial.emFrase() } }.emFrase()
            }
            traduzindo = false
        }
    }

    /** Escreve o que a pessoa fala. */
    fun ouvir(lingua: Lingua) {
        pararDeOuvir()
        pecas.leitor.parar()
        erroDeFala = null
        ouvindo = lingua
        escuta = escopo.launch {
            pecas.ouvinte.ouvir(lingua, pecas.preferencias.ajustes.value.sotaque).collect { evento ->
                when (evento) {
                    EventoDeFala.Pronto -> Unit
                    is EventoDeFala.Parcial -> texto = evento.texto
                    is EventoDeFala.Ouvido -> escrever(evento.hipoteses.first(), lingua)
                    is EventoDeFala.Erro -> erroDeFala = evento.motivo
                }
            }
            ouvindo = null
        }
    }

    fun pararDeOuvir() {
        escuta?.cancel()
        ouvindo = null
    }
}

@Composable
fun TelaTraduzir(modelo: ModeloDeTraducao, aoTocar: (Toque) -> Unit, modifier: Modifier = Modifier) = Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
    BarraDaDirecao(modelo.de, modelo::inverter)
    CaixaDeTexto(modelo)
    modelo.erroDeFala?.let { Text(it.aviso, Modifier.padding(top = 10.dp), color = Cores.Erro, style = MaterialTheme.typography.bodyMedium) }
    val frase = modelo.frase
    Box(Modifier.fillMaxWidth().heightIn(min = 16.dp), Alignment.Center) {
        if (modelo.traduzindo) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Cores.Portugues, trackColor = Cores.Superficie)
    }
    if (frase != null) Caixa(Modifier.padding(bottom = 24.dp)) { CartaoDeFrase(frase, aoTocar, inglesPrimeiro = frase.de == Lingua.PT) }
    else if (!modelo.traduzindo) Explicacao("O app percebe sozinho se o texto está em inglês ou em português. No resultado, toque em qualquer palavra para ver o que ela quer dizer.", Modifier.padding(top = 4.dp))
}

@Composable
private fun BarraDaDirecao(de: Lingua, aoInverter: () -> Unit) = Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
    Text("${de.nome} → ${de.oposta.nome}", style = MaterialTheme.typography.titleLarge)
    BotaoDesenho(R.drawable.ic_trocar, "Inverter o sentido da tradução", aoInverter, cor = Cores.Apagado)
}

@Composable
private fun CaixaDeTexto(modelo: ModeloDeTraducao) {
    val contexto = LocalContext.current
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = Cores.Elevada, contentColor = Cores.Texto) {
        Column {
            CampoDeTexto(
                modelo.texto, { modelo.escrever(it) }, "Digite ou cole um texto", Modifier.fillMaxWidth().semantics { contentDescription = "Texto para traduzir" },
                estilo = if (modelo.texto.length > 120) MaterialTheme.typography.bodyLarge else Letras.Portugues, linhas = 3..7, teclado = KeyboardOptions(KeyboardCapitalization.Sentences), fundo = Cores.Elevada,
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Microfone(modelo)
                if (modelo.ouvindo != null) Text("Ouvindo em ${modelo.ouvindo!!.nome}…", color = Cores.Som, style = MaterialTheme.typography.labelLarge)
                Box(Modifier.weight(1f))
                if (modelo.texto.isEmpty()) BotaoDesenho(R.drawable.ic_colar, "Colar", { colado(contexto).takeIf { it.isNotBlank() }?.let { modelo.escrever(it.trim()) } })
                else BotaoDesenho(R.drawable.ic_fechar, "Limpar", { modelo.escrever("") })
            }
        }
    }
}

@Composable
private fun Microfone(modelo: ModeloDeTraducao) {
    val pecas = LocalPecas.current
    val pedir = LocalPedirMicrofone.current
    var escolhendo by remember { mutableStateOf(false) }
    if (!pecas.ouvinte.disponivel) return
    Box {
        val ouvindo = modelo.ouvindo != null
        BotaoDesenho(if (ouvindo) R.drawable.ic_parar else R.drawable.ic_falar, if (ouvindo) "Parar de ouvir" else "Falar", { if (ouvindo) modelo.pararDeOuvir() else escolhendo = true }, cor = if (ouvindo) Cores.Erro else Cores.Som)
        DropdownMenu(escolhendo, { escolhendo = false }, containerColor = Cores.Elevada) {
            for (lingua in listOf(Lingua.EN, Lingua.PT)) DropdownMenuItem({ ComLetraDoApp { Text("Vou falar em ${lingua.nome}") } }, {
                escolhendo = false
                pedir.pedir { modelo.ouvir(lingua) }
            })
        }
    }
}
