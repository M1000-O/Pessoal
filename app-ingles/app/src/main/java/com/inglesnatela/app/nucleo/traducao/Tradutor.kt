package com.inglesnatela.app.nucleo.traducao

import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.texto.TipoDeToken
import com.inglesnatela.app.nucleo.texto.Token
import com.inglesnatela.app.nucleo.texto.acertarNumeros
import com.inglesnatela.app.nucleo.texto.chave
import com.inglesnatela.app.nucleo.texto.separarFrases
import com.inglesnatela.app.nucleo.texto.tokenizar

/** As listas de correção, lidas de assets uma vez só. */
class Camadas(ler: (nome: String) -> String) {
    val nomes: Set<String> = lerLista(ler("curadoria/nomes.txt")).mapTo(HashSet()) { chave(it[0]) }
    val botoes = Glossario(ler("curadoria/botoes.txt"))
    val frases = Glossario(ler("curadoria/frases.txt"))
    val abreviacoes = mapOf(
        Lingua.EN to Abreviacoes(ler("curadoria/abreviacoes_en.txt")),
        Lingua.PT to Abreviacoes(ler("curadoria/abreviacoes_pt.txt")),
    )
    val expressoes = mapOf(
        Lingua.EN to Expressoes(ler("curadoria/expressoes_en.txt"), VerbosIngleses),
        Lingua.PT to Expressoes(ler("curadoria/expressoes_pt.txt"), VerbosPortugueses(ler("portugues/conjugacoes.tsv"))),
    )
    val brasileiro = Brasileiro(ler)
}

/**
 * Traduz textos passando por camadas: o que tem tradução certa sai pronto, e o resto vai
 * ao motor já sem gíria nem expressão, e volta com jeito brasileiro.
 */
