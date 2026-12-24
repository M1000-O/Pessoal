package com.inglesnatela.app.flutuante

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** O lugar de cada letra e o tamanho delas, quando o app informa. */
class DetalhesDoTexto(val letra: Float?, val letras: List<Area?>)

/** Um item da tela, do jeito que o Android conta para os serviços de acessibilidade. */
class No(
    val area: Area,
    val texto: String? = null,
    val descricao: String? = null,
    val classe: String = "",
    val visivel: Boolean = true,
    val senha: Boolean = false,
    val clicavel: Boolean = false,
    val filhos: Sequence<No> = emptySequence(),
    val app: String? = null,
    /** Custa caro: só é pedido quando não há foto da tela. */
    val detalhes: () -> DetalhesDoTexto? = { null },
)

enum class TipoDeJanela { APP, SISTEMA, TECLADO, OUTRA }

class Janela(val tipo: TipoDeJanela, val area: Area, val raiz: () -> No?)

/** Um texto informado por um app, e em qual das janelas ele está. */
class TextoDoApp(val texto: TextoNaTela, val janela: Int, val detalhes: () -> DetalhesDoTexto?)

/** Tudo o que os apps informam. [janelas] vai da que está na frente para a de trás. */
class LidoDosApps(val textos: List<TextoDoApp>, val proibidas: List<Area>, val janelas: List<Area>, val tecladoAberto: Boolean, val apps: Set<String> = emptySet())

/** O que havia na tela na hora do toque, e de quais [apps]. */
class Leitura(val tela: Area, val textos: List<TextoNaTela>, val foto: FotoDaTela? = null, val protegidas: List<Area> = emptyList(), val tecladoAberto: Boolean = false, val apps: Set<String> = emptySet()) {
    /** Falso onde o app não deixa fotografar: ali a foto é toda preta e as cores dela não servem. */
    fun temFoto(area: Area) = foto != null && protegidas.none { it.contem(area.meioX, area.meioY) }
}

/** Percorre as janelas, da frente para trás, e junta os textos que estão à vista. Para quando [continuar] diz não. */
fun lerJanelas(janelas: List<Janela>, tela: Area, continuar: () -> Boolean = { true }): LidoDosApps {
    val lendo = Caminhada(continuar)
    val apps = LinkedHashSet<String>()
    val lidas = janelas.filter { it.tipo != TipoDeJanela.OUTRA }
    for ((i, janela) in lidas.withIndex()) when {
        janela.tipo == TipoDeJanela.TECLADO || janela.tipo == TipoDeJanela.SISTEMA && janela.area.fina(tela) -> lendo.proibidas += janela.area
        else -> janela.raiz()?.let { raiz -> raiz.app?.let(apps::add); lendo.andar(raiz, i, null, false) }
    }
    return LidoDosApps(lendo.prontos(), lendo.proibidas, lidas.map { it.area }, lidas.any { it.tipo == TipoDeJanela.TECLADO }, apps)
}

/** As barras do relógio e dos botões do Android; um aviso que desce ou a cortina são maiores. */
private fun Area.fina(tela: Area) = altura <= tela.altura / 10 || largura <= tela.largura / 10

private class Botao(val area: Area) {
    var textos = 0
}

private class Caminhada(private val continuar: () -> Boolean) {
    val proibidas = ArrayList<Area>()
    private val achados = ArrayList<Achado>()
    private var quantos = 0
    private var acabou = false

    private class Achado(val texto: String, val no: No, val janela: Int, val botao: Botao?, val descricao: Boolean, val detalhes: () -> DetalhesDoTexto?)

    fun prontos() = achados.map { a ->
        // Um texto sozinho dentro de um botão pode usar o botão inteiro.
        val espaco = a.botao?.takeIf { it.textos == 1 && it.area.altura <= a.no.area.altura * 5 }?.area ?: a.no.area
        TextoDoApp(TextoNaTela(a.texto, a.no.area, OrigemDoTexto.APP, espaco = espaco, soSeVisivel = a.descricao), a.janela, a.detalhes)
    }

