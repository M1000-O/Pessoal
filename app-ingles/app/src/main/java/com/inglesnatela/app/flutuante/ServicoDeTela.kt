package com.inglesnatela.app.flutuante

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.Build
import android.provider.Settings
import android.view.Choreographer
import android.view.ContextThemeWrapper
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inglesnatela.app.AtividadePrincipal
import com.inglesnatela.app.R
import com.inglesnatela.app.dados.Ajustes
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.pecas
import com.inglesnatela.app.telas.LocalPecas
import com.inglesnatela.app.telas.LocalPedirMicrofone
import com.inglesnatela.app.telas.PedirMicrofone
import com.inglesnatela.app.telas.Tema
import com.inglesnatela.app.telas.abrir
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Só um serviço de acessibilidade pode ler a tela dos outros apps e desenhar por cima deles.
 * Este lê a tela apenas quando a pessoa toca no botão.
 */
class ServicoDeTela : AccessibilityService() {
    var ligado: BotaoNaTela? = null
        private set

    public override fun onServiceConnected() {
        desligar()
        ligado = BotaoNaTela(this).also { pecas.botaoNaTela = it }
        // O serviço fica ligado o tempo todo; assim quem espera as listas abrirem é o celular, e não a pessoa.
        pecas.aquecer()
    }

    override fun onAccessibilityEvent(evento: AccessibilityEvent) { ligado?.aconteceu(evento) }
    override fun onInterrupt() = Unit

    override fun onConfigurationChanged(nova: Configuration) {
        super.onConfigurationChanged(nova)
        ligado?.telaGirou()
    }

    override fun onUnbind(pedido: Intent?): Boolean {
        desligar()
        return super.onUnbind(pedido)
    }

    override fun onDestroy() {
        desligar()
        super.onDestroy()
    }

    private fun desligar() {
        ligado?.let { if (pecas.botaoNaTela === it) pecas.botaoNaTela = null; it.desligar() }
        ligado = null
    }
}

/** O botão flutuante funcionando: quando ele aparece, o que faz e quando a tradução sai da frente. */
class BotaoNaTela(private val servico: AccessibilityService) {
    private enum class Frente { NADA, BOTAO, TRADUCAO }

    private val pecas = servico.pecas
    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val contexto = ContextThemeWrapper(servico, R.style.Tema)
    private val janelas = servico.getSystemService(WindowManager::class.java)
    private val cadeado = servico.getSystemService(KeyguardManager::class.java)
    private val captura = Captura(servico, pecas.lerImagem)
    private var medidas by mutableStateOf(medidasDaTela(servico, janelas))
    private var frente = Frente.NADA
    private val bloqueado = MutableStateFlow(cadeado.isKeyguardLocked)
    private val pedindoMicrofone = MutableStateFlow(false)
    /** Os tipos de aviso que o Android manda; nenhum enquanto não há tradução na tela, para não gastar bateria. */
    var escutando = 0
        private set

    private val controle: ControleDaTela = ControleDaTela(pecas, escopo, { ColunaDoBotao(medidas.livre, lugarDaBolha(), it, contexto.resources.displayMetrics.density).inteira }) { fotografei ->
        captura.ler(medidas.tela, ::sairDaFrente, fotografei)
    }
    private val camada = JanelaPorCima(contexto, janelas, controle::voltar) { Conteudo() }
    private val bolha = Bolha(contexto, janelas, object : Bolha.AoUsar {
        override fun tocar() = controle.tocouNoBotao()
        override fun segurar() { abrir(servico, PainelEscrever.pedido(servico)) }
        override fun esconder() = this@BotaoNaTela.esconder()
        override fun mudarDeLugar(x: Float, y: Float) = pecas.preferencias.mudar { it.copy(bolhaX = x, bolhaY = y) }
    })

    private val avisos = object : BroadcastReceiver() {
        override fun onReceive(c: Context, aviso: Intent) {
            if (aviso.action != Intent.ACTION_SCREEN_ON && aviso.action != Intent.ACTION_USER_PRESENT) controle.telaMudou()
            when (aviso.action) {
                Intent.ACTION_SCREEN_OFF -> bloqueado.value = true
                Intent.ACTION_SCREEN_ON -> bloqueado.value = cadeado.isKeyguardLocked
                Intent.ACTION_USER_PRESENT -> bloqueado.value = false
            }
        }
    }

    init {
        // O de fechar vem do botão de início e do de apps recentes.
        @Suppress("DEPRECATION")
        val quais = IntentFilter().apply { for (a in listOf(Intent.ACTION_SCREEN_OFF, Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT, Intent.ACTION_CLOSE_SYSTEM_DIALOGS)) addAction(a) }
        ContextCompat.registerReceiver(servico, avisos, quais, ContextCompat.RECEIVER_EXPORTED)
        guardarTela(false)
        camada.por(medidas.semBotoes)
        escopo.launch {
            combine(controle.estado, pecas.preferencias.ajustes, pecas.semBotao, bloqueado, pedindoMicrofone) { estado, ajustes, semBotao, bloqueado, pedindo ->
                val frente = when {
                    estado == Parado -> if (ajustes.botaoVisivel && !semBotao && !bloqueado) Frente.BOTAO else Frente.NADA
                    estado == Fotografando || pedindo -> Frente.NADA
                    else -> Frente.TRADUCAO
                }
                frente to ajustes.botao
            }.distinctUntilChanged().collect { (frente, _) -> porNaFrente(frente) }
        }
    }