class Tradutor(private val motor: Motor, private val camadas: Camadas, private val prontas: FrasesProntas? = null) {
    private val memoria = object : LinkedHashMap<Pair<Lingua, String>, Traducao>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<Lingua, String>, Traducao>) = size > LEMBRADAS
    }

    fun traduzir(textos: List<String>, de: Lingua): List<Traducao> {
        val novos = synchronized(memoria) { textos.distinct().filter { de to it !in memoria } }
        val feitos = fazer(novos, de)
        return synchronized(memoria) {
            for (t in feitos) memoria[de to t.original] = t
            val agora = feitos.associateBy { it.original }
            textos.map { agora[it] ?: memoria.getValue(de to it) }
        }
    }

    /**
     * Traduz uma tela cheia de cima para baixo, em grupos de [parte] textos, para os
     * primeiros aparecerem logo. Para quando [continuar] responde não.
     */
    fun emPartes(textos: List<String>, de: Lingua, parte: Int, continuar: () -> Boolean = { true }, aoFicarPronta: (Int, Traducao) -> Unit) {
        for ((grupo, lista) in textos.chunked(parte).withIndex()) {
            if (!continuar()) return
            traduzir(lista, de).forEachIndexed { i, t -> aoFicarPronta(grupo * parte + i, t) }
        }
    }

    /** Traduz um texto de qualquer tamanho. Os longos vão em blocos, e [aoAvancar] recebe o que já ficou pronto. */
    fun inteiro(texto: String, de: Lingua, continuar: () -> Boolean = { true }, aoAvancar: (Traducao) -> Unit = {}): Traducao {
        val blocos = emBlocos(texto)
        if (blocos.size <= 1) return traduzir(listOf(texto), de).single()
        val prontas = ArrayList<Traducao>()
        fun juntar() = Traducao(
            texto, prontas.withIndex().joinToString("") { (i, t) -> blocos[i].antes + t.traduzido + if (i == blocos.lastIndex) texto.substring(blocos[i].fim) else "" },
            de, de.oposta, Origem.MOTOR, prontas.flatMap { it.expressoes }.distinctBy { it.nome },
        )
        emPartes(blocos.map { it.texto }, de, PARTE, continuar) { i, t ->
            prontas += t
            if (i % PARTE == PARTE - 1) aoAvancar(juntar())
        }
        return juntar()
    }

    /** Um pedaço de um texto longo e o que há entre ele e o anterior. */
    private class Bloco(val antes: String, val texto: String, val fim: Int)

    /** Cada linha é um bloco; as muito compridas são divididas entre uma frase e outra. */
    private fun emBlocos(texto: String): List<Bloco> {
        if (texto.length <= BLOCO) return listOf(Bloco("", texto, texto.length))
        val blocos = ArrayList<Bloco>()
        var ate = 0
        var frases = separarFrases(texto)
        while (frases.isNotEmpty()) {
            val inicio = frases.first().inicio
            var n = 1
            while (n < frases.size && frases[n].fim - inicio <= BLOCO && '\n' !in texto.substring(frases[n - 1].fim, frases[n].inicio)) n++
            val fim = frases[n - 1].fim
            blocos += Bloco(texto.substring(ate, inicio), texto.substring(inicio, fim), fim)
            ate = fim
            frases = frases.drop(n)
        }
        return blocos
    }

    /** Um pedaço da resposta: ou já está [pronto], ou [paraOMotor] ainda precisa ser traduzido. */
    private class Trecho(val antes: String, val depois: String, var pronto: String?, val paraOMotor: String = "", val caixaAlta: Boolean = false)

    private class Obra(val original: String, val trechos: List<Trecho>, val origem: Origem, val expressoes: List<ExpressaoAchada> = emptyList(), val outras: List<String> = emptyList())

    private fun fazer(textos: List<String>, de: Lingua): List<Traducao> {
        val obras = textos.map { planejar(it, de) }
        val pendentes = obras.flatMap { it.trechos }.filter { it.pronto == null }
        val saidas = if (pendentes.isEmpty()) emptyList() else motor.traduzir(pendentes.map { it.paraOMotor }, de)
        pendentes.forEachIndexed { i, t -> t.pronto = acabar(t, saidas[i], de) }
        return obras.map { o ->
            Traducao(o.original, o.trechos.joinToString("") { it.antes + it.pronto + it.depois }, de, de.oposta, o.origem, o.expressoes, o.outras)
        }
    }

    // --- Antes do motor ---

    private fun planejar(texto: String, de: Lingua): Obra {
        fun pronta(resposta: String, origem: Origem, antes: String = "", depois: String = "", outras: List<String> = emptyList()) =
            Obra(texto, listOf(Trecho(antes, depois, resposta)), origem, outras = outras)

        val tokens = tokenizar(texto)
        if (tokens.none { it.tipo == TipoDeToken.PALAVRA } || chave(texto) in camadas.nomes) return pronta(texto, Origem.IGUAL)
        val (inicio, fim) = semEnfeites(texto, tokens)
        val miolo = texto.substring(inicio, fim)
        val antes = texto.substring(0, inicio)
        val depois = texto.substring(fim)
        if (chave(miolo) in camadas.nomes) return pronta(texto, Origem.IGUAL)
        camadas.botoes.procurar(miolo, de).ifEmpty { null }?.let { return pronta(it[0], Origem.GLOSSARIO, antes, depois, it.drop(1)) }
        camadas.frases.procurar(miolo, de).ifEmpty { null }?.let { return pronta(it[0], Origem.FRASE_PRONTA, antes, depois, it.drop(1)) }
        prontas?.procurar(miolo, de)?.ifEmpty { null }?.let {
            val solta = tokenizar(miolo).count { t -> t.tipo == TipoDeToken.PALAVRA } == 1
            return pronta(comCaixaDe(miolo, it[0]), if (solta) Origem.DICIONARIO else Origem.FRASE_PRONTA, antes, depois, it.drop(1))
        }

        val trechos = ArrayList<Trecho>()
        val expressoes = ArrayList<ExpressaoAchada>()
        var ate = 0
        val frases = separarFrases(miolo)
        for ((i, frase) in frases.withIndex()) {
            val espaco = (if (i == 0) antes else "") + miolo.substring(ate, frase.inicio)
            ate = frase.fim
            val fimDaFrase = if (i == frases.lastIndex) miolo.substring(ate) + depois else ""
            trechos += planejarFrase(frase.texto, de, espaco, fimDaFrase, expressoes)
        }
        return Obra(texto, trechos, if (trechos.all { it.pronto != null }) Origem.FRASE_PRONTA else Origem.MOTOR, expressoes)
    }

    private fun planejarFrase(frase: String, de: Lingua, espaco: String, fim: String, expressoes: MutableList<ExpressaoAchada>): Trecho {
        if (tokenizar(frase).none { it.tipo == TipoDeToken.PALAVRA }) return Trecho(espaco, fim, frase)
        (camadas.frases.procurar(frase, de).firstOrNull() ?: camadas.botoes.procurar(frase, de).firstOrNull())?.let { return Trecho(espaco, fim, it) }
        val caixaAlta = frase.tudoMaiusculo() && ' ' in frase
        val normal = if (caixaAlta) emMinusculas(frase) else frase
        val aberta = camadas.abreviacoes.getValue(de).abrir(normal)
        val simples = camadas.expressoes.getValue(de).simplificar(aberta.texto)
        expressoes += simples.expressoes
        fun caixa(t: String) = if (caixaAlta) t.uppercase() else t
        return Trecho(espaco + caixa(aberta.antes), caixa(aberta.depois) + fim, if (simples.texto.isBlank()) "" else null, simples.texto, caixaAlta)
    }

    /** Emoji, marcador de lista e aspas em volta do texto não vão para o tradutor. */
    private fun semEnfeites(texto: String, tokens: List<Token>): Pair<Int, Int> {
        fun enfeite(t: Token) = t.tipo == TipoDeToken.EMOJI || t.tipo == TipoDeToken.OUTRO && t.texto[0] !in PONTUACAO
        var a = 0
        var b = tokens.lastIndex
        while (a < b && enfeite(tokens[a])) a++
        while (b > a && enfeite(tokens[b])) b--
        if (b - a >= 2 && tokens[a].texto in ASPAS && tokens[b].texto == ASPAS[tokens[a].texto] && tokens.subList(a + 1, b).none { it.texto in ASPAS || it.texto in ASPAS.values }) { a++; b-- }
        return tokens[a].inicio to tokens[b].fim
    }

    /** "THE BEST DAY I HAD" vira "The best day I had" para o motor entender melhor. */
    private fun emMinusculas(frase: String): String =
        frase.lowercase().replace(Regex("\\bi\\b"), "I").let { t -> t.indexOfFirst(Char::isLetter).let { i -> t.substring(0, i) + t.substring(i).comMaiuscula() } }

    private fun comCaixaDe(origem: String, resposta: String): String = when {
        origem.tudoMaiusculo() -> resposta.uppercase()
        origem.first().isUpperCase() -> resposta.comMaiuscula()
        else -> resposta
    }

    // --- Depois do motor ---

    private fun acabar(t: Trecho, saida: String, de: Lingua): String {
        val fonte = t.paraOMotor
        var s = if (protegidos(fonte).all { conta(saida, it) >= conta(fonte, it) }) saida else emVoltaDosProtegidos(fonte, de)
        s = acertarNumeros(fonte, s, de.oposta)
        if (de == Lingua.EN) s = camadas.brasileiro.ajustar(s, fonte)
        // O motor às vezes tira o sujeito e esquece a maiúscula: "They haul" volta "transportam".
        if (fonte.firstOrNull { it.isLetter() }?.isUpperCase() == true && s.firstOrNull()?.isLowerCase() == true) s = s.comMaiuscula()
        return if (t.caixaAlta) s.uppercase() else s
    }

    private fun protegidos(texto: String): List<String> = tokenizar(texto).filter { it.tipo in INTOCAVEIS }.map { it.texto }

    private fun conta(texto: String, parte: String): Int = texto.split(parte).size - 1

    /** Quando o motor estraga um link ou emoji, traduz só o que está em volta dele. */
    private fun emVoltaDosProtegidos(fonte: String, de: Lingua): String {
        val saida = StringBuilder()
        var ate = 0
        fun texto(pedaco: String) {
            val miolo = pedaco.trim()
            if (miolo.none(Char::isLetter)) { saida.append(pedaco); return }
            val inicio = pedaco.indexOf(miolo)
            saida.append(pedaco, 0, inicio).append(motor.traduzir(listOf(miolo), de).single()).append(pedaco, inicio + miolo.length, pedaco.length)
        }
        for (t in tokenizar(fonte)) if (t.tipo in INTOCAVEIS) {
            texto(fonte.substring(ate, t.inicio))
            saida.append(t.texto)
            ate = t.fim
        }
        texto(fonte.substring(ate))
        return saida.toString()
    }

    private companion object {
        const val LEMBRADAS = 4000
        const val BLOCO = 300
        const val PARTE = 3
        const val PONTUACAO = ".!?…,;:()[]\"'“”‘’«»%$€£¢°&/-–—+"
        val INTOCAVEIS = setOf(TipoDeToken.LINK, TipoDeToken.MENCAO, TipoDeToken.EMOJI)
        val ASPAS = mapOf("\"" to "\"", "“" to "”", "'" to "'", "‘" to "’", "«" to "»", "(" to ")", "[" to "]")
    }
}
