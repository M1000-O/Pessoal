package com.inglesnatela.app.flutuante

import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.idioma.DetectorDeIdioma
import com.inglesnatela.app.nucleo.idioma.Frequencias
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer

class JuntarTextosTest {
    private fun app(texto: String, area: Area, visivel: Boolean = true) = TextoNaTela(texto, area, OrigemDoTexto.APP, soSeVisivel = !visivel)

    /** Um texto como a leitura de imagem devolve: cada linha com as palavras lado a lado, 10 pontos por letra. */
    private fun imagem(texto: String, x: Int, y: Int, altura: Int = 20): TextoNaTela {
        val linhas = texto.split("\n").mapIndexed { n, linha ->
            var ate = x
            linha.split(" ").map { p -> PedacoLido(p, Area(ate, y + n * altura, ate + p.length * 10, y + n * altura + altura - 4), n).also { ate += (p.length + 1) * 10 } }
        }.flatten()
        return TextoNaTela(texto.replace('\n', ' '), linhas.map { it.area }.reduce(Area::com), OrigemDoTexto.IMAGEM, linhas)
    }

    private val tudo = Area(0, 0, 1000, 2000)

    // --- Juntar o texto dos apps com o da imagem ---

    @Test fun `texto do app confirmado pela imagem aparece uma vez so`() {
        val juntos = juntarTextos(listOf(app("Book your load now", Area(0, 100, 600, 160))), listOf(imagem("Book your load now", 20, 110)))
        assertEquals(listOf("Book your load now"), juntos.map { it.texto })
        assertEquals(OrigemDoTexto.APP, juntos.single().origem)
        assertEquals("a caixa é a das letras, não a do botão inteiro", Area(20, 110, 200, 126), juntos.single().area)
        assertEquals(Area(0, 100, 600, 160), juntos.single().espaco)
    }

    @Test fun `vale a escrita do app quando a imagem erra uma letra`() {
        val juntos = juntarTextos(listOf(app("Pickup at Illinois terminal", Area(0, 0, 500, 40))), listOf(imagem("Plckup at lllinois terminal", 10, 10)))
        assertEquals(listOf("Pickup at Illinois terminal"), juntos.map { it.texto })
    }

    @Test fun `texto escondido atras de outra janela nao aparece`() {
        val juntos = juntarTextos(listOf(app("Hidden behind the dialog", Area(0, 100, 600, 160))), listOf(imagem("Are you sure you want to leave?", 50, 110)))
        assertEquals(listOf("Are you sure you want to leave?"), juntos.map { it.texto })
    }

    @Test fun `texto so da imagem entra`() {
        val juntos = juntarTextos(listOf(app("Drivers", Area(0, 0, 300, 40))), listOf(imagem("Drivers", 10, 10), imagem("Win a free truck wash", 10, 500)))
        assertEquals(listOf("Drivers", "Win a free truck wash"), juntos.map { it.texto })
        assertEquals(OrigemDoTexto.IMAGEM, juntos[1].origem)
    }

    @Test fun `senha fica fora mesmo quando a imagem a le`() {
        val senha = Area(0, 300, 800, 360)
        val juntos = juntarTextos(emptyList(), listOf(imagem("hunter2 secret", 20, 310), imagem("Forgot password?", 20, 500)), proibidas = listOf(senha))
        assertEquals(listOf("Forgot password?"), juntos.map { it.texto })
    }

    @Test fun `sem captura vale o texto do app, menos o que so descreve um desenho`() {
        val juntos = juntarTextos(listOf(app("Send", Area(0, 0, 100, 40)), app("Profile picture", Area(0, 50, 100, 90), visivel = false)), null)
        assertEquals(listOf("Send"), juntos.map { it.texto })
    }

    @Test fun `texto que a imagem nao leu fica se ha alguma coisa desenhada ali`() {
        val apagado = app("Terms of service", Area(0, 900, 400, 930))
        assertEquals(listOf("Terms of service"), juntarTextos(listOf(apagado), emptyList(), temDesenho = { true }).map { it.texto })
        assertTrue(juntarTextos(listOf(apagado), emptyList(), temDesenho = { false }).isEmpty())
    }

