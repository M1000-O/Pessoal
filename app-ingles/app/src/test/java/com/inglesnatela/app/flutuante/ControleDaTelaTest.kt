package com.inglesnatela.app.flutuante

import com.inglesnatela.app.Aplicativo
import com.inglesnatela.app.Cerebro
import com.inglesnatela.app.Pecas
import com.inglesnatela.app.PecasDeTeste
import com.inglesnatela.app.dados.ModoDoBotao
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.traducao.Motor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class ControleDaTelaTest {
    private lateinit var pecas: Pecas
    private val escopo = CoroutineScope(Dispatchers.Unconfined + Job())
    private val tela = Area(0, 0, 1000, 2000)
    private var leituras = 0

    @Before fun montar() { pecas = PecasDeTeste.montar() }
    @After fun parar() { escopo.coroutineContext[Job]!!.cancel() }

    /** Um texto de uma linha com cada palavra no seu lugar, 20 pontos por letra. */
    private fun texto(texto: String, y: Int, x: Int = 40): TextoNaTela {
        var ate = x
        var posicao = 0
        val pedacos = texto.split(" ").map { p -> PedacoLido(p, Area(ate, y, ate + p.length * 20, y + 40), 0, posicao).also { ate += (p.length + 1) * 20; posicao += p.length + 1 } }
        return TextoNaTela(texto, pedacos.map { it.area }.reduce(Area::com), OrigemDoTexto.APP, pedacos, espaco = Area(0, y - 10, 1000, y + 50), letra = 36f)
    }

    private fun controle(vararg textos: TextoNaTela) = ControleDaTela(pecas, escopo) { fotografei -> leituras++; fotografei(); Leitura(tela, textos.toList()) }
    private val ControleDaTela.mostrando get() = estado.value as Mostrando
    private val ControleDaTela.traduzidos get() = mostrando.caixas.map { it.traducao.traduzido }

    private val chegou = texto("The driver arrived late.", 100)
    private val carga = texto("The load is ready for pickup.", 300)
    private val portugues = texto("O caminhão está na estrada.", 500)

    @Test fun `um toque traduz o ingles da tela`() {
        val c = controle(chegou, texto("Netflix", 200), carga, portugues)
        assertEquals(Parado, c.estado.value)
        c.tocouNoBotao()
        assertEquals(listOf("O motorista chegou tarde.", "A carga está pronta para a retirada."), c.traduzidos)
        assertEquals(Lingua.EN, c.mostrando.de)
        assertFalse(c.mostrando.traduzindo)
        assertTrue("a tradução fica em cima do original", c.mostrando.caixas[0].encaixe.area.cobre(chegou.area) > 0.95f)
    }

    @Test fun `nada aparece enquanto a foto e tirada`() {
        val foto = CompletableDeferred<Unit>()
        val resto = CompletableDeferred<Unit>()
        val c = ControleDaTela(pecas, escopo) { fotografei -> foto.await(); fotografei(); resto.await(); Leitura(tela, listOf(chegou)) }
        c.tocouNoBotao()
        assertEquals(Fotografando, c.estado.value)
        foto.complete(Unit)
        assertEquals(Lendo, c.estado.value)
        resto.complete(Unit)
        assertEquals(1, c.mostrando.caixas.size)
    }

    @Test fun `as traducoes nunca ficam uma em cima da outra`() {
        // As duas crescem para o mesmo vão no meio da linha.
        val c = controle(texto("Turned down", 100), texto("Broken down truck", 100, x = 330), texto("It broke down again", 160))
        c.tocouNoBotao()
        val caixas = c.mostrando.caixas.map { it.encaixe.area }
        for (i in caixas.indices) for (j in 0 until i) assertEquals("${caixas[i]} e ${caixas[j]}", 0L, caixas[i].cruzada(caixas[j]).tamanho)
    }

    @Test fun `a traducao nao cresce para baixo dos botoes`() {
        // "Dirija com segurança neste inverno" é bem mais comprido que o original.
        val titulo = texto("Drive safely this winter.", 100)
        fun direita(coluna: Area?): Int {
            val c = ControleDaTela(pecas, escopo, { coluna }) { fotografei -> fotografei(); Leitura(tela, listOf(titulo)) }
            c.tocouNoBotao()
            return c.mostrando.caixas.single().encaixe.area.direita
        }
        val solta = direita(null)
        assertTrue("sem botões por perto ela cresce: $solta", solta > titulo.area.direita + 40)
        val coluna = Area(solta - 30, 60, solta + 70, 400)
        assertTrue("para antes da coluna", direita(coluna) < coluna.esquerda)
        assertEquals("a coluna está em outra altura", solta, direita(coluna.copy(topo = 300)))
        assertEquals("o original já estava embaixo dela", titulo.area.direita, direita(Area(titulo.area.direita - 60, 60, titulo.area.direita + 40, 400)))
    }

    @Test fun `a coluna dos botoes tem lugar para trocar de lingua quando a tela tem as duas`() {
        val pedidas = ArrayList<Int>()
        for (textos in listOf(listOf(chegou), listOf(chegou, portugues))) {
            ControleDaTela(pecas, escopo, { pedidas += it; null }) { fotografei -> fotografei(); Leitura(tela, textos) }.tocouNoBotao()
        }
        assertEquals("quantos ícones há embaixo do ✕", listOf(2, 3), pedidas)
    }

    @Test fun `um texto que passa da borda da tela nao estraga os outros`() {
        val foto = FotoDaTela(android.graphics.Bitmap.createBitmap(1000, 2000, android.graphics.Bitmap.Config.ARGB_8888))
        for (f in listOf(null, foto)) {
            val c = ControleDaTela(pecas, escopo) { fotografei -> fotografei(); Leitura(tela, listOf(chegou, texto("Dark mode", 1985), texto("Turn it on at night", 2100), texto("Sign out", 700, x = 950), texto("Settings", 900, x = -60)), f) }
            c.tocouNoBotao()
            assertEquals(listOf("O motorista chegou tarde.", "Sair", "Configurações", "Modo escuro"), c.traduzidos)
            assertEquals("cortado pela borda, como o original", 1985, c.mostrando.caixas.last().encaixe.area.topo)
        }
    }

    @Test fun `cobre o original inteiro mesmo quando a leitura corta a beirada das letras`() {
        val azul = android.graphics.Color.rgb(0, 60, 120)
        val aparelho = TelaDeMentira(pecas.contexto, 720, 400) { caixa(faixa("Check your brakes before every trip.", azul).com(altura = 90), fundo = android.graphics.Color.WHITE) }
        for (corte in listOf(0, 3, 5)) {
            aparelho.corte = corte
            val c = ControleDaTela(pecas, escopo) { fotografei -> fotografei(); aparelho.ler() }
            c.tocouNoBotao()
            val caixa = c.mostrando.caixas.single()
            assertEquals("Verifique seus freios antes de cada viagem.", caixa.traducao.traduzido)
            assertTrue("sobrou letra do original com corte $corte", aparelho.imagem.let { FotoDaTela(it) }.lisa(Area(caixa.fundo.direita, 20, 700, 70)))
            assertTrue("corte $corte: ${caixa.encaixe}", caixa.encaixe.letra > caixa.original.pedacos.maxOf { it.area.altura } * 0.85f)
        }
    }

    @Test fun `explica quando nao ha o que traduzir`() {
        assertEquals(Aviso("Não achei texto nesta tela."), controle().also { it.tocouNoBotao() }.estado.value)
        assertEquals(Aviso("Não achei inglês nem português nesta tela."), controle(texto("Netflix", 100), texto("El conductor llegó tarde al almacén", 200)).also { it.tocouNoBotao() }.estado.value)
        val quebrado = ControleDaTela(pecas, escopo) { error("sem janela") }
        quebrado.tocouNoBotao()
        assertEquals(Aviso("Não consegui ler esta tela. Tente de novo."), quebrado.estado.value)
        quebrado.tocouNoBotao()
        assertEquals("um toque tira o aviso", Parado, quebrado.estado.value)
    }

    @Test fun `tocar em uma traducao abre a frase, e tocar fora fecha um de cada vez`() {
        val c = controle(chegou, carga)
        c.tocouNoBotao()
        c.tocou(200, 320, 10)
        val aberto = c.mostrando.cartao as Cartao.Frase
        assertEquals("The load is ready for pickup." to "A carga está pronta para a retirada.", aberto.frase.en to aberto.frase.pt)
        c.tocou(900, 1500, 10)
        assertNull(c.mostrando.cartao)
        c.tocou(900, 1500, 10)
        assertEquals(Parado, c.estado.value)
    }

    @Test fun `uma palavra dentro da frase abre por cima e voltar mostra a frase de novo`() {
        val c = controle(chegou)
        c.tocouNoBotao()
        c.tocou(100, 120, 10)
        c.abrirPalavra("The driver arrived late.", 4, Lingua.EN)
        assertEquals(4, (c.mostrando.cartao as Cartao.Palavra).toque.posicao)
        c.voltar()
        assertTrue(c.mostrando.cartao is Cartao.Frase)
        c.voltar()
        assertNull(c.mostrando.cartao)
        c.voltar()
        assertEquals(Parado, c.estado.value)
    }

    @Test fun `no modo palavra a tela fica como esta e cada palavra pode ser tocada`() {
        pecas.preferencias.mudar { it.copy(modo = ModoDoBotao.PALAVRA) }
        val c = controle(chegou, portugues)
        c.tocouNoBotao()
        assertTrue("nada é traduzido por cima", c.mostrando.caixas.isEmpty())
        c.tocou(130, 120, 10)
        val palavra = c.mostrando.cartao as Cartao.Palavra
        assertEquals(Triple("The driver arrived late.", 4, Lingua.EN), palavra.toque.let { Triple(it.texto, it.posicao, it.lingua) })
        c.tocou(100, 520, 10)
        assertEquals("tocar em outra palavra troca o cartão", Lingua.PT, (c.mostrando.cartao as Cartao.Palavra).toque.lingua)
        c.tocou(900, 1500, 10)
        assertNull("tocar longe de tudo só fecha o cartão", c.mostrando.cartao)
        c.tocou(900, 1500, 10)
        assertEquals(Parado, c.estado.value)
    }

    @Test fun `trocar de modo nao le a tela de novo e a escolha fica guardada`() {
        val c = controle(chegou)
        c.tocouNoBotao()
        c.trocarModo(ModoDoBotao.PALAVRA)
        assertEquals(ModoDoBotao.PALAVRA, c.mostrando.modo)
        assertEquals(ModoDoBotao.PALAVRA, pecas.preferencias.ajustes.value.modo)
        c.trocarModo(ModoDoBotao.TELA_INTEIRA)
        assertEquals(listOf("O motorista chegou tarde."), c.traduzidos)
        assertEquals(1, leituras)
        c.fechar()
        c.trocarModo(ModoDoBotao.PALAVRA)
        c.tocouNoBotao()
        assertEquals("o próximo toque já vem no último modo", ModoDoBotao.PALAVRA, c.mostrando.modo)
    }

    @Test fun `comecar no modo palavra e passar para a tela traduz a tela`() {
        pecas.preferencias.mudar { it.copy(modo = ModoDoBotao.PALAVRA) }
        val c = controle(chegou)
        c.tocouNoBotao()
        c.trocarModo(ModoDoBotao.TELA_INTEIRA)
        assertEquals(listOf("O motorista chegou tarde."), c.traduzidos)
    }

    @Test fun `inverter traduz o portugues da mesma tela`() {
        val c = controle(chegou, portugues)
        c.tocouNoBotao()
        assertTrue(c.mostrando.podeInverter)
        c.inverter()
        assertEquals(Lingua.PT to listOf("The truck is on the road."), c.mostrando.de to c.traduzidos)
        c.inverter()
        assertEquals(Lingua.EN to listOf("O motorista chegou tarde."), c.mostrando.de to c.traduzidos)
        assertFalse("sem português não há o que inverter", controle(chegou).also { it.tocouNoBotao() }.mostrando.podeInverter)
    }

    @Test fun `um segundo toque ou a tela mudando no meio descarta tudo`() {
        val resto = CompletableDeferred<Unit>()
        val c = ControleDaTela(pecas, escopo) { fotografei -> fotografei(); resto.await(); Leitura(tela, listOf(chegou)) }
        c.tocouNoBotao()
        c.telaMudou()
        assertEquals(Parado, c.estado.value)
        resto.complete(Unit)
        assertEquals("a leitura velha não volta", Parado, c.estado.value)
        c.tocouNoBotao()
        assertNotNull(c.mostrando)
        c.tocouNoBotao()
        assertEquals(Parado, c.estado.value)
    }

    @Test fun `rolar so fecha quando a tela nao esta congelada`() {
        val c = controle(chegou)
        c.tocouNoBotao()
        c.rolou()
        assertEquals("sem foto a tradução ficaria no lugar errado", Parado, c.estado.value)
    }

    /** Traduz só quando o teste deixa, para ver o que acontece no meio do caminho. */
    private class MotorAosPoucos : Motor {
        val liberado = List(4) { CountDownLatch(1) }
        var vez = 0
        override fun traduzir(textos: List<String>, de: Lingua): List<String> {
            liberado[vez++].await(20, TimeUnit.SECONDS)
            return textos.map { "traduzido: $it" }
        }
    }

    @Test fun `uma tela cheia aparece aos poucos e fechar no meio nao deixa nada voltar`() = runBlocking {
        val motor = MotorAosPoucos()
        val pronto = PecasDeTeste.montar().cerebro()
        val fios = Executors.newSingleThreadExecutor()
        val p = Pecas(RuntimeEnvironment.getApplication() as Aplicativo, fios.asCoroutineDispatcher()) { Cerebro(pronto.camadas, motor, pronto.dicionario, pronto.detector) }
        val c = ControleDaTela(p, escopo) { fotografei -> fotografei(); Leitura(tela, List(20) { texto("The driver number ${it + 1} arrived late today.", 100 + it * 60) }) }
        suspend fun esperar(quantas: Int) = withTimeout(20_000) { c.estado.first { (it as? Mostrando)?.caixas?.size == quantas } as Mostrando }
        c.tocouNoBotao()
        assertTrue(esperar(0).traduzindo)
        motor.liberado[0].countDown()
        assertTrue("as de cima aparecem primeiro", esperar(8).let { it.traduzindo && it.caixas.last().original.texto.contains("number 8 ") })
        c.fechar()
        motor.liberado.forEach { it.countDown() }
        fios.shutdown()
        assertTrue(fios.awaitTermination(20, TimeUnit.SECONDS))
        assertEquals(Parado, c.estado.value)
    }
}