    fun andar(no: No, janela: Int, dentroDe: Botao?, naPagina: Boolean) {
        if (++quantos > MAXIMO_DE_ITENS || !continuar()) acabou = true
        if (acabou || !no.visivel) return
        if (no.senha) { proibidas += no.area; return }
        val botao = if (no.clicavel) Botao(no.area) else dentroDe
        val limpo = no.texto?.let(::limpar)
        if (limpo != null && limpo.texto.isNotEmpty()) guardar(limpo.texto, no, janela, botao) { no.detalhes()?.de(limpo) }
        val pagina = naPagina || no.classe == PAGINA
        var vazio = true
        val filhos = no.filhos.takeWhile { vazio = false; !acabou }
        if (pagina) emParagrafos(filhos, no.area.direita, { andar(it, janela, botao, true) }) { p -> guardar(p.texto, No(p.area), janela, botao, p::detalhes) }
        else for (f in filhos) andar(f, janela, botao, false)
        if (vazio && limpo?.texto.isNullOrEmpty()) no.descricao?.let { limpar(it).texto }?.takeIf { it.isNotEmpty() }?.let { achados += Achado(it, no, janela, null, true) { null } }
    }

    private fun guardar(texto: String, no: No, janela: Int, botao: Botao?, detalhes: () -> DetalhesDoTexto?) {
        botao?.let { it.textos++ }
        achados += Achado(texto, no, janela, botao, false, detalhes)
    }
}

/** Um app com itens sem fim não pode travar o celular. */
private const val MAXIMO_DE_ITENS = 4000
private const val PAGINA = "android.webkit.WebView"
private const val SO_TEXTO = "android.widget.TextView"

// --- Páginas da internet ---

/**
 * Nas páginas da internet um parágrafo com links chega em pedaços: o texto antes, o link, o texto depois.
 * Traduzidos em separado eles perdem o sentido, então os que seguem na mesma linha viram um texto só.
 */
private fun emParagrafos(filhos: Sequence<No>, direita: Int, aoSeguir: (No) -> Unit, aoJuntar: (Paragrafo) -> Unit) {
    var aberto: Paragrafo? = null
    fun fechar() {
        aberto?.let { p -> p.partes.singleOrNull()?.let { aoSeguir(it.no) } ?: aoJuntar(p) }
        aberto = null
    }
    for (filho in filhos) {
        val limpo = filho.texto?.let { limpar(it, bordas = true) }
        if (!filho.visivel || filho.senha || limpo == null || limpo.texto.isBlank() || filho.filhos.any()) {
            fechar()
            aoSeguir(filho)
            continue
        }
        val parte = Parte(filho, limpo)
        if (aberto?.continua(parte, direita) != true) { fechar(); aberto = Paragrafo() }
        aberto!!.partes += parte
    }
    fechar()
}

private class Parte(val no: No, val limpo: Limpo) {
    val letra = letraEstimada(limpo.texto, no.area)
    val linhas = max(1, (no.area.altura / (letra * ENTRE_LINHAS)).roundToInt())
    val linha = no.area.altura / linhas
}

private class Paragrafo {
    val partes = ArrayList<Parte>()
    val area get() = partes.map { it.no.area }.reduce(Area::com)
    private var inicios = emptyList<Int>()

    val texto: String by lazy {
        val junto = StringBuilder()
        inicios = partes.map { p ->
            val cola = junto.isEmpty() || junto.last().isWhitespace() || p.limpo.texto.first().let { it.isWhitespace() || it in ".,;:!?)]’”%" } || junto.last() in "([“‘"
            if (!cola) junto.append(' ')
            junto.length.also { junto.append(p.limpo.texto) }
        }
        junto.trimEnd().toString().also { inicioDoTexto = it.length - it.trimStart().length }.trimStart()
    }
    private var inicioDoTexto = 0

    /** Se [nova] segue a última parte na mesma linha, ou na de baixo porque não coube nesta. */
    fun continua(nova: Parte, direita: Int): Boolean {
        val ultima = partes.last()
        if (ultima.no.classe != SO_TEXTO && nova.no.classe != SO_TEXTO) return false
        val a = ultima.no.area
        val b = nova.no.area
        val linha = min(ultima.linha, nova.linha)
        val vao = b.esquerda - a.direita
        // Duas colunas nunca se cruzam; um trecho que ocupa mais de uma linha sempre cruza com o que vem na mesma linha.
        if (min(a.base, b.base) - max(a.topo, b.topo) >= linha / 2) return vao < 0 || max(a.altura, b.altura) < linha * 3 / 2 && vao <= linha * 2 / 5
        val desceu = b.topo - a.base in -linha / 3..linha * 2 / 5 && b.esquerda <= area.esquerda + linha / 2
        // Se a primeira palavra cabia na linha de cima, quem fez a página quis separar as duas.
        val palavra = nova.limpo.texto.trimStart().substringBefore(' ').length * nova.letra * LARGURA_DA_LETRA
        return desceu && (ultima.linhas > 1 || a.direita + palavra + linha / 5 > direita)
    }

