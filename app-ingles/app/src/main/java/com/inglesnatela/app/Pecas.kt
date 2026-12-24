package com.inglesnatela.app

import android.content.Context
import com.inglesnatela.app.dados.Banco
import com.inglesnatela.app.dados.Preferencias
import com.inglesnatela.app.flutuante.BotaoNaTela
import com.inglesnatela.app.flutuante.LeitorDeImagem
import com.inglesnatela.app.flutuante.LerImagem
import com.inglesnatela.app.motor.MotorComDescanso
import com.inglesnatela.app.motor.MotorFirefox
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.dicionario.Dicionario
import com.inglesnatela.app.nucleo.dicionario.SentidoNaFrase
import com.inglesnatela.app.nucleo.idioma.DetectorDeIdioma
import com.inglesnatela.app.nucleo.idioma.Frequencias
import com.inglesnatela.app.nucleo.pronuncia.Sotaque
import com.inglesnatela.app.nucleo.pronuncia.somDaFrase
import com.inglesnatela.app.nucleo.tabelas.ArquivoDeTabelas
import com.inglesnatela.app.nucleo.traducao.Camadas
import com.inglesnatela.app.nucleo.traducao.Motor
import com.inglesnatela.app.nucleo.traducao.Tradutor
import com.inglesnatela.app.nucleo.treino.Novidades
import com.inglesnatela.app.voz.Leitor
import com.inglesnatela.app.voz.Ouvinte
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.nio.channels.Channels
import java.nio.channels.FileChannel

/** O que sabe inglês: tradutor, dicionário e listas. */
class Cerebro(val camadas: Camadas, private val motor: Motor, val dicionario: Dicionario, val detector: DetectorDeIdioma) {
    val tradutor = Tradutor(motor, camadas, dicionario)
    val sentido = SentidoNaFrase(dicionario, camadas, motor)
    val novidades by lazy { Novidades(dicionario, expressoes) }
    val expressoes by lazy { camadas.expressoes.getValue(Lingua.EN).paraEstudar }

    /** Deixa o tradutor pronto antes de ele ser preciso; abrir demora cerca de um segundo. */
    fun preparar(de: Lingua) = motor.preparar(de)

    /** A pronúncia de uma palavra ou frase em inglês, escrita com letras que um brasileiro lê. */
    fun som(ingles: String, sotaque: Sotaque): String = somDaFrase(ingles, sotaque) { dicionario.ipa(it, sotaque) }
}

/** Tudo o que as telas e o botão flutuante dividem. O cérebro demora a abrir e só abre quando alguém precisa. */
class Pecas(val contexto: Context, val fundo: CoroutineDispatcher = Dispatchers.Default, val lerImagem: LerImagem = LeitorDeImagem(), private val montar: (Context) -> Cerebro = ::montarCerebro) {
    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val preferencias = Preferencias(contexto)
    val banco by lazy { Banco(contexto) }
    val ouvinte by lazy { Ouvinte(contexto) }
    val leitor by lazy {
        Leitor(contexto).also { leitor ->
            escopo.launch { preferencias.ajustes.collect { leitor.sotaque = it.sotaque; leitor.velocidade = it.velocidade } }
        }
    }
    /** Verdade quando o app está na frente em uma tela onde o botão flutuante só atrapalharia. */
    val semBotao = MutableStateFlow(false)
    /** O botão flutuante, enquanto o serviço dele está ligado. */
    var botaoNaTela: BotaoNaTela? = null
    private val obra = escopo.async(fundo, CoroutineStart.LAZY) { montar(contexto) }

    suspend fun cerebro(): Cerebro = obra.await()

    /** Abre o cérebro sem esperar por ele. */
    fun aquecer() {
        obra.start()
    }
}

val Context.pecas: Pecas get() = (applicationContext as Aplicativo).pecas

fun montarCerebro(contexto: Context): Cerebro {
    val arquivos = contexto.assets
    fun texto(nome: String) = arquivos.open(nome).bufferedReader().use { it.readText() }
    /** Copia o arquivo para a memória; assim ele pode ir comprimido dentro do app. */
    fun inteiro(nome: String): ByteBuffer = arquivos.open(nome).use { entrada ->
        val saida = ByteBuffer.allocateDirect(entrada.available())
        val canal = Channels.newChannel(entrada)
        while (saida.hasRemaining()) if (canal.read(saida) < 0) break
        saida.apply { flip() }
    }
    /** Lê direto de dentro do app, sem ocupar a memória; exige que o arquivo não esteja comprimido. */
    fun mapeado(nome: String): ByteBuffer = arquivos.openFd(nome).use { f -> f.createInputStream().channel.use { it.map(FileChannel.MapMode.READ_ONLY, f.startOffset, f.length) } }

    System.loadLibrary("ingles")
    val fios = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)
    return Cerebro(
        camadas = Camadas(::texto),
        motor = MotorComDescanso(MotorFirefox(fios) { inteiro("modelos/$it") }),
        dicionario = Dicionario(ArquivoDeTabelas(mapeado("dicionario.bin-direto"))),
        detector = DetectorDeIdioma(Frequencias(inteiro("frequencias.bin"))),
    )
}
