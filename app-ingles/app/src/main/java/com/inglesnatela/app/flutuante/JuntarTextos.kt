package com.inglesnatela.app.flutuante

import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.idioma.DetectorDeIdioma
import com.inglesnatela.app.nucleo.texto.TipoDeToken
import com.inglesnatela.app.nucleo.texto.Token
import com.inglesnatela.app.nucleo.texto.chave
import com.inglesnatela.app.nucleo.texto.separarFrases
import com.inglesnatela.app.nucleo.texto.tokenizar
import kotlin.math.max
import kotlin.math.min

/** Um retângulo da tela, em pontos. [direita] e [base] já ficam do lado de fora. */
data class Area(val esquerda: Int, val topo: Int, val direita: Int, val base: Int) {
    val largura get() = direita - esquerda
    val altura get() = base - topo
    val meioX get() = (esquerda + direita) / 2
    val meioY get() = (topo + base) / 2
    val tamanho get() = if (largura <= 0 || altura <= 0) 0L else largura.toLong() * altura

    fun com(o: Area) = Area(min(esquerda, o.esquerda), min(topo, o.topo), max(direita, o.direita), max(base, o.base))
    fun cruzada(o: Area) = Area(max(esquerda, o.esquerda), max(topo, o.topo), min(direita, o.direita), min(base, o.base))
    fun folgada(quanto: Int) = Area(esquerda - quanto, topo - quanto, direita + quanto, base + quanto)
    fun contem(x: Int, y: Int) = x in esquerda until direita && y in topo until base
    /** Quanto de [o] está aqui dentro, de 0 a 1. */
    fun cobre(o: Area) = if (o.tamanho == 0L) 0f else cruzada(o).tamanho.toFloat() / o.tamanho
    /** Distância até o ponto; 0 quando ele está dentro. */
    fun distancia(x: Int, y: Int) = max(max(esquerda - x, x - direita + 1), max(topo - y, y - base + 1)).coerceAtLeast(0)
}

enum class OrigemDoTexto { APP, IMAGEM }

/**
 * Uma palavra com o lugar dela na tela. [posicao] é onde ela começa no texto, ou -1 quando ainda não se sabe.
 * [certeza] vai de 0 a 1: é o quanto a leitura da imagem acredita no que leu.
 */
data class PedacoLido(val texto: String, val area: Area, val linha: Int, val posicao: Int = -1, val certeza: Float = 1f)

/** Um texto que está na tela. */
data class TextoNaTela(
    val texto: String,
    /** Onde estão as letras. */
    val area: Area,
    val origem: OrigemDoTexto,
    /** Vazio quando não se sabe o lugar de cada palavra. */
    val pedacos: List<PedacoLido> = emptyList(),
    /** Até onde a tradução pode crescer: o botão ou a linha inteira em que o texto está. */
    val espaco: Area = area,
    /** É a descrição de um desenho: só vale se as letras estiverem mesmo na tela. */
    val soSeVisivel: Boolean = false,
    /** Tamanho da letra em pontos, quando o app informa. */
    val letra: Float? = null,
)

/**
 * Junta o texto que os apps informam ([nos]) com o que foi lido na imagem da tela ([imagem]).
 *
 * O app escreve certo, mas também informa o que está escondido; a imagem mostra o que se vê, mas troca letras.
 * Vale o texto do app que a imagem confirma, com o lugar das letras na imagem; o que só está na imagem entra
 * também. Sem imagem vale só o do app. Nada do que está em [proibidas] (senhas, teclado) passa.
 * [temDesenho] diz se há alguma coisa desenhada num lugar em que a imagem não leu letra nenhuma.
 */
fun juntarTextos(nos: List<TextoNaTela>, imagem: List<TextoNaTela>?, proibidas: List<Area> = emptyList(), temDesenho: (Area) -> Boolean = { false }): List<TextoNaTela> {
    fun proibida(a: Area) = proibidas.any { it.contem(a.meioX, a.meioY) }
    val doApp = semRepetidos(nos.filter { it.area.tamanho > 0 && it.texto.any(Char::isLetterOrDigit) && !proibida(it.area) })
    val juntos = if (imagem == null) doApp.filter { !it.soSeVisivel } else {
        val lidas = imagem.flatMapIndexed { bloco, t -> t.pedacos.map { Lida(it, bloco) } }.filter { !proibida(it.pedaco.area) }
        // Do menor para o maior: a palavra é do texto mais próximo dela, não da caixa que envolve tudo.
        val confirmados = doApp.sortedBy { it.area.tamanho }.mapNotNull { confirmar(it, lidas, temDesenho) }
        confirmados + lidas.filter { !it.usada }.groupBy { it.bloco }.values.flatMap(::soDaImagem)
    }
    return juntos.sortedWith(compareBy({ it.area.topo }, { it.area.esquerda }))
}