    fun detalhes(): DetalhesDoTexto? {
        val doTexto = arrayOfNulls<Area>(texto.length)
        var letra: Float? = null
        for ((p, inicio) in partes.zip(inicios)) {
            val d = p.no.detalhes()?.de(p.limpo) ?: return null
            letra = letra ?: d.letra
            for ((i, a) in d.letras.withIndex()) (inicio + i - inicioDoTexto).let { if (it in doTexto.indices) doTexto[it] = a }
        }
        return DetalhesDoTexto(letra, doTexto.asList())
    }
}

// --- O texto sem sinais invisíveis ---

/** [de] diz em que posição do texto original estava cada letra que ficou. */
private class Limpo(val texto: String, val de: IntArray)

private fun DetalhesDoTexto.de(limpo: Limpo) = DetalhesDoTexto(letra, limpo.de.map(letras::getOrNull))

/** Tira sinais invisíveis e o lugar guardado para desenhos, e junta espaços repetidos. Com [bordas] mantém o espaço do começo e do fim. */
private fun limpar(texto: String, bordas: Boolean = false): Limpo {
    val saida = StringBuilder()
    val de = ArrayList<Int>()
    for ((i, c) in texto.withIndex()) {
        val limpa = when (c) {
            '\u00A0', '\u202F', '\u2007', '\t', '\r' -> ' '
            // Une emojis, como os de família; solto entre letras não serve para nada.
            '\u200D' -> if (saida.isNotEmpty() && !saida.last().isLetterOrDigit() && !saida.last().isWhitespace()) c else null
            in '\u200B'..'\u200F', in '\u202A'..'\u202E', in '\u2060'..'\u2069', '\uFEFF', '\uFFFC', '\u00AD' -> null
            else -> c
        } ?: continue
        if (limpa == ' ' && saida.isNotEmpty() && saida.last().isWhitespace()) continue
        if (limpa == '\n' && saida.isNotEmpty() && saida.last() == ' ') { saida.setLength(saida.length - 1); de.removeAt(de.lastIndex) }
        saida.append(limpa)
        de += i
    }
    if (bordas) return Limpo(saida.toString(), de.toIntArray())
    val inicio = saida.indexOfFirst { !it.isWhitespace() }
    val fim = saida.indexOfLast { !it.isWhitespace() } + 1
    return if (inicio < 0) Limpo("", IntArray(0)) else Limpo(saida.substring(inicio, fim), de.subList(inicio, fim).toIntArray())
}

/** Tamanho provável da letra de um texto que ocupa [area]: as letras têm meia letra de largura, em média. */
fun letraEstimada(texto: String, area: Area): Float =
    min(sqrt(area.tamanho / (max(1, texto.length) * LARGURA_DA_LETRA * ENTRE_LINHAS)), area.altura / 1.1f).coerceAtLeast(1f)

private const val LARGURA_DA_LETRA = 0.5f
private const val ENTRE_LINHAS = 1.3f

// --- Juntar com a foto ---

/**
 * Escolhe em que acreditar em cada janela: na foto, quando há uma, ou só no que o app informa, quando ele não
 * deixa fotografar. Sem foto não dá para ver o que está coberto, então vale a ordem das janelas.
 */
fun montarLeitura(lido: LidoDosApps, foto: FotoDaTela?, imagem: List<TextoNaTela>?, tela: Area): Leitura {
    val semFoto = lido.janelas.indices.filter { foto == null || imagem == null || protegida(it, lido, foto, imagem) }.toSet()
    val (informados, fotografados) = lido.textos.partition { it.janela in semFoto }
    val daFoto = if (foto == null || imagem == null) emptyList() else juntarTextos(fotografados.map { it.texto }, imagem, lido.proibidas, foto::temDesenho)
    val doApp = informados.filter { t -> lido.janelas.take(t.janela).none { it.contem(t.texto.area.meioX, t.texto.area.meioY) } }
    // O lugar das letras custa caro: só é pedido para o que vai aparecer.
    val porTexto = doApp.associateBy { it.texto }
    val comLugar = juntarTextos(doApp.map { it.texto }, null, lido.proibidas).map { porTexto.getValue(it).comLugarInformado() }
    // Do que passa da borda vale a parte que aparece.
    val todos = (daFoto + comLugar).filter { it.area.cruzada(tela).tamanho > 0 }.sortedWith(compareBy({ it.area.topo }, { it.area.esquerda }))
    return Leitura(tela, todos, foto, semFoto.map { lido.janelas[it] }, lido.tecladoAberto, lido.apps)
}

