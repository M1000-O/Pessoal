package com.inglesnatela.app.nucleo.traducao

import com.inglesnatela.app.nucleo.texto.TipoDeToken
import com.inglesnatela.app.nucleo.texto.tokenizar

/**
 * Escrita de internet virando frase comum antes de traduzir: "idk what ur doing lol" é
 * "I don't know what you're doing", com o "lol" devolvido como "kkk".
 */
class Abreviacoes(lista: String) {
    /** [texto] é o que falta traduzir; [antes] e [depois] já estão na outra língua. */
    class Aberta(val antes: String, val texto: String, val depois: String)

    private class Forma(escrita: String, val resultado: String, val separador: String? = null) {
        val soMinuscula = escrita.startsWith("^")
        val escrita = escrita.removePrefix("^").lowercase()
    }

    private val reacoes: Map<Char, List<Forma>>
    private val extensos: Map<Char, List<Forma>>

    init {
        val (comReacao, porExtenso) = lerLista(lista).partition { it[1].startsWith("=") }
        reacoes = indexar(comReacao.map { (forma, r) -> Forma(forma, r.trimStart('=', ',', ':').trim(), when { r.startsWith("=,") -> ",!"; r.startsWith("=:") -> ":!—"; else -> null }) })
        extensos = indexar(porExtenso.map { (forma, extenso) -> Forma(forma, extenso) })
    }

    fun abrir(frase: String): Aberta {
        val antes = StringBuilder()
        var inicio = 0
        while (true) {
            val forma = achar(reacoes, frase, inicio, frase.length) ?: break
            val fim = inicio + forma.escrita.length
            var depois = fim
            while (depois < frase.length && !frase[depois].isLetterOrDigit() && frase[depois] !in "@#") depois++
            val sinais = frase.substring(fim, depois)
            if (forma.separador != null && (sinais.trim().firstOrNull() ?: ' ') !in forma.separador) break
            antes.append(reacao(forma, frase[inicio])).append(sinais)
            inicio = depois
        }
        val (fim, final) = reacoesNoFim(frase, inicio)
        return Aberta(antes.toString(), porExtenso(frase.substring(inicio, fim)), final)
    }

    private fun reacoesNoFim(frase: String, inicio: Int): Pair<Int, String> {
        var fim = frase.length
        var final = ""
        while (true) {
            val palavras = tokenizar(frase.substring(inicio, fim)).filter { it.tipo != TipoDeToken.EMOJI && it.tipo != TipoDeToken.OUTRO }
            // "you know" tem duas palavras: tenta a forma mais comprida primeiro.
            val achada = palavras.takeLast(2).firstNotNullOfOrNull { t ->
                achar(reacoes, frase, inicio + t.inicio, fim)?.takeIf { inicio + t.inicio + it.escrita.length >= inicio + palavras.last().fim }?.let { it to inicio + t.inicio }
            } ?: return fim to final
            val (forma, onde) = achada
            var corte = onde
            while (corte > inicio && frase[corte - 1].let { it.isWhitespace() || it in ",-–—" }) corte--
            if (corte == inicio || (forma.separador != null && frase.substring(corte, onde).none { it in forma.separador })) return fim to final
            final = frase.substring(corte, onde) + reacao(forma, 'x') + frase.substring(onde + forma.escrita.length, fim) + final
            fim = corte
        }
    }

    private fun porExtenso(t: String): String {
        val saida = StringBuilder()
        var i = 0
        while (i < t.length) {
            val forma = achar(extensos, t, i, t.length)
            if (forma == null) {
                saida.append(t[i++])
                continue
            }
            val seguinte = i + forma.escrita.length
            val resultado = comApostrofo(forma, t, seguinte)
            saida.append(if (t[i].isUpperCase()) resultado.comMaiuscula() else resultado)
            i = seguinte
        }
        return saida.toString()
    }

