package com.inglesnatela.app.flutuante

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Para que lado o texto está encostado. */
enum class Lado { ESQUERDA, MEIO, DIREITA }

/** Quanto espaço um texto ocupa em cada tamanho de letra. */
interface Medida {
    /** Escrito em uma linha só. */
    fun largura(letra: Float): Float
    /** Quebrado em linhas dentro de [largura]. */
    fun altura(letra: Float, largura: Int): Int
}

/** O lugar e o tamanho de uma tradução; [cortado] quando nem na menor letra ela cabe inteira. */
data class Encaixe(val area: Area, val letra: Float, val lado: Lado, val cortado: Boolean)

/**
 * Encaixa a tradução em cima do texto original, que ocupa [letras] com o tamanho [letra]. O português é mais
 * comprido que o inglês: primeiro a caixa cresce para os lados, depois a letra encolhe um pouco, depois a caixa
 * desce, e só então a letra encolhe até o mínimo legível. [espaco] é o botão ou a linha em que o texto está;
 * [livre] é até onde não há nada desenhado, e [descida] diz até onde uma caixa mais larga pode descer.
 */
fun encaixar(letras: Area, letra: Float, espaco: Area, livre: Area, medida: Medida, descida: (Area) -> Int = { livre.base }): Encaixe {
    val lado = ladoDe(letras, espaco)
    val maximo = larguraMaxima(letras, livre, lado)
    // A leitura da imagem fica rente às letras; um quinto de letra a mais de altura não invade nada.
    val natural = letras.altura + (letra / 5).toInt()
    // Uma linha que cresceu só o necessário fica melhor que uma caixa que vai até a borda.
    val precisa = ceil(medida.largura(letra)).toInt() + SOBRA
    val largo = if (medida.altura(letra, letras.largura) <= natural) letras.largura else precisa.coerceIn(letras.largura, maximo)
    val larga = comLargura(letras, largo, lado)
    val embaixo by lazy { max(descida(larga), letras.base) - letras.topo }

    fun caixa(tamanho: Float, altura: Int, cortado: Boolean) = Encaixe(larga.copy(base = larga.topo + max(altura, letras.altura)), tamanho, lado, cortado)
    fun tentar(menor: Float, altura: Int): Encaixe? {
        val tamanho = maiorQueCabe(letra, letra * menor) { medida.altura(it, largo) <= altura } ?: return null
        return caixa(tamanho, min(medida.altura(tamanho, largo), altura), false)
    }
    return tentar(POUCO_MENOR, natural) ?: tentar(POUCO_MENOR, max(embaixo, natural)) ?: tentar(MINIMO, natural) ?: tentar(MINIMO, max(embaixo, natural))
        ?: caixa(letra * MINIMO, letras.altura, true)
}

/** O maior tamanho entre [menor] e [maior] que passa em [cabe], ou nada se nem o menor passa. */
private fun maiorQueCabe(maior: Float, menor: Float, cabe: (Float) -> Boolean): Float? {
    if (cabe(maior)) return maior
    if (!cabe(menor)) return null
    var bom = menor
    var ruim = maior
    repeat(6) { val meio = (bom + ruim) / 2; if (cabe(meio)) bom = meio else ruim = meio }
    return bom
}

/** No meio de um botão, ou encostado em um dos lados da linha. */
private fun ladoDe(letras: Area, espaco: Area): Lado {
    val antes = letras.esquerda - espaco.esquerda
    val depois = espaco.direita - letras.direita
    val folga = espaco.largura / 20
    return when {
        antes + depois <= folga -> Lado.ESQUERDA
        abs(antes - depois) <= folga && antes > folga -> Lado.MEIO
        antes > folga * 2 && depois < antes / 4 -> Lado.DIREITA
        else -> Lado.ESQUERDA
    }
}

private fun larguraMaxima(letras: Area, livre: Area, lado: Lado): Int {
    val esquerda = max(0, letras.esquerda - livre.esquerda)
    val direita = max(0, livre.direita - letras.direita)
    return letras.largura + when (lado) { Lado.ESQUERDA -> direita; Lado.DIREITA -> esquerda; Lado.MEIO -> 2 * min(esquerda, direita) }
}

private fun comLargura(letras: Area, largura: Int, lado: Lado): Area {
    val mais = largura - letras.largura
    return when (lado) {
        Lado.ESQUERDA -> letras.copy(direita = letras.direita + mais)
        Lado.DIREITA -> letras.copy(esquerda = letras.esquerda - mais)
        Lado.MEIO -> letras.copy(esquerda = letras.esquerda - mais / 2, direita = letras.esquerda - mais / 2 + largura)
    }
}

private const val SOBRA = 2
private const val POUCO_MENOR = 0.8f
private const val MINIMO = 0.6f

// --- O tamanho da letra original ---

/** O tamanho da letra e a área das linhas inteiras de um texto, do alto da primeira ao pé da última. */
class LinhasDoTexto(val area: Area, val letra: Float)

/**
 * A leitura da imagem devolve caixas rentes às letras: "summer" fica mais baixa que "Loading" escrita no mesmo
 * tamanho. Sabendo quais letras sobem e quais descem dá para achar o tamanho e a linha onde elas se apoiam.
 */
fun linhasDoTexto(t: TextoNaTela): LinhasDoTexto {
    t.letra?.let { return LinhasDoTexto(t.area, it) }
    if (t.pedacos.isEmpty()) return LinhasDoTexto(t.area, letraEstimada(t.texto, t.area))
    val linhas = t.pedacos.groupBy { it.linha }.toSortedMap().values.map { l -> l.map { it.area }.reduce(Area::com) to l.joinToString("") { it.texto } }
    fun sobe(texto: String) = if (texto.any { it.isUpperCase() || it.isDigit() || it in "bdfhijkltíìáéóúâêôãõà|/()[]{}!?$%&\"'" }) SOBE else SO_O_CORPO
    fun desce(texto: String) = if (texto.any { it in "gjpqyçQ,;()[]{}|\$_" }) DESCE else 0f
    val letra = linhas.map { (a, texto) -> a.altura / (sobe(texto) + desce(texto)) }.sorted().let { it[it.size / 2] }
    val alto = linhas.first().let { (a, texto) -> a.base - (desce(texto) + ALTO) * letra }
    val pe = linhas.last().let { (a, texto) -> a.base + (PE - desce(texto)) * letra }
    return LinhasDoTexto(Area(t.area.esquerda, alto.roundToInt(), t.area.direita, pe.roundToInt()), letra)
}

/** Quanto cada parte da letra ocupa, em relação ao tamanho dela, nas letras comuns de tela. */
private const val SOBE = 0.73f
private const val SO_O_CORPO = 0.53f
private const val DESCE = 0.21f
private const val ALTO = 0.93f
private const val PE = 0.25f