/** Um app como o do banco sai todo preto na foto, mas ainda informa os textos. */
private fun protegida(janela: Int, lido: LidoDosApps, foto: FotoDaTela, imagem: List<TextoNaTela>): Boolean {
    if (lido.textos.none { it.janela == janela && !it.texto.soSeVisivel }) return false
    val livre = lido.janelas.take(janela).fold(lido.janelas[janela], ::semFaixa)
    return imagem.none { t -> t.pedacos.any { livre.contem(it.area.meioX, it.area.meioY) } } && foto.lisa(livre, 0.03f)
}

/** Tira de [area] a faixa que [cima] cobre de ponta a ponta, como a barra do relógio e o teclado. */
private fun semFaixa(area: Area, cima: Area): Area = when {
    cima.esquerda <= area.esquerda && cima.direita >= area.direita -> if (cima.topo <= area.topo) area.copy(topo = cima.base.coerceIn(area.topo, area.base)) else if (cima.base >= area.base) area.copy(base = cima.topo.coerceIn(area.topo, area.base)) else area
    cima.topo <= area.topo && cima.base >= area.base -> if (cima.esquerda <= area.esquerda) area.copy(esquerda = cima.direita.coerceIn(area.esquerda, area.direita)) else if (cima.direita >= area.direita) area.copy(direita = cima.esquerda.coerceIn(area.esquerda, area.direita)) else area
    else -> area
}

/** Sem foto, é o app que diz onde está cada palavra; quando nem ele sabe, elas são espalhadas pela caixa. */
private fun TextoDoApp.comLugarInformado(): TextoNaTela {
    val d = detalhes()
    val letra = d?.letra ?: letraEstimada(texto.texto, texto.area)
    val palavras = Regex("\\S+").findAll(texto.texto).toList()
    val informados = ArrayList<PedacoLido>()
    if (d != null) {
        var linha = 0
        var anterior: Area? = null
        for (p in palavras) for (grupo in emLinhas(p.range.mapNotNull(d.letras::getOrNull).filter { it.tamanho > 0 })) {
            if (anterior != null && grupo.meioY > anterior.base) linha++
            anterior = grupo
            informados += PedacoLido(p.value, grupo, linha, p.range.first)
        }
    }
    val pedacos = informados.ifEmpty { espalhar(palavras, texto, letra) }
    return texto.copy(area = if (informados.isEmpty()) texto.area else informados.map { it.area }.reduce(Area::com), pedacos = pedacos, letra = letra)
}

/** Uma palavra quebrada no fim da linha tem letras em dois lugares. */
private fun emLinhas(letras: List<Area>): List<Area> = letras.fold(ArrayList()) { linhas, l ->
    val ultima = linhas.lastOrNull()
    if (ultima != null && l.meioY in ultima.topo until ultima.base) linhas[linhas.lastIndex] = ultima.com(l) else linhas += l
    linhas
}

private fun espalhar(palavras: List<MatchResult>, texto: TextoNaTela, letra: Float): List<PedacoLido> {
    val a = texto.area
    val linhas = max(1, (a.altura / (letra * ENTRE_LINHAS)).roundToInt())
    val porLinha = texto.texto.length.toFloat() / linhas
    return palavras.map { p ->
        val linha = ((p.range.first + p.value.length / 2f) / porLinha).toInt().coerceIn(0, linhas - 1)
        fun x(posicao: Int) = a.esquerda + ((posicao - linha * porLinha) / porLinha * a.largura).toInt().coerceIn(0, a.largura)
        PedacoLido(p.value, Area(x(p.range.first), a.topo + a.altura * linha / linhas, x(p.range.last + 1), a.topo + a.altura * (linha + 1) / linhas), linha, p.range.first)
    }
}