private class Lida(val pedaco: PedacoLido, val bloco: Int) {
    var usada = false
    val forma = forma(pedaco.texto)
}

/** De uma caixa e dos textos dentro dela que dizem o mesmo fica um lado só: as partes, se elas dizem tudo, ou a caixa inteira. */
private fun semRepetidos(nos: List<TextoNaTela>): List<TextoNaTela> {
    val chaves = nos.map { chave(it.texto) }
    val fora = HashSet<Int>()
    // Da maior para a menor: quem está em uma caixa que já saiu ainda pode valer.
    for (i in nos.indices.sortedByDescending { nos[it].area.tamanho }) if (i !in fora) {
        val dentro = nos.indices.filter { j -> j != i && nos[i].area.cobre(nos[j].area) > 0.9f && (nos[j].area.tamanho < nos[i].area.tamanho || nos[j].area == nos[i].area && j > i) && chaves[j].isNotEmpty() && chaves[j] in chaves[i] }
        if (dentro.sumOf { chaves[it].length } >= chaves[i].length * 0.8f) fora += i else if (!nos[i].soSeVisivel) fora += dentro
    }
    return nos.filterIndexed { i, _ -> i !in fora }
}

private fun confirmar(no: TextoNaTela, lidas: List<Lida>, temDesenho: (Area) -> Boolean): TextoNaTela? {
    val perto = no.area.folgada(4)
    val todas = lidas.filter { perto.contem(it.pedaco.area.meioX, it.pedaco.area.meioY) }
    if (todas.isEmpty()) return no.takeIf { !it.soSeVisivel && temDesenho(it.area) }
    val dentro = todas.filter { !it.usada && it.forma.isNotEmpty() }
    val palavras = tokenizar(no.texto).filter { it.texto.any(Char::isLetterOrDigit) }
    val formas = palavras.map { forma(it.texto) }
    val pares = alinhar(dentro.map { it.forma }, formas)
    val achadas = pares.sumOf { formas[it.second].length }
    if (achadas == 0 || achadas < dentro.sumOf { it.forma.length } * 0.6f && achadas < formas.sumOf { it.length } * 0.6f) {
        // Letra enfeitada sai toda errada na leitura, mas no conjunto ainda lembra o texto do app.
        val lido = dentro.joinToString("") { it.forma }
        val certo = formas.joinToString("")
        if (lido.length < 4 || dentro.size != palavras.size || distancia(lido, certo) > maxOf(lido.length, certo.length) * 0.45f) return null
        return no.comPalavras(dentro.zip(palavras), 0, no.texto.length, dentro)
    }

    // De um parágrafo que passa da borda da tela, ficam as frases que aparecem.
    val vistas = pares.mapTo(HashSet()) { it.second }
    val frases = separarFrases(no.texto).map { f -> f to palavras.indices.filter { palavras[it].inicio >= f.inicio && palavras[it].fim <= f.fim } }
    fun visto(indices: List<Int>) = indices.filter { it in vistas }.sumOf { formas[it].length }.toFloat() / indices.sumOf { formas[it].length }.coerceAtLeast(1)
    val aparecem = frases.filter { visto(it.second) >= 0.5f }.ifEmpty { listOfNotNull(frases.maxByOrNull { visto(it.second) }) }
    val inicio = aparecem.minOf { it.first.inicio }
    val fim = aparecem.maxOf { it.first.fim }

    val certas = pares.map { (l, p) -> dentro[l] to palavras[p] }.filter { (_, p) -> p.inicio >= inicio && p.fim <= fim }.ifEmpty { return null }
    return no.comPalavras(certas, inicio, fim, dentro)
}

/** O pedaço do texto de [inicio] a [fim], com o lugar de cada palavra tirado da imagem. */
private fun TextoNaTela.comPalavras(certas: List<Pair<Lida, Token>>, inicio: Int, fim: Int, dentro: List<Lida>): TextoNaTela {
    val letras = certas.map { it.first.pedaco.area }.reduce(Area::com)
    // O que ficou no meio das letras é a mesma escrita, mal lida.
    for (l in dentro) if (letras.contem(l.pedaco.area.meioX, l.pedaco.area.meioY)) l.usada = true
    return copy(
        texto = texto.substring(inicio, fim), area = letras, espaco = area.com(letras),
        pedacos = certas.map { (l, p) -> PedacoLido(p.texto, l.pedaco.area, l.pedaco.linha, p.inicio - inicio) },
    )
}

