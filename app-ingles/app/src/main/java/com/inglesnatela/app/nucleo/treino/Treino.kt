package com.inglesnatela.app.nucleo.treino

/**
 * CONHECER: vê uma palavra nova. ENTENDER: lê em inglês e lembra o que quer dizer. OUVIR: escuta e escreve.
 * TRADUZIR: escreve em inglês. FALAR: lê em voz alta.
 */
enum class TipoDeExercicio { CONHECER, ENTENDER, OUVIR, TRADUZIR, FALAR }

data class Exercicio(val tipo: TipoDeExercicio, val salvo: Salvo)

/**
 * Escolhe o que treinar: as mais atrasadas primeiro, com as novas espalhadas no meio. O exercício fica mais
 * difícil conforme a palavra é lembrada: primeiro entender, depois ouvir, escrever e falar.
 */
fun montarSessao(devidos: List<Salvo>, novos: List<Salvo>, temMicrofone: Boolean, temVoz: Boolean, limite: Int = 20): List<Exercicio> {
    val novas = novos.take(limite)
    val antigas = devidos.sortedBy { it.proximo }.take(limite - novas.size).sortedBy { it.criadoEm }
    val possiveis = SEQUENCIA.filter { (temMicrofone || it != TipoDeExercicio.FALAR) && (temVoz || it != TipoDeExercicio.OUVIR) }
    val sessao = antigas.mapTo(ArrayList()) { s -> Exercicio(if (s.repeticoes == 0) TipoDeExercicio.ENTENDER else possiveis[(s.repeticoes - 1) % possiveis.size], s) }
    // Com 9 antigas e 3 novas, uma nova a cada 3 antigas.
    val passo = antigas.size / (novas.size + 1)
    for ((n, nova) in novas.withIndex()) sessao.add(((n + 1) * passo + n).coerceAtMost(sessao.size), Exercicio(TipoDeExercicio.CONHECER, nova))
    return sessao
}

private val SEQUENCIA = listOf(TipoDeExercicio.OUVIR, TipoDeExercicio.TRADUZIR, TipoDeExercicio.FALAR)

data class Resumo(val feitos: Int, val acertos: Int)

/** Um treino em andamento. Quem foi errado volta no fim, para sair lembrado. */
class Treino(exercicios: List<Exercicio>) {
    private val fila = ArrayDeque(exercicios)
    private val total = exercicios.size
    private val respondidos = LinkedHashMap<String, Pair<Salvo, Boolean>>()

    val atual: Exercicio? get() = fila.firstOrNull()

    /** De 0 a 1, contando cada palavra uma vez. */
    val andamento: Float get() = if (total == 0) 1f else (total - fila.map { it.salvo.id }.distinct().size).toFloat() / total

    val resumo: Resumo get() = Resumo(respondidos.size, respondidos.values.count { it.second })

    /** Depois de apresentar uma palavra nova: quem quer aprender a revê no fim; quem já sabe segue em frente. */
    fun conhecer(aprender: Boolean) {
        val e = fila.removeFirst()
        if (aprender) fila.addLast(Exercicio(TipoDeExercicio.ENTENDER, e.salvo))
    }

    /** Devolve a palavra com a próxima data. Só a primeira resposta de cada palavra vale para a agenda. */
    fun responder(resposta: Resposta, agora: Long): Salvo {
        val e = fila.removeFirst()
        val (salvo, _) = respondidos.getOrPut(e.salvo.id) { agendar(e.salvo, resposta.nota, agora) to (resposta != Resposta.ERREI) }
        if (resposta == Resposta.ERREI) fila.addLast(e)
        return salvo
    }
}

/** Quantos dias seguidos de treino até hoje. Quem treinou ontem e ainda não hoje não perde a conta. */
fun diasSeguidos(dias: Set<Long>, hoje: Long): Int {
    val fim = if (hoje in dias) hoje else hoje - 1
    return generateSequence(fim) { it - 1 }.takeWhile { it in dias }.count()
}
