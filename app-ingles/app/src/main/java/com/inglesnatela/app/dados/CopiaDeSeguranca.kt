package com.inglesnatela.app.dados

import com.inglesnatela.app.nucleo.treino.Salvo
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** O arquivo escolhido não é uma cópia feita por este app, ou é de uma versão mais nova. */
class CopiaInvalida(mensagem: String) : Exception(mensagem)

/** Tudo o que a pessoa salvou, em um arquivo que ela guarda onde quiser. */
object CopiaDeSeguranca {
    private const val VERSAO = 1
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Serializable
    private data class Copia(val versao: Int, val salvos: List<Salvo>, val dias: List<DiaDeTreino> = emptyList(), val conhecidas: List<String> = emptyList())

    fun fazer(banco: Banco): String = json.encodeToString(Copia(VERSAO, banco.salvos.value, banco.treinosPorDia(), banco.conhecidas().sorted()))

    /** Junta a cópia ao que já está no app e devolve quantas palavras eram novas. */
    fun trazer(texto: String, banco: Banco): Int {
        val copia = runCatching { json.decodeFromString<Copia>(texto) }.getOrElse { throw CopiaInvalida("Este arquivo não é uma cópia do Inglês na Tela.") }
        if (copia.versao > VERSAO) throw CopiaInvalida("Esta cópia foi feita por uma versão mais nova do app. Atualize o app e tente de novo.")
        return banco.juntar(copia.salvos, copia.dias, copia.conhecidas)
    }
}