    /** "ur" e "its" podem ser "your" e "its" ou "you're" e "it's": quem decide é a palavra seguinte. */
    private fun comApostrofo(forma: Forma, t: String, fim: Int): String {
        val verbo = COM_VERBO[forma.escrita] ?: return forma.resultado
        val resto = tokenizar(t.substring(fim))
        val seguinte = resto.firstOrNull()?.texto?.lowercase() ?: return forma.resultado
        val acaba = resto.getOrNull(1).let { it == null || it.tipo != TipoDeToken.PALAVRA }
        // "its" sozinho quase sempre está certo ("its right", "its very own"); só muda no que não deixa dúvida.
        val certas = if (forma.escrita == "its") DEPOIS_DE_ITS else DEPOIS_DO_VERBO
        val eVerbo = seguinte in certas || (seguinte.endsWith("ing") && seguinte !in NOMES_EM_ING) || (acaba && seguinte in ADJETIVOS)
        return if (eVerbo) verbo else forma.resultado
    }

    private fun reacao(forma: Forma, original: Char): String {
        val risada = forma.resultado.all { it in "kha" }
        return if (original.isUpperCase() && !risada) forma.resultado.comMaiuscula() else forma.resultado
    }

    private fun achar(formas: Map<Char, List<Forma>>, t: String, i: Int, fim: Int): Forma? {
        if (i >= fim) return null
        if (i > 0 && t[i - 1].let { it.isLetterOrDigit() || it in "@#_/.-&'’" }) return null
        return formas[t[i].lowercaseChar()]?.firstOrNull { f ->
            val ate = i + f.escrita.length
            ate <= fim && !(f.escrita in SO_SEM_ARTIGO && depoisDeArtigo(t, i)) && t.regionMatches(i, f.escrita, 0, f.escrita.length, ignoreCase = true) && terminaAqui(t, ate, f) && (!f.soMinuscula || caixaServe(t, i, ate))
        }
    }

    /** "the letter u" e "another bout" não são escrita de internet. */
    private fun depoisDeArtigo(t: String, i: Int) = t.substring(0, i).trimEnd().takeLastWhile { it.isLetter() }.lowercase() in ARTIGOS

    private fun terminaAqui(t: String, fim: Int, forma: Forma): Boolean {
        val c = t.getOrNull(fim) ?: return true
        if (!forma.escrita.last().isLetterOrDigit()) return true
        if (c.isLetterOrDigit() || c in "_@") return false
        return !(c in "'’-./&" && t.getOrNull(fim + 1)?.isLetterOrDigit() == true)
    }

    private fun caixaServe(t: String, i: Int, fim: Int): Boolean {
        val resto = t.substring(if (t[i].isUpperCase()) i + 1 else i, fim)
        if (resto.any(Char::isUpperCase)) return false
        return !t[i].isUpperCase() || t.substring(0, i).trimEnd().let { it.isEmpty() || it.last() in ".!?…\n" }
    }

    private fun indexar(formas: List<Forma>) = formas.sortedByDescending { it.escrita.length }.groupBy { it.escrita.first() }

    private companion object {
        val SO_SEM_ARTIGO = "u r n y b bout nd rn fr def prob esp q".split(' ').toSet()
        val ARTIGOS = "a an the another this that letter letters vowel vitamin type plan o a letra uma vitamina".split(' ').toSet()
        val COM_VERBO = mapOf("ur" to "you're", "its" to "it's")
        val DEPOIS_DO_VERBO = "a an the so not too very just gonna such really still always never all here there welcome right wrong kidding ok okay fine about been".split(' ').toSet()
        val DEPOIS_DE_ITS = "a an the so not just gonna been okay".split(' ').toSet()
        val NOMES_EM_ING = setOf("thing", "wedding", "building", "meeting", "morning", "evening", "feeling", "king", "ring", "clothing", "painting", "parking", "string", "wing")
        val ADJETIVOS = (
            "funny cute beautiful amazing awesome crazy weird hot cold pretty late early sweet kind nice great good bad mean lucky smart stupid gorgeous hilarious perfect " +
                "fun easy hard true cool sad happy tired annoying boring free ready safe awful horrible terrible worse better"
            ).split(' ').toSet()
    }
}
