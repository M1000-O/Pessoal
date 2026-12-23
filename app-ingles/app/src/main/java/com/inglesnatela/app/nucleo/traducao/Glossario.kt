package com.inglesnatela.app.nucleo.traducao

import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.texto.chave
import com.inglesnatela.app.nucleo.texto.numeroPara

/**
 * Textos inteiros com tradução certa: botões ("Like" é "Curtir") e frases do dia a dia.
 * Solto, sem frase em volta, o tradutor não tem como saber que "Home" é "Início".
 */
class Glossario(lista: String) {
    private val ingles = HashMap<String, MutableList<String>>()
    private val portugues = HashMap<String, MutableList<String>>()

    init {
        for ((en, pt) in lerLista(lista)) {
            val lados = en.split(';').map(String::trim) to pt.split(';').map(String::trim)
            guardar(ingles, lados.first, lados.second)
            guardar(portugues, lados.second, lados.first)
        }
    }

    /** A melhor tradução e depois as outras. Vazia quando o texto não está na lista. */
    fun procurar(texto: String, de: Lingua): List<String> {
        val fim = texto.trimEnd { it.isWhitespace() || it in PONTUACAO }.length
        if (fim == 0) return emptyList()
        val miolo = texto.substring(0, fim)
        val mapa = if (de == Lingua.EN) ingles else portugues
        val achadas = mapa[chaveSemPonto(miolo)] ?: comNumeros(miolo, mapa, de) ?: return emptyList()
        return achadas.map { mesmaCaixa(it, miolo) + if (it.last() in PONTUACAO) "" else texto.substring(fim).trimEnd() }
    }

    private fun guardar(mapa: HashMap<String, MutableList<String>>, de: List<String>, para: List<String>) {
        for (forma in de) {
            val respostas = mapa.getOrPut(chaveSemPonto(forma)) { ArrayList() }
            for (r in para) if (r !in respostas) respostas += r
        }
    }

    private fun chaveSemPonto(t: String) = chave(t).trimEnd { it in PONTUACAO || it == ' ' }

    /** "1,234 likes" é procurado como "{n} likes". O número volta escrito do jeito da outra língua. */
    private fun comNumeros(texto: String, mapa: Map<String, List<String>>, de: Lingua): List<String>? {
        for (molde in MOLDES) {
            val numeros = ArrayList<String>()
            val comLacunas = molde.replace(texto) { numeros += it.value; "{n}" }
            val achadas = mapa[chaveSemPonto(comLacunas)] ?: continue
            return achadas.map { resposta ->
                var i = 0
                LACUNA.replace(resposta) { numeros.getOrElse(i++) { "" }.let { n -> numeroPara(de.oposta, n) } }
            }
        }
        return null
    }

    private fun mesmaCaixa(resposta: String, origem: String): String = when {
        origem.tudoMaiusculo() -> resposta.uppercase()
        origem.first().isLowerCase() && resposta.drop(1).none(Char::isUpperCase) -> resposta.replaceFirstChar { it.lowercase() }
        else -> resposta
    }

    private companion object {
        const val PONTUACAO = ".!?…:"
        val LACUNA = Regex("\\{n\\}")

        /** Com a letra da ordem de grandeza ("1.2K likes") e sem ela ("5m ago"). */
        val MOLDES = listOf(Regex("\\d[\\d.,:]*[KkMB](?!\\p{L})"), Regex("\\d(?:[\\d.,:]*\\d)?"))
    }
}
