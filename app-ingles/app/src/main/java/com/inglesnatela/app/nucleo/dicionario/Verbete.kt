package com.inglesnatela.app.nucleo.dicionario

import com.inglesnatela.app.nucleo.Lingua
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

enum class Classe(val sigla: String, val nome: String) {
    SUBSTANTIVO("s", "substantivo"),
    VERBO("v", "verbo"),
    ADJETIVO("a", "adjetivo"),
    ADVERBIO("r", "advérbio"),
    PRONOME("p", "pronome"),
    PREPOSICAO("e", "preposição"),
    CONJUNCAO("c", "conjunção"),
    ARTIGO("d", "artigo"),
    NUMERO("n", "número"),
    INTERJEICAO("i", "interjeição"),
    EXPRESSAO("x", "expressão"),
    OUTRA("o", ""),
    ;

    /** Palavra que carrega significado, ao contrário de "the", "of" e "he". */
    val temConteudo get() = this in setOf(SUBSTANTIVO, VERBO, ADJETIVO, ADVERBIO, EXPRESSAO, INTERJEICAO)

    companion object {
        fun de(sigla: String) = entries.firstOrNull { it.sigla == sigla } ?: OUTRA
    }
}

/** Uma tradução e em quantas bases ela aparece. */
data class Significado(val classe: Classe, val texto: String, val votos: Int)

data class Sentido(val classe: Classe, val definicao: String, val traducoes: List<String>, val marcas: List<String>)

/** "went" é o "passado" de "go". */
data class FormaDaPalavra(val tipo: String, val palavra: String)

data class Exemplo(val en: String, val pt: String)

/** Uma palavra do dicionário, com tudo o que as bases dizem dela. */
data class Verbete(
    val palavra: String,
    val lingua: Lingua,
    val americana: String?,
    val britanica: String?,
    val nivel: String?,
    /** A melhor vem primeiro. */
    val traducoes: List<Significado>,
    val sentidos: List<Sentido>,
    val formas: List<FormaDaPalavra>,
    val sinonimos: List<String>,
    val expressoes: List<String>,
    internal val frases: List<Int>,
    /** Quando a busca foi por outra forma: quem procurou "went" recebe "go" com o passado "went" aqui. */
    val procurada: FormaDaPalavra? = null,
)

/** O que está gravado para uma escrita: pode ser uma palavra, uma forma de outra, ou as duas coisas. */
internal class Entrada(val verbete: Verbete, val origens: List<FormaDaPalavra>) {
    /** Só diz de que palavra é forma, sem significado próprio. */
    val soForma get() = origens.isNotEmpty() && verbete.traducoes.isEmpty() && verbete.sentidos.isEmpty()
}

internal fun lerEntradas(json: String, lingua: Lingua): List<Entrada> = Json.parseToJsonElement(json).jsonArray.map { elemento ->
    val o = elemento.jsonObject
    Entrada(
        Verbete(
            palavra = o.texto("p")!!,
            lingua = lingua,
            americana = o.texto("us"),
            britanica = o.texto("uk"),
            nivel = o.texto("n"),
            traducoes = o.lista("t").map { val (classe, texto, votos) = it.jsonArray; Significado(Classe.de(classe.texto()), texto.texto(), votos.jsonPrimitive.int) },
            sentidos = o.lista("s").map {
                val (classe, definicao, traducoes, marcas) = it.jsonArray
                Sentido(Classe.de(classe.texto()), definicao.texto(), traducoes.jsonArray.map(JsonElement::texto), marcas.jsonArray.map(JsonElement::texto))
            },
            formas = o.lista("f").map { val (tipo, forma) = it.jsonArray; FormaDaPalavra(tipo.texto(), forma.texto()) },
            sinonimos = o.lista("y").map(JsonElement::texto),
            expressoes = o.lista("x").map(JsonElement::texto),
            frases = o.lista("e").map { it.jsonPrimitive.int },
        ),
        origens = o.lista("de").map { val (origem, tipo) = it.jsonArray; FormaDaPalavra(tipo.texto(), origem.texto()) },
    )
}

private fun JsonObject.texto(nome: String) = this[nome]?.texto()
private fun JsonObject.lista(nome: String): List<JsonElement> = this[nome] as? JsonArray ?: emptyList()
private fun JsonElement.texto() = jsonPrimitive.content
