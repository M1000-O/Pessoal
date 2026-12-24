package com.inglesnatela.app.nucleo.traducao

import com.inglesnatela.app.nucleo.texto.TipoDeToken
import com.inglesnatela.app.nucleo.texto.tokenizar

/**
 * Uma expressão encontrada: como estava no [texto], o [nome] dela no dicionário, o [sentido] na outra
 * língua e uma frase de [exemplo]. [palavras] diz onde estão, na frase, as palavras que são só dela.
 * [certa] é falso para as que também podem ser lidas ao pé da letra, como "turn down".
 */
data class ExpressaoAchada(val texto: String, val nome: String, val sentido: String, val exemplo: String? = null, val palavras: List<IntRange> = emptyList(), val certa: Boolean = true)

/**
 * Troca expressões pelo sentido antes de traduzir. Ao pé da letra, "raining cats and dogs"
 * sairia "chovendo gatos e cães"; como "raining very hard", sai certo.
 *
 * O formato dos padrões está explicado no começo de assets/curadoria/expressoes_en.txt.
 */
class Expressoes(private val lista: String, private val verbos: Verbos) {
    class Simplificada(val texto: String, val expressoes: List<ExpressaoAchada>)

    private sealed interface Peca
    private class Fixa(val palavra: String) : Peca
    private class DeVerbo(val verbo: String, val formas: Set<String>) : Peca
    private class Grupo(val alternativas: List<List<String>>, val opcional: Boolean) : Peca
    private data object Livre : Peca
    private data object Posse : Peca
    private data object Infinitivo : Peca
    private data object Reflexivo : Peca
    private data object Fim : Peca

    private class Padrao(val pecas: List<Peca>, val simples: String?, val sentido: String, val exemplo: String?)
    private class Palavra(val texto: String, val inicio: Int, val fim: Int, val sinal: Boolean) {
        val chave = texto.lowercase().replace('’', '\'')
    }

    /** O que cada lacuna do padrão pegou na frase. */
    private data class Achado(val fim: Int = 0, val livres: List<IntRange> = emptyList(), val posse: Int = -1, val verbo: Int = -1, val lemas: Map<Int, String> = emptyMap(), val grupos: List<IntRange> = emptyList(), val reflexivo: Int = -1, val fixas: List<Int> = emptyList(), val meio: Int = -1)
    private class Casamento(val padrao: Padrao, val inicio: Int, val achado: Achado)

    private val porInicio = HashMap<String, MutableList<Padrao>>()

    init {
        for (campos in lerLista(lista)) {
            val (molde, simples, sentido) = campos
            val padrao = Padrao(compilar(molde), simples.takeIf { it != "=" }, sentido, campos.getOrNull(3))
            for (palavra in inicios(padrao.pecas)) porInicio.getOrPut(palavra) { ArrayList() } += padrao
        }
    }

    /** Todas as expressões da lista que têm frase de exemplo, com o nome de dicionário. */
    val paraEstudar: List<ExpressaoAchada> by lazy {
        lerLista(lista).mapNotNull { it.getOrNull(3) }.mapNotNull { exemplo -> simplificar(exemplo).expressoes.firstOrNull { it.exemplo == exemplo } }
    }

    fun simplificar(frase: String): Simplificada {
        val palavras = separar(frase)
        val todos = palavras.indices.flatMap { i ->
            porInicio[palavras[i].chave].orEmpty().mapNotNull { p -> casar(p.pecas, 0, palavras, i, Achado())?.let { Casamento(p, i, it) } }
        }
        if (todos.isEmpty()) return Simplificada(frase, emptyList())
        // A expressão com mais palavras certas vence; depois, a mais comprida.
        val usadas = BooleanArray(palavras.size)
        val escolhidos = todos.sortedWith(compareByDescending<Casamento> { it.achado.fixas.size }.thenByDescending { it.achado.fim - it.inicio }).filter { c ->
            val livre = (c.inicio until c.achado.fim).none { usadas[it] }
            if (livre) for (i in c.inicio until c.achado.fim) usadas[i] = true
            livre
        }.sortedBy { it.inicio }

        val saida = StringBuilder()
        var ate = 0
        for (c in escolhidos) {
            val de = palavras[c.inicio].inicio
            val fim = palavras[c.achado.fim - 1].fim
            saida.append(frase, ate, de)
            var nova = c.padrao.simples?.let { escrever(it, c, palavras, frase) } ?: frase.substring(de, fim)
            if (frase[de].isUpperCase() && palavras[c.inicio].chave != "i") nova = nova.comMaiuscula()
            if (saida.isNotEmpty() && saida.last().isLetterOrDigit() && nova.first() != '\'') saida.append(' ')
            saida.append(nova)
            ate = fim
        }
        saida.append(frase, ate, frase.length)
        return Simplificada(saida.toString(), escolhidos.map { c ->
            ExpressaoAchada(frase.substring(palavras[c.inicio].inicio, palavras[c.achado.fim - 1].fim).trimStart('\''), nome(c, palavras), c.padrao.sentido, c.padrao.exemplo,
                c.achado.fixas.map { palavras[it].inicio until palavras[it].fim }, certa = c.padrao.simples != null)
        })
    }