    @Test fun `descricao de icone nunca entra sem as letras estarem na tela`() {
        val icone = app("Search", Area(0, 0, 48, 48), visivel = false)
        assertTrue(juntarTextos(listOf(icone), emptyList(), temDesenho = { true }).isEmpty())
        assertEquals(1, juntarTextos(listOf(icone), listOf(imagem("Search", 0, 10))).size)
    }

    @Test fun `de um paragrafo que passa da tela entram so as frases que aparecem`() {
        val inteiro = "The first sentence is already gone. The second one can be read. So can the third. The last is below the screen."
        val juntos = juntarTextos(listOf(app(inteiro, Area(0, 0, 900, 60))), listOf(imagem("The second one can be read.\nSo can the third.", 0, 0)))
        assertEquals(listOf("The second one can be read. So can the third."), juntos.map { it.texto })
    }

    @Test fun `caixa que repete o texto do filho conta uma vez`() {
        val pai = app("Settings", Area(0, 0, 1000, 100))
        val filho = app("Settings", Area(20, 20, 200, 60))
        assertEquals(listOf(filho.area), juntarTextos(listOf(pai, filho), null).map { it.area })
        assertEquals(1, juntarTextos(listOf(pai, filho), listOf(imagem("Settings", 20, 30))).size)
    }

    @Test fun `dois botoes iguais em lugares diferentes ficam os dois`() {
        val a = app("Follow", Area(0, 0, 100, 40))
        val b = app("Follow", Area(0, 200, 100, 240))
        assertEquals(2, juntarTextos(listOf(a, b), listOf(imagem("Follow", 10, 10), imagem("Follow", 10, 210))).size)
    }

    @Test fun `sai de cima para baixo`() {
        val juntos = juntarTextos(listOf(app("Second", Area(0, 200, 100, 220)), app("First", Area(0, 0, 100, 20))), null)
        assertEquals(listOf("First", "Second"), juntos.map { it.texto })
    }

    @Test fun `linha que a imagem parou no meio de uma palavra volta inteira`() {
        val juntos = juntarTextos(emptyList(), listOf(imagem("We need inter-\nnational drivers", 0, 0)))
        assertEquals("We need international drivers", juntos.single().texto)
    }

    @Test fun `letra enfeitada que a imagem le mal ainda vale com a escrita do app`() {
        val juntos = juntarTextos(listOf(app("Welcome", Area(0, 0, 200, 40))), listOf(imagem("Wekcane", 10, 10)))
        assertEquals(listOf("Welcome"), juntos.map { it.texto })
        assertEquals(Area(10, 10, 80, 26), juntos.single().area)
        assertEquals(listOf("Welcome"), palavrasDaTela(juntos).map { it.texto })
    }

    @Test fun `linha curta seguida de outra linha na imagem sao textos separados`() {
        val juntos = juntarTextos(emptyList(), listOf(imagem("Deliver before noon today\nThanks\nBring your papers with you\ntomorrow morning", 0, 0)))
        assertEquals(listOf("Deliver before noon today Thanks", "Bring your papers with you tomorrow morning"), juntos.map { it.texto })
    }

    @Test fun `texto muito comprido em um no so nao trava`() {
        val inteiro = (1..4000).joinToString(" ") { "Word$it goes here." }
        val visiveis = (2000..2010).joinToString("\n") { "Word$it goes here." }
        val antes = System.nanoTime()
        val juntos = juntarTextos(listOf(app(inteiro, Area(0, 0, 900, 900))), listOf(imagem(visiveis, 0, 0)))
        assertTrue("levou ${(System.nanoTime() - antes) / 1_000_000} ms", System.nanoTime() - antes < 1_500_000_000)
        assertEquals(visiveis.replace("\n", " "), juntos.single().texto)
    }

    // --- Palavras ---