/** O que sobrou de um bloco da imagem, uma parte para cada grupo de linhas que formam uma frase corrida. */
private fun soDaImagem(bloco: List<Lida>): List<TextoNaTela> {
    val linhas = bloco.groupBy { it.pedaco.linha }.toSortedMap()
    val areas = linhas.mapValues { (_, l) -> l.map { it.pedaco.area }.reduce(Area::com) }
    val largura = areas.values.maxOf { it.largura }
    val partes = ArrayList<ArrayList<List<Lida>>>()
    var anterior: Int? = null
    for ((n, linha) in linhas) {
        // Se a primeira palavra desta linha cabia na de cima, quem escreveu quis separar as duas.
        val cabia = anterior != null && linha.first().pedaco.area.let { it.largura + it.altura / 2 } <= largura - areas.getValue(anterior).largura
        if (anterior == null || n != anterior + 1 || cabia) partes += ArrayList<List<Lida>>()
        partes.last() += linha
        anterior = n
    }
    return partes.map { parte ->
        val texto = StringBuilder()
        val pedacos = ArrayList<PedacoLido>()
        for (l in parte.flatten()) {
            val p = l.pedaco
            val ultimo = pedacos.lastOrNull()
            // "inter-" no fim de uma linha e "national" na outra são uma palavra só.
            if (ultimo != null && p.linha != ultimo.linha && ultimo.texto.length > 2 && ultimo.texto.endsWith('-') && p.texto.first().isLowerCase()) {
                val inteira = ultimo.texto.dropLast(1) + p.texto
                texto.setLength(ultimo.posicao)
                texto.append(inteira)
                pedacos[pedacos.lastIndex] = ultimo.copy(texto = inteira)
                pedacos += p.copy(texto = inteira, posicao = ultimo.posicao)
            } else {
                if (texto.isNotEmpty()) texto.append(' ')
                pedacos += p.copy(posicao = texto.length)
                texto.append(p.texto)
            }
        }
        TextoNaTela(texto.toString(), pedacos.map { it.area }.reduce(Area::com), OrigemDoTexto.IMAGEM, pedacos)
    }.filter { t -> t.texto.count(Char::isLetter) >= 2 && t.pedacos.sumOf { it.certeza.toDouble() } / t.pedacos.size >= CERTEZA_MINIMA }
}

/** Abaixo disso o mais comum é um desenho lido como se fosse letra. */
private const val CERTEZA_MINIMA = 0.5

/** A palavra sem acento, maiúscula nem as letras que a leitura de imagem costuma trocar: "lllinois" e "Illinois" dão o mesmo. */
private fun forma(palavra: String): String = buildString {
    for (c in chave(palavra)) when (c) {
        'l', '1', '|', '!' -> append('i')
        '0' -> append('o')
        '5' -> append('s')
        else -> if (c.isLetterOrDigit()) append(c)
    }
}

/**
 * Casa as palavras lidas com as do texto, na ordem. Devolve pares (lida, do texto).
 *
 * O que está na tela é um trecho seguido do texto. Por isso pular palavras entre duas que casam custa pontos,
 * e o trecho escolhido é o que soma mais: em um texto comprido as mesmas palavras aparecem em muitos lugares.
 */
private fun alinhar(lidas: List<String>, texto: List<String>): List<Pair<Int, Int>> {
    // Cada palavra diferente é comparada uma vez só: um livro inteiro pode estar em um texto.
    val lugares = texto.indices.groupBy { texto[it] }
    val porPalavra = lidas.distinct().associateWith { lida ->
        IntArray(texto.size).also { for ((p, onde) in lugares) if (parecidas(lida, p)) for (t in onde) it[t] = 2 * lida.length + if (lida == p) 2 else 0 }
    }
    val pontos = lidas.map(porPalavra::getValue)
    val melhor = Array(lidas.size + 1) { IntArray(texto.size + 1) }
    var l = 0
    var t = 0
    for (i in lidas.indices.reversed()) for (j in texto.indices.reversed()) {
        val casando = if (pontos[i][j] > 0) melhor[i + 1][j + 1] + pontos[i][j] else 0
        melhor[i][j] = maxOf(casando, melhor[i + 1][j] - LIDA_PULADA, melhor[i][j + 1] - DO_TEXTO_PULADA, 0)
        if (melhor[i][j] >= melhor[l][t]) { l = i; t = j }
    }
    val pares = ArrayList<Pair<Int, Int>>()
    while (melhor[l][t] > 0) when (melhor[l][t]) {
        if (pontos[l][t] > 0) melhor[l + 1][t + 1] + pontos[l][t] else -1 -> pares += l++ to t++
        melhor[l][t + 1] - DO_TEXTO_PULADA -> t++
        else -> l++
    }
    return pares
}