    private fun separar(frase: String): List<Palavra> = tokenizar(frase).flatMap { t ->
        if (t.tipo != TipoDeToken.PALAVRA) return@flatMap listOf(Palavra(t.texto, t.inicio, t.fim, t.tipo != TipoDeToken.NUMERO))
        val partes = verbos.separar(t.texto.replace('’', '\''))
        if (partes.size == 1) listOf(Palavra(partes[0], t.inicio, t.fim, false))
        else {
            val meio = t.inicio + partes[0].length
            listOf(Palavra(partes[0], t.inicio, meio, false), Palavra(partes[1], meio, t.fim, false))
        }
    }

    // --- Do texto da lista para as peças ---

    private fun compilar(molde: String): List<Peca> = PEDACO.findAll(molde).flatMap { m ->
        val p = m.value
        when {
            p.startsWith("{") -> p.trim('{', '}').let { listOf(DeVerbo(it, verbos.formas(it))) }
            p.startsWith("(") -> listOf(Grupo(p.substring(1, p.lastIndexOf(')')).split('|').map(::partes), p.endsWith("?")))
            p == "<x>" -> listOf(Livre)
            p == "<de>" -> listOf(Posse)
            p == "<inf>" -> listOf(Infinitivo)
            p == "<se>" -> listOf(Reflexivo)
            p == "<fim>" -> listOf(Fim)
            else -> partes(p).map(::Fixa)
        }
    }.toList()

    private fun partes(texto: String): List<String> = texto.split(' ').flatMap { verbos.separar(it) }.map(String::lowercase)

    private fun inicios(pecas: List<Peca>): Set<String> = when (val p = pecas.first()) {
        is Fixa -> setOf(p.palavra)
        is DeVerbo -> p.formas
        is Grupo -> p.alternativas.map { it.first() }.toSet() + if (p.opcional) inicios(pecas.drop(1)) else emptySet()
        else -> error("a expressão precisa começar por uma palavra ou um verbo")
    }

    // --- Comparação com a frase ---

    private fun casar(pecas: List<Peca>, i: Int, frase: List<Palavra>, em: Int, a: Achado): Achado? {
        if (i == pecas.size) return a.copy(fim = em)
        val atual = frase.getOrNull(em)
        fun seguir(ate: Int, novo: Achado) = casar(pecas, i + 1, frase, ate, novo)
        return when (val p = pecas[i]) {
            Fim -> if (atual == null || atual.sinal || atual.chave in DEPOIS_DA_IDEIA) seguir(em, a) else null
            is Grupo -> p.alternativas.sortedByDescending { it.size }.firstNotNullOfOrNull { alternativa ->
                if (alternativa.indices.all { frase.getOrNull(em + it)?.chave == alternativa[it] })
                    seguir(em + alternativa.size, a.copy(grupos = a.grupos + listOf(em until em + alternativa.size), fixas = a.fixas + (em until em + alternativa.size)))
                else null
            } ?: if (p.opcional) seguir(em, a.copy(grupos = a.grupos + listOf(IntRange.EMPTY))) else null
            else -> if (atual == null || atual.sinal) null else when (p) {
                is Fixa -> if (atual.chave == p.palavra) seguir(em + 1, a.copy(fixas = a.fixas + em)) else null
                is DeVerbo -> {
                    if (atual.chave !in p.formas) return null
                    val novo = a.copy(verbo = if (a.verbo < 0) em else a.verbo, lemas = a.lemas + (em to p.verbo), fixas = a.fixas + em)
                    // "You're really on the ball", "it isn't my cup of tea": o advérbio fica depois do verbo.
                    seguir(em + 1, novo) ?: if (i == 0 && p.verbo in ACEITAM_ADVERBIO && frase.getOrNull(em + 1)?.chave in ADVERBIOS_NO_MEIO) seguir(em + 2, novo.copy(meio = em + 1)) else null
                }
                Posse -> casarPosse(frase, em)?.let { seguir(it, a.copy(posse = em)) }
                Infinitivo -> if (INFINITIVO.matches(atual.chave)) seguir(em + 1, a.copy(livres = a.livres + listOf(em..em))) else null
                Reflexivo -> if (atual.chave in REFLEXIVOS) seguir(em + 1, a.copy(reflexivo = em)) else null
                Livre -> (1..4).firstNotNullOfOrNull { n ->
                    val cabe = (em until em + n).all { frase.getOrNull(it)?.sinal == false }
                    if (cabe) seguir(em + n, a.copy(livres = a.livres + listOf(em until em + n))) else null
                }
            }
        }
    }