    @Test fun `duas palavras lidas como uma so dividem o espaco`() {
        val palavras = palavrasDaTela(listOf(imagem("and/or", 0, 0)))
        assertEquals(listOf("and", "or"), palavras.map { it.texto })
        assertEquals(listOf(0 to 30, 40 to 60), palavras.map { it.area.esquerda to it.area.direita })
    }

    @Test fun `cada palavra guarda a frase de onde veio`() {
        val palavras = palavrasDaTela(juntarTextos(listOf(app("I saw him yesterday.", Area(0, 0, 400, 40))), listOf(imagem("I saw him yesterday.", 0, 10))))
        assertEquals(listOf("I", "saw", "him", "yesterday"), palavras.map { it.texto })
        assertEquals(PalavraNaTela("saw", Area(20, 10, 50, 26), "I saw him yesterday.", 2), palavras[1])
    }

    @Test fun `a palavra tocada sai com a escrita certa mesmo lida errado na imagem`() {
        val palavras = palavrasDaTela(juntarTextos(listOf(app("Pickup at Illinois terminal", Area(0, 0, 500, 40))), listOf(imagem("Plckup at lllinois terminal", 0, 10))))
        assertEquals(listOf("Pickup", "at", "Illinois", "terminal"), palavras.map { it.texto })
        assertEquals("Pickup at Illinois terminal".indexOf("Illinois"), palavras[2].posicao)
    }

    @Test fun `palavra repetida aponta para a vez certa dela`() {
        val palavras = palavrasDaTela(listOf(imagem("to be or not to be", 0, 0)))
        assertEquals(listOf(0, 3, 6, 9, 13, 16), palavras.map { it.posicao })
    }

    @Test fun `toque entre duas palavras escolhe a mais proxima e longe de todas nao abre nada`() {
        val palavras = listOf(PalavraNaTela("load", Area(100, 100, 140, 120), "load board", 0), PalavraNaTela("board", Area(160, 100, 210, 120), "load board", 5))
        assertEquals("load", palavraEm(147, 110, palavras, folga = 12)?.texto)
        assertEquals("board", palavraEm(154, 110, palavras, folga = 12)?.texto)
        assertEquals("board", palavraEm(200, 128, palavras, folga = 12)?.texto)
        assertNull(palavraEm(400, 400, palavras, folga = 12))
        assertNull(palavraEm(120, 133, palavras, folga = 12))
    }

    // --- Direção ---

    private val detector = DetectorDeIdioma(Frequencias(ByteBuffer.wrap(File(System.getProperty("pasta.do.app"), "src/main/assets/frequencias.bin").readBytes())))
    private fun direcao(vararg textos: String, inverter: Boolean = false) = escolherDirecao(textos.map { app(it, tudo) }, detector, inverter)

    @Test fun `tela mista traduz so o ingles`() {
        val d = direcao("Your delivery is late", "Sua entrega está atrasada", "12:30")!!
        assertEquals(Lingua.EN, d.de)
        assertEquals(listOf(true, false, false), d.traduz)
    }

    @Test fun `tela em portugues vai para o ingles`() {
        assertEquals(Lingua.PT, direcao("Bom dia, tudo bem?", "Vou chegar mais tarde hoje")!!.de)
    }

    @Test fun `uma palavra solta em ingles nao muda a direcao de uma tela em portugues`() {
        assertEquals(Lingua.PT, direcao("Bom dia, tudo bem com você?", "Vou chegar mais tarde hoje", "O motorista já saiu do pátio", "Settings")!!.de)
    }

    @Test fun `inverter troca o lado`() {
        val d = direcao("Your delivery is late", "Sua entrega está atrasada", inverter = true)!!
        assertEquals(Lingua.PT, d.de)
        assertEquals(listOf(false, true), d.traduz)
    }

    @Test fun `tela em outra lingua nao tem direcao`() {
        assertNull(direcao("El conductor llegó tarde a la reunión de ayer", "¿Dónde está la biblioteca?"))
        assertNull(direcao("12:30", "R$ 50"))
    }
}