private const val LIDA_PULADA = 1
private const val DO_TEXTO_PULADA = 2

/** Iguais, ou com um erro de leitura a cada quatro letras. */
private fun parecidas(a: String, b: String): Boolean {
    if (a == b) return a.isNotEmpty()
    val maior = max(a.length, b.length)
    if (maior < 4) return false
    val folga = maior / 4
    return maior - min(a.length, b.length) <= folga && distancia(a, b) <= folga
}

/** Quantas letras é preciso trocar, pôr ou tirar para uma palavra virar a outra. */
private fun distancia(a: String, b: String): Int {
    var linha = IntArray(b.length + 1) { it }
    for (i in a.indices) {
        val nova = IntArray(b.length + 1)
        nova[0] = i + 1
        for (j in b.indices) nova[j + 1] = minOf(linha[j + 1] + 1, nova[j] + 1, linha[j] + if (a[i] == b[j]) 0 else 1)
        linha = nova
    }
    return linha[b.length]
}

// --- Uma palavra só ---

/** Uma palavra que dá para tocar: a frase onde ela está e em que posição. */
data class PalavraNaTela(val texto: String, val area: Area, val frase: String, val posicao: Int)

fun palavrasDaTela(textos: List<TextoNaTela>): List<PalavraNaTela> = textos.flatMap { t ->
    val palavras = tokenizar(t.texto).filter { it.tipo == TipoDeToken.PALAVRA }
    // Todas as palavras de uma linha têm a mesma altura, tenham ou não letra comprida.
    val linhas = t.pedacos.groupBy({ it.linha }, { it.area }).mapValues { (_, areas) -> areas.reduce(Area::com) }
    var ate = 0
    t.pedacos.flatMap { p ->
        val linha = linhas.getValue(p.linha)
        val inicio = if (p.posicao >= 0) p.posicao else t.texto.indexOf(p.texto, ate).coerceAtLeast(ate)
        ate = min(inicio + p.texto.length, t.texto.length)
        val daqui = palavras.filter { it.inicio < ate && it.fim > inicio }
        // "and/or" foi lido como um pedaço só: cada palavra fica com a sua parte da largura.
        fun x(posicao: Int) = p.area.esquerda + p.area.largura * (posicao.coerceIn(inicio, ate) - inicio) / (ate - inicio).coerceAtLeast(1)
        daqui.map { PalavraNaTela(it.texto, Area(x(it.inicio), linha.topo, x(it.fim), linha.base), t.texto, it.inicio) }
    }
}

/** A palavra embaixo do dedo. O dedo erra por pouco: vale a mais próxima até [folga] pontos de distância. */
fun palavraEm(x: Int, y: Int, palavras: List<PalavraNaTela>, folga: Int): PalavraNaTela? =
    palavras.minWithOrNull(compareBy({ it.area.distancia(x, y) }, { it.area.tamanho }))?.takeIf { it.area.distancia(x, y) <= folga }

// --- Para que lado traduzir ---

/** De que língua traduzir e quais textos estão nela. */
class Direcao(val de: Lingua, val linguas: List<Lingua>) {
    val traduz = linguas.map { it == de }
}

/**
 * Se a tela tem inglês, só ele é traduzido; uma palavra perdida em inglês numa tela em português não conta.
 * Toda em português, vai para o inglês. Devolve null quando não há nenhuma das duas línguas.
 */
fun escolherDirecao(textos: List<TextoNaTela>, detector: DetectorDeIdioma, inverter: Boolean): Direcao? {
    val linguas = detector.detectarTela(textos.map { it.texto })
    fun letras(de: Lingua) = textos.indices.filter { linguas[it] == de }.sumOf { i -> textos[i].texto.count(Char::isLetter) }
    val en = letras(Lingua.EN)
    val pt = letras(Lingua.PT)
    if (en + pt == 0) return null
    val temFrase = textos.indices.any { i -> linguas[i] == Lingua.EN && tokenizar(textos[i].texto).count { it.tipo == TipoDeToken.PALAVRA } >= 4 }
    val natural = if (en > 0 && (temFrase || en >= (en + pt) * 0.15f)) Lingua.EN else Lingua.PT
    return Direcao(if (inverter) natural.oposta else natural, linguas)
}
