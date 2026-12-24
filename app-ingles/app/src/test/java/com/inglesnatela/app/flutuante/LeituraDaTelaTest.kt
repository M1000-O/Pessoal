package com.inglesnatela.app.flutuante

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LeituraDaTelaTest {
    private val tela = Area(0, 0, 1000, 2000)

    private fun no(texto: String?, area: Area, vararg filhos: No, descricao: String? = null, classe: String = "android.widget.TextView", visivel: Boolean = true, senha: Boolean = false, clicavel: Boolean = false, letras: DetalhesDoTexto? = null) =
        No(area, texto, descricao, classe, visivel, senha, clicavel, filhos.asSequence()) { letras }

    private fun grupo(area: Area, vararg filhos: No, clicavel: Boolean = false, classe: String = "android.widget.FrameLayout") = no(null, area, *filhos, clicavel = clicavel, classe = classe)
    private fun app(raiz: No, area: Area = tela) = Janela(TipoDeJanela.APP, area) { raiz }
    private fun ler(vararg janelas: Janela) = lerJanelas(janelas.toList(), tela)
    private fun textos(vararg janelas: Janela) = ler(*janelas).textos.map { it.texto.texto }

    // --- O que entra ---

    @Test fun `le os textos visiveis e pula o que esta escondido`() {
        val raiz = grupo(tela, no("Loads near you", Area(0, 100, 500, 140)), no("Old page", Area(0, 200, 500, 400), no("Inside it", Area(0, 210, 500, 240)), visivel = false))
        assertEquals(listOf("Loads near you"), textos(app(raiz)))
    }

    @Test fun `senha nao e lida e o lugar dela fica proibido`() {
        val lido = ler(app(grupo(tela, no("Password", Area(0, 100, 500, 140)), no("hunter2", Area(0, 150, 500, 210), senha = true))))
        assertEquals(listOf("Password"), lido.textos.map { it.texto.texto })
        assertEquals(listOf(Area(0, 150, 500, 210)), lido.proibidas)
    }

    @Test fun `teclado e barras do Android ficam proibidos, a cortina de avisos nao`() {
        val barra = Janela(TipoDeJanela.SISTEMA, Area(0, 0, 1000, 60)) { no("12:30", Area(10, 10, 90, 50)) }
        val teclado = Janela(TipoDeJanela.TECLADO, Area(0, 1300, 1000, 2000)) { no("suggestion", Area(10, 1310, 200, 1350)) }
        val lido = ler(barra, teclado, app(no("Write a message", Area(0, 1200, 900, 1260))))
        assertEquals(listOf("Write a message"), lido.textos.map { it.texto.texto })
        assertEquals(listOf(barra.area, teclado.area), lido.proibidas)
        assertTrue(lido.tecladoAberto)
        val cortina = Janela(TipoDeJanela.SISTEMA, tela) { no("Your driver has arrived", Area(20, 300, 800, 350)) }
        assertEquals(listOf("Your driver has arrived"), textos(cortina))
    }

    @Test fun `as janelas do proprio botao nao sao lidas`() {
        assertEquals(listOf("Hello"), textos(Janela(TipoDeJanela.OUTRA, tela) { no("Lendo…", Area(0, 0, 100, 40)) }, app(no("Hello", Area(0, 100, 100, 140)))))
    }

    @Test fun `descricao so conta em item sem filhos, e so se as letras estiverem na tela`() {
        val raiz = grupo(
            tela,
            no(null, Area(0, 100, 80, 180), descricao = "Back", classe = "android.widget.ImageButton"),
            no(null, Area(0, 200, 900, 300), no("Marcus", Area(100, 210, 300, 240)), descricao = "Marcus, 3 new messages"),
        )
        val lidos = ler(app(raiz)).textos.map { it.texto }
        assertEquals(listOf("Back" to true, "Marcus" to false), lidos.map { it.texto to it.soSeVisivel })
    }

    @Test fun `quando o tempo acaba fica o que ja foi lido`() {
        var quantos = 0
        val raiz = No(tela, filhos = generateSequence(0) { it + 1 }.map { no("Item $it", Area(0, it, 100, it + 10)) })
        assertTrue(lerJanelas(listOf(app(raiz)), tela) { quantos++ < 50 }.textos.size in 40..50)
        assertTrue("um app com itens sem fim não trava", lerJanelas(listOf(app(raiz)), tela).textos.size < 10_000)
    }

    @Test fun `sinais invisiveis e desenhos no meio do texto somem`() {
        assertEquals(listOf("Rate \$2.50 per mile"), textos(app(no("\u200eRate\u00a0\$2.50 \uFFFC per mile\u200b ", Area(0, 0, 400, 40)))))
    }

    @Test fun `o botao inteiro e o espaco do texto que esta sozinho nele`() {
        val botao = grupo(Area(100, 500, 900, 600), no("Accept", Area(440, 530, 560, 570)), clicavel = true, classe = "android.view.View")
        val linha = grupo(Area(0, 700, 1000, 900), no("Dallas", Area(20, 720, 200, 760)), no("Houston", Area(20, 800, 220, 840)), clicavel = true)
        val lidos = ler(app(grupo(tela, botao, linha))).textos.map { it.texto }
        assertEquals(Area(100, 500, 900, 600), lidos[0].espaco)
        assertEquals("com dois textos no mesmo item cada um tem o seu lugar", Area(20, 720, 200, 760), lidos[1].espaco)
    }

    // --- Páginas da internet ---

    private fun pagina(vararg nos: No) = grupo(tela, grupo(tela, grupo(Area(20, 100, 980, 400), *nos, classe = "android.view.View"), classe = "android.webkit.WebView"))
    private fun link(texto: String, area: Area) = no(texto, area, classe = "android.view.View", clicavel = true)

    @Test fun `paragrafo com link no meio e um texto so`() {
        // "The driver " + "turned down" + " the load, " na mesma linha, e o resto desce para a linha de baixo.
        val raiz = pagina(no("The driver ", Area(20, 100, 180, 130)), link("turned down", Area(180, 100, 340, 130)), no(" the load because the rate was too low for that lane", Area(20, 100, 980, 160)))
        val lido = ler(app(raiz)).textos.single().texto
        assertEquals("The driver turned down the load because the rate was too low for that lane", lido.texto)
        assertEquals(Area(20, 100, 980, 160), lido.area)
    }

    @Test fun `link que comeca na linha de baixo continua o paragrafo`() {
        val raiz = pagina(no("Every carrier must keep a written record of the", Area(20, 100, 940, 130)), link("inspections", Area(20, 132, 190, 162)), no("done on the road.", Area(196, 132, 420, 162)))
        assertEquals(listOf("Every carrier must keep a written record of the inspections done on the road."), textos(app(raiz)))
    }

    @Test fun `pontuacao depois do link nao ganha espaco`() {
        val raiz = pagina(no("Read the", Area(20, 100, 140, 130)), link("full guide", Area(146, 100, 280, 130)), no(", then call us.", Area(280, 100, 460, 130)))
        assertEquals(listOf("Read the full guide, then call us."), textos(app(raiz)))
    }

    @Test fun `menu, colunas e linhas curtas da pagina continuam separados`() {
        assertEquals("links lado a lado são um menu", 3, textos(app(pagina(link("Home", Area(20, 100, 100, 130)), link("Loads", Area(104, 100, 190, 130)), link("About", Area(194, 100, 280, 130))))).size)
        assertEquals("há um vão entre as colunas", 2, textos(app(pagina(no("Rate", Area(20, 100, 90, 130)), no("$2,400", Area(600, 100, 700, 130))))).size)
        assertEquals("a segunda linha caberia na primeira", 2, textos(app(pagina(no("123 Main Street", Area(20, 100, 240, 130)), no("Dallas, Texas", Area(20, 132, 200, 162))))).size)
        assertEquals("parágrafos têm um espaço entre eles", 2, textos(app(pagina(no("The first paragraph fills the whole line here", Area(20, 100, 970, 130)), no("The second one starts below", Area(20, 170, 500, 200))))).size)
    }

    @Test fun `fora de paginas da internet nada e juntado`() {
        val raiz = grupo(tela, no("Pickup", Area(20, 100, 120, 130)), no("today", Area(126, 100, 200, 130)))
        assertEquals(listOf("Pickup", "today"), textos(app(raiz)))
    }

    // --- Com a foto da tela ---

    private val imagem = Bitmap.createBitmap(1000, 2000, Bitmap.Config.ARGB_8888).also { Canvas(it).drawColor(Color.WHITE) }
    private val foto = FotoDaTela(imagem)

    /** Escreve na foto e devolve o que a leitura de imagem veria ali. */
    private fun desenhar(texto: String, x: Int, y: Int): TextoNaTela {
        Canvas(imagem).drawText(texto, x.toFloat(), y.toFloat(), Paint().apply { textSize = 40f; color = Color.BLACK })
        var ate = x
        val pedacos = texto.split(" ").map { p -> PedacoLido(p, Area(ate, y - 30, ate + p.length * 20, y), 0).also { ate += (p.length + 1) * 20 } }
        return TextoNaTela(texto, pedacos.map { it.area }.reduce(Area::com), OrigemDoTexto.IMAGEM, pedacos)
    }

    @Test fun `com a foto vale o que se ve`() {
        val lido = ler(app(grupo(tela, no("Accept load", Area(0, 480, 1000, 560)), no("Behind the picture", Area(0, 900, 1000, 960)))))
        val leitura = montarLeitura(lido, foto, listOf(desenhar("Accept load", 100, 530)), tela)
        assertEquals(listOf("Accept load"), leitura.textos.map { it.texto })
        assertEquals(foto, leitura.foto)
    }

    @Test fun `de um app que nao deixa fotografar vale o texto que ele informa`() {
        Canvas(imagem).drawColor(Color.BLACK)
        val barra = Janela(TipoDeJanela.SISTEMA, Area(0, 0, 1000, 60)) { null }
        val relogio = desenhar("12:30", 40, 45)
        val lido = ler(barra, app(no("Your balance is low", Area(20, 480, 700, 520))))
        val leitura = montarLeitura(lido, foto, listOf(relogio), tela)
        assertEquals(listOf("Your balance is low"), leitura.textos.map { it.texto })
        assertEquals("as cores da foto não servem ali", listOf(false), leitura.textos.map { leitura.temFoto(it.area) })
    }

    @Test fun `sem foto o que esta atras de outra janela nao entra`() {
        val aviso = app(no("Leave without saving?", Area(120, 820, 700, 860)), Area(100, 800, 900, 1200))
        val lido = ler(aviso, app(grupo(tela, no("Trip details", Area(20, 100, 400, 140)), no("Behind the dialog", Area(120, 900, 700, 940)))))
        val leitura = montarLeitura(lido, null, null, tela)
        assertEquals(listOf("Trip details", "Leave without saving?"), leitura.textos.map { it.texto })
        assertFalse(leitura.temFoto(leitura.textos[0].area))
    }

    @Test fun `sem foto o app diz onde esta cada palavra e o tamanho da letra`() {
        val texto = "Turn left"
        val letras = texto.indices.map { if (texto[it] == ' ') null else Area(20 + it * 10, 105, 30 + it * 10, 135) }
        val lido = ler(app(no(texto, Area(0, 100, 1000, 140), letras = DetalhesDoTexto(28f, letras))))
        val t = montarLeitura(lido, null, null, tela).textos.single()
        assertEquals(28f, t.letra)
        assertEquals(Area(20, 105, 110, 135), t.area)
        assertEquals(listOf("Turn" to Area(20, 105, 60, 135), "left" to Area(70, 105, 110, 135)), t.pedacos.map { it.texto to it.area })
        assertEquals("a palavra pode ser tocada", "left", palavraEm(90, 120, palavrasDaTela(listOf(t)), 5)?.texto)
    }

    @Test fun `sem foto e sem saber o lugar das letras a palavra ainda pode ser tocada`() {
        val lido = ler(app(no("Turn left now", Area(0, 100, 400, 140))))
        val palavras = palavrasDaTela(montarLeitura(lido, null, null, tela).textos)
        assertEquals(listOf("Turn", "left", "now"), palavras.map { it.texto })
        assertTrue("em ordem, da esquerda para a direita: $palavras", palavras.zipWithNext().all { (a, b) -> a.area.direita <= b.area.esquerda })
    }

    @Test fun `texto que o app repete dentro de outro maior conta uma vez`() {
        val lido = ler(app(no("I agree to the Terms of Service and the policy", Area(0, 100, 900, 140), no("Terms of Service", Area(300, 100, 600, 140), clicavel = true))))
        assertEquals(listOf("I agree to the Terms of Service and the policy"), montarLeitura(lido, null, null, tela).textos.map { it.texto })
    }
}
