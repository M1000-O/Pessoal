package com.inglesnatela.app.dados

import android.content.Context
import com.inglesnatela.app.nucleo.pronuncia.Sotaque
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** O que um toque no botão flutuante faz. */
enum class ModoDoBotao { TELA_INTEIRA, PALAVRA }

@Serializable
data class Ajustes(
    val sotaque: Sotaque = Sotaque.AMERICANO,
    /** 1 é a velocidade normal da voz. */
    val velocidade: Float = 1f,
    /** Tamanho da letra do app em relação à do celular; 1 é igual. */
    val letra: Float = 1f,
    /** De A1 a C2: de onde saem as palavras novas do treino. */
    val nivel: String = "A2",
    val novasPorDia: Int = 5,
    val modo: ModoDoBotao = ModoDoBotao.TELA_INTEIRA,
    /** Dá para esconder o botão flutuante sem tirar a permissão de acessibilidade. */
    val botaoVisivel: Boolean = true,
    /** Lugar do botão flutuante, de 0 a 1 da largura e da altura da tela. */
    val bolhaX: Float = 1f,
    val bolhaY: Float = 0.4f,
    /** Tamanho do botão flutuante; 1 é o normal, que já é pequeno. */
    val botao: Float = 1f,
    val boasVindasVistas: Boolean = false,
)

/** As escolhas da pessoa, guardadas no aparelho. */
class Preferencias(contexto: Context) {
    private val arquivo = contexto.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
    private val estado = MutableStateFlow(ler())
    val ajustes: StateFlow<Ajustes> = estado.asStateFlow()

    fun mudar(como: (Ajustes) -> Ajustes) {
        val novos = estado.updateAndGet(como)
        arquivo.edit().putString("ajustes", JSON.encodeToString(novos)).apply()
    }

    private fun ler(): Ajustes = arquivo.getString("ajustes", null)?.let { runCatching { JSON.decodeFromString<Ajustes>(it) }.getOrNull() } ?: Ajustes()

    private companion object {
        val JSON = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    }
}