    /** "my" é uma palavra; "Ana's" foi separado em duas. */
    private fun casarPosse(frase: List<Palavra>, em: Int): Int? = when {
        frase[em].chave in PESSOAS -> em + 1
        frase.getOrNull(em + 1)?.chave == "'s" -> em + 2
        else -> null
    }

    // --- Do jeito simples para a frase ---

    private fun escrever(simples: String, c: Casamento, frase: List<Palavra>, original: String): String {
        val a = c.achado
        fun trecho(r: IntRange) = if (r.isEmpty()) "" else original.substring(frase[r.first].inicio, frase[r.last].fim)
        var livre = 0
        val pedacos = PEDACO.findAll(simples).map { m ->
            val p = m.value
            when {
                p.startsWith("{") -> {
                    val alvo = p.trim('{', '}')
                    val verbo = if (a.verbo < 0) alvo else verbos.trocar(frase[a.verbo].chave, a.lemas.getValue(a.verbo), alvo, frase.subList(0, a.verbo).map { it.chave })
                    if (a.meio < 0 || m.range.first > 0) verbo else "$verbo ${frase[a.meio].texto}"
                }
                p == "<x>" || p == "<inf>" -> a.livres.getOrElse(livre) { a.livres.last() }.also { livre++ }.let(::trecho)
                p == "<de>" -> if (frase[a.posse].chave in PESSOAS) frase[a.posse].texto else trecho(a.posse..a.posse + 1)
                p == "<obj>" -> PESSOAS[frase[a.posse].chave]?.first ?: frase[a.posse].texto
                p == "<suj>" -> PESSOAS[frase[a.posse].chave]?.second ?: frase[a.posse].texto
                p == "<se>" -> if (a.reflexivo >= 0) frase[a.reflexivo].texto else "se"
                p.startsWith("$") -> trecho(a.grupos[p.drop(1).takeWhile(Char::isDigit).toInt() - 1])
                else -> p
            }
        }.filter(String::isNotEmpty)
        val texto = pedacos.joinToString(" ").replace(" '", "'").replace(" n't", "n't").replace(Regex(" ([,.!?])"), "$1")
        return if (a.meio >= 0) GRAU_REPETIDO.replace(texto, "$1 ") else texto
    }

    /** "spilled the beans" aparece no cartão como "spill the beans"; as lacunas viram "...". */
    private fun nome(c: Casamento, frase: List<Palavra>): String {
        var grupo = 0
        return c.padrao.pecas.mapNotNull { p ->
            when (p) {
                is Fixa -> p.palavra
                is DeVerbo -> p.verbo
                is Grupo -> c.achado.grupos[grupo++].joinToString(" ") { frase[it].texto.lowercase() }.ifEmpty { null }
                Livre, Infinitivo -> "..."
                Posse -> "one's"
                Reflexivo -> "se"
                Fim -> null
            }
        }.joinToString(" ").removeSuffix(" ...").replace(" '", "'").replace(" n't", "n't")
    }

    private companion object {
        val PEDACO = Regex("\\{[^}]+\\}|\\([^)]*\\)\\??|<[a-z]+>|[^\\s]+")
        val INFINITIVO = Regex("[\\p{L}-]+[aeiô]r")
        val REFLEXIVOS = setOf("me", "te", "se", "nos")
        val ACEITAM_ADVERBIO = setOf("be", "have", "estar", "ser")
        val ADVERBIOS_NO_MEIO = "not n't really so just always never still already also completely totally definitely probably pretty very too não muito sempre já ainda bem meio tão".split(' ').toSet()
        val GRAU_REPETIDO = Regex("\\b(so|really|pretty|very|too) (?:very|extremely|really) ")
        val PESSOAS = mapOf(
            "my" to ("me" to "I"), "your" to ("you" to "you"), "his" to ("him" to "he"), "her" to ("her" to "she"),
            "its" to ("it" to "it"), "our" to ("us" to "we"), "their" to ("them" to "they"),
        )
        val DEPOIS_DA_IDEIA = (
            "and but or so because cause when if while today tonight now yesterday tomorrow again anyway though then lately already last next early late man dude bro guys at in on for since until before after with " +
                "e mas ou porque quando se hoje agora ontem amanhã de novo então cara mano gente com"
            ).split(' ').toSet()
    }
}