    private fun lugarDaBolha(a: Ajustes = pecas.preferencias.ajustes.value) = bolha.lugar(medidas.livre, a.bolhaX, a.bolhaY, a.botao)

    private fun porNaFrente(nova: Frente) {
        frente = nova
        val a = pecas.preferencias.ajustes.value
        if (nova == Frente.BOTAO) bolha.mostrar(medidas.livre, a.bolhaX, a.bolhaY, a.botao) else bolha.sumir()
        camada.mostrar(nova == Frente.TRADUCAO)
        escutar(if (controle.estado.value == Parado) 0 else AVISOS_DOS_APPS)
        guardarTela(controle.estado.value != Parado)
    }

    private fun escutar(tipos: Int) {
        if (tipos == escutando) return
        escutando = tipos
        servico.serviceInfo?.let { servico.serviceInfo = it.apply { eventTypes = tipos } }
    }

    /** O Android guarda uma cópia do que está na tela e a atualiza a cada mudança em qualquer app; só vale o gasto durante a leitura. */
    private fun guardarTela(sim: Boolean) {
        if (Build.VERSION.SDK_INT >= 33 && servico.isCacheEnabled != sim) servico.setCacheEnabled(sim)
    }

    /** O botão não pode sair na foto. Ele some só no próximo quadro que a tela desenhar. */
    private suspend fun sairDaFrente() {
        guardarTela(true)
        bolha.sumir()
        repeat(QUADROS) { suspendCancellableCoroutine { espera -> Choreographer.getInstance().postFrameCallback { espera.resume(Unit) } } }
    }

    @Composable
    private fun Conteudo() = CompositionLocalProvider(LocalPecas provides pecas, LocalPedirMicrofone provides PedirMicrofone(::pedirMicrofone)) {
        val ajustes by pecas.preferencias.ajustes.collectAsStateWithLifecycle()
        Tema {
            CamadaDeTraducao(
                controle, medidas.livre, lugarDaBolha(ajustes), ::abrirNoDicionario,
                // As posições contam a partir do canto da tela, e a janela pode começar depois dos botões do Android.
                Modifier.layout { peca, limites ->
                    val p = peca.measure(Constraints.fixed(medidas.tela.largura, medidas.tela.altura))
                    layout(limites.maxWidth, limites.maxHeight) { p.place(-medidas.semBotoes.esquerda, -medidas.semBotoes.topo) }
                },
            )
        }
    }

    /** Chamado do painel rápido: fecha o painel e traduz o que estava embaixo dele. */
    fun traduzirPorBaixoDoPainel() {
        if (Build.VERSION.SDK_INT >= 31) servico.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
        else @Suppress("DEPRECATION") servico.sendBroadcast(Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS))
        escopo.launch {
            delay(PAINEL_FECHANDO)
            controle.comecar()
        }
    }

    fun abrirNoDicionario(palavra: String, lingua: Lingua) {
        controle.fechar()
        abrir(servico, AtividadePrincipal.naPalavra(servico, palavra, lingua))
    }

    fun pedirMicrofone(depois: () -> Unit) {
        if (pecas.ouvinte.temPermissao) return depois()
        pedindoMicrofone.value = true
        AtividadeDoMicrofone.pedir(servico) { pedindoMicrofone.value = false; depois() }
    }

    fun esconder() {
        pecas.preferencias.mudar { it.copy(botaoVisivel = false) }
        Toast.makeText(servico, "Botão escondido. Para trazer de volta, abra o Inglês na Tela em Ajustes.", Toast.LENGTH_LONG).show()
    }

    fun aconteceu(e: AccessibilityEvent) {
        if (pedindoMicrofone.value) return
        when (e.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> if (outraTela(e)) controle.telaMudou()
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> if (e.packageName?.toString() != servico.packageName) controle.rolou()
            AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED -> if ((e.parcelableData as? Notification)?.category in CHAMADOS) controle.telaMudou()
        }
    }

    /** O app que foi lido, o nosso cartão, o teclado e o volume não contam como outra tela. */
    private fun outraTela(e: AccessibilityEvent): Boolean {
        val lidos = (controle.estado.value as? Mostrando)?.leitura?.apps ?: return false
        val app = e.packageName?.toString() ?: return false
        val teclado = Settings.Secure.getString(servico.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')
        return app != servico.packageName && app !in lidos && app != teclado && e.className?.contains("volume", ignoreCase = true) != true
    }

    fun telaGirou() {
        val novas = medidasDaTela(servico, janelas)
        if (novas == medidas) return
        controle.telaMudou()
        medidas = novas
        camada.por(novas.semBotoes)
        porNaFrente(frente)
    }

    fun desligar() {
        servico.unregisterReceiver(avisos)
        controle.fechar()
        escopo.cancel()
        bolha.tirar()
        camada.tirar()
    }

    private companion object {
        const val QUADROS = 3
        const val PAINEL_FECHANDO = 600L
        const val AVISOS_DOS_APPS = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_VIEW_SCROLLED or AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED
        /** O que não pode ficar escondido embaixo da tradução. */
        val CHAMADOS = setOf(Notification.CATEGORY_CALL, Notification.CATEGORY_ALARM)
    }
}
