package com.inglesnatela.app.telas

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.inglesnatela.app.Pecas
import com.inglesnatela.app.dados.diaDe
import com.inglesnatela.app.nucleo.texto.chave
import com.inglesnatela.app.nucleo.treino.Exercicio
import com.inglesnatela.app.nucleo.treino.Resposta
import com.inglesnatela.app.nucleo.treino.Resumo
import com.inglesnatela.app.nucleo.treino.Salvo
import com.inglesnatela.app.nucleo.treino.TipoDeExercicio
import com.inglesnatela.app.nucleo.treino.Treino
import com.inglesnatela.app.nucleo.treino.diasSeguidos
import com.inglesnatela.app.nucleo.treino.montarSessao
import com.inglesnatela.app.voz.EstadoDaVoz
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/** O que há para treinar hoje e como a pessoa vem treinando. */
data class Hoje(val paraRever: Int, val novas: Int, val feitosHoje: Int, val seguidos: Int, /** Se treinou em cada um dos últimos sete dias; o último é hoje. */ val semana: List<Boolean>)

/** Um treino em andamento, ou o resumo dele no fim. */
@Stable
class ModeloDeTreino(private val pecas: Pecas, private val escopo: CoroutineScope, private val agora: () -> Long = System::currentTimeMillis) {
    var atual: Exercicio? by mutableStateOf(null)
        private set
    /** Muda a cada exercício, para a tela começar limpa. */
    var vez by mutableIntStateOf(0)
        private set
    var andamento by mutableFloatStateOf(0f)
        private set
    var resumo: Resumo? by mutableStateOf(null)
        private set
    var preparando by mutableStateOf(false)
        private set
    /** Falso no treino livre de fala, que não muda a agenda das palavras. */
    var vale by mutableStateOf(true)
        private set
    private var treino: Treino? = null

    fun hoje(salvos: List<Salvo>): Hoje {
        val dia = diaDe(agora())
        val dias = pecas.banco.treinosPorDia().filter { it.feitos > 0 }
        val treinados = dias.mapTo(HashSet()) { it.dia }
        return Hoje(
            paraRever = salvos.count { diaDe(it.proximo) <= dia }, novas = novasDeHoje(salvos), feitosHoje = dias.firstOrNull { it.dia == dia }?.feitos ?: 0,
            seguidos = diasSeguidos(treinados, dia), semana = (6 downTo 0).map { dia - it in treinados },
        )
    }

    private fun novasDeHoje(salvos: List<Salvo>): Int {
        val dia = diaDe(agora())
        return (pecas.preferencias.ajustes.value.novasPorDia - salvos.count { it.origem in NOVIDADES && diaDe(it.criadoEm) == dia }).coerceAtLeast(0)
    }

    /** Começa o treino do dia. [aMais] traz palavras novas além das de hoje. */
    fun comecar(aMais: Int = 0) = preparar(vale = true) {
        val quantas = if (aMais > 0) aMais else novasDeHoje(pecas.banco.salvos.value)
        val novas = if (quantas == 0) emptyList() else {
            val vistas = pecas.banco.conhecidas() + pecas.banco.salvos.value.map { chave(it.en) }
            pecas.cerebro().novidades.escolher(pecas.preferencias.ajustes.value.nivel, vistas, quantas, diaDe(agora()))
        }
        montarSessao(
            pecas.banco.devidos(), novas.map { Salvo(UUID.randomUUID().toString(), it.en, it.pt, it.origem, agora(), it.frase) },
            temMicrofone = pecas.ouvinte.disponivel, temVoz = pecas.leitor.estado.value == EstadoDaVoz.PRONTA,
        )
    }

    /** Só leitura em voz alta: o que foi salvo e, para completar, exemplos de expressões. */
    fun comecarFala() = preparar(vale = false) {
        val salvos = pecas.banco.salvos.value.shuffled().take(FALAS - 3)
        val expressoes = pecas.cerebro().expressoes.filter { it.exemplo!!.length <= CABE_NA_FALA }.shuffled().take(FALAS - salvos.size).map { Salvo(it.nome, it.nome, it.sentido, "expressao", agora(), it.exemplo) }
        (salvos + expressoes).shuffled().map { Exercicio(TipoDeExercicio.FALAR, it) }
    }

    private fun preparar(vale: Boolean, montar: suspend () -> List<Exercicio>) {
        if (preparando) return
        preparando = true
        escopo.launch {
            val exercicios = withContext(pecas.fundo) { montar() }
            this@ModeloDeTreino.vale = vale
            resumo = null
            treino = Treino(exercicios)
            seguir()
            preparando = false
        }
    }

    /** A pessoa viu uma palavra nova e disse se quer treinar ou se já sabe. */
    fun conhecer(aprender: Boolean) {
        val t = treino ?: return
        val s = t.atual?.salvo ?: return
        if (aprender) pecas.banco.guardar(s) else pecas.banco.jaSei(s.en)
        t.conhecer(aprender)
        seguir()
    }

    fun responder(resposta: Resposta) {
        val t = treino ?: return
        val antes = t.resumo.feitos
        val s = t.responder(resposta, agora())
        // Quem errou volta no fim do treino, mas só a primeira resposta conta para a agenda e para o dia.
        if (vale && t.resumo.feitos > antes) pecas.banco.treinado(s, acertou = resposta != Resposta.ERREI)
        seguir()
    }

    fun sair() {
        pecas.leitor.parar()
        treino = null
        atual = null
        resumo = null
    }

    private fun seguir() {
        val t = treino ?: return
        pecas.leitor.parar()
        atual = t.atual
        andamento = t.andamento
        vez++
        if (t.atual == null) resumo = t.resumo
    }

    companion object {
        /** De onde vêm as palavras novas do dia; as que a pessoa salva por conta própria não entram na conta. */
        private val NOVIDADES = setOf("nivel", "expressao")
        private const val FALAS = 8
        const val CABE_NA_FALA = 90
    }
}

/** O que ler em voz alta para treinar uma palavra: a frase dela, se não for comprida demais. */
val Salvo.paraFalar get() = frase?.takeIf { it.length <= ModeloDeTreino.CABE_NA_FALA } ?: en
