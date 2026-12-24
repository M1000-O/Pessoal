package com.inglesnatela.app.flutuante

import android.text.StaticLayout
import android.util.Log
import com.inglesnatela.app.Pecas
import com.inglesnatela.app.R
import com.inglesnatela.app.dados.ModoDoBotao
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.texto.chave
import com.inglesnatela.app.nucleo.traducao.Origem
import com.inglesnatela.app.nucleo.traducao.Traducao
import com.inglesnatela.app.telas.FraseTraduzida
import com.inglesnatela.app.telas.Toque
import com.inglesnatela.app.telas.emFrase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.math.max
import kotlin.math.min

/** O que o botão flutuante mostra por cima dos outros apps. */
sealed interface EstadoDaTela

data object Parado : EstadoDaTela

/** Vai ser tirada a foto da tela: nada do app pode estar na frente. */
data object Fotografando : EstadoDaTela

data object Lendo : EstadoDaTela

data class Aviso(val texto: String) : EstadoDaTela

data class Mostrando(
    val leitura: Leitura,
    val modo: ModoDoBotao,
    /** A língua que está sendo traduzida. */
    val de: Lingua,
    /** Há inglês e português nesta tela. */
    val podeInverter: Boolean,
    val palavras: List<PalavraTocavel>,
    val prontas: Map<Lingua, List<CaixaTraduzida>> = emptyMap(),
    val traduzindo: Boolean = false,
    val cartao: Cartao? = null,
) : EstadoDaTela {
    val caixas get() = if (modo == ModoDoBotao.TELA_INTEIRA) prontas[de].orEmpty() else emptyList()
}

/** Uma tradução pronta para desenhar. [fundo] é o que ela pinta para esconder o texto original. */
class CaixaTraduzida(val original: TextoNaTela, val traducao: Traducao, val encaixe: Encaixe, val fundo: Area, val cores: CoresDoTexto, val letras: StaticLayout)

/** [lingua] é OUTRA quando o texto em volta não é inglês nem português. */
class PalavraTocavel(val palavra: PalavraNaTela, val lingua: Lingua)

/** O que está aberto por cima da tela. [lugar] é onde a pessoa tocou, para o cartão não cobrir. */
sealed interface Cartao {
    val lugar: Area

    data class Frase(val frase: FraseTraduzida, override val lugar: Area) : Cartao
    data class Palavra(val toque: Toque, override val lugar: Area, val volta: Cartao? = null) : Cartao
}

/**
 * O cérebro do botão flutuante: o que cada toque faz e o que aparece por cima da tela. Não desenha nada.
 *
 * [ler] fotografa e lê a tela; ela avisa assim que a foto está tirada, para o app poder desenhar de novo.
 * [coluna] é onde ficam o ✕ e os ícones dos modos, que tampam o que estiver embaixo deles.
 */
class ControleDaTela(
    private val pecas: Pecas, private val escopo: CoroutineScope, private val coluna: (icones: Int) -> Area? = { null },
    private val ler: suspend (fotografei: () -> Unit) -> Leitura,
) {
    private val atual = MutableStateFlow<EstadoDaTela>(Parado)
    val estado: StateFlow<EstadoDaTela> = atual.asStateFlow()
    private var leituraEmCurso: Job? = null
    private var traducaoEmCurso: Job? = null

    fun tocouNoBotao() = if (atual.value == Parado) comecar() else fechar()

    fun comecar() {
        parar()
        atual.value = Fotografando
        // Enquanto a tela é lida o tradutor já vai abrindo.
        escopo.launch(pecas.fundo) { pecas.cerebro().preparar(Lingua.EN) }
        leituraEmCurso = escopo.launch {
            try {
                val leitura = withTimeout(PACIENCIA * pecas.contexto.resources.getInteger(R.integer.lentidao)) { ler { atual.compareAndSet(Fotografando, Lendo) } }
                mostrar(leitura)
            } catch (_: TimeoutCancellationException) {
                atual.value = Aviso("Esta tela demorou demais para ser lida. Tente de novo.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(MARCA, "leitura da tela", e)
                atual.value = Aviso("Não consegui ler esta tela. Tente de novo.")
            }
        }
    }

    fun fechar() {
        parar()
        atual.value = Parado
        pecas.leitor.parar()
    }

    private fun parar() {
        leituraEmCurso?.cancel()
        traducaoEmCurso?.cancel()
    }

    private suspend fun mostrar(leitura: Leitura) {
        if (leitura.textos.isEmpty()) { atual.value = Aviso("Não achei texto nesta tela."); return }
        val detector = pecas.cerebro().detector
        val direcao = withContext(pecas.fundo) { escolherDirecao(leitura.textos, detector, inverter = false) }
        if (direcao == null) { atual.value = Aviso("Não achei inglês nem português nesta tela."); return }
        val palavras = leitura.textos.zip(direcao.linguas).flatMap { (t, lingua) -> palavrasDaTela(listOf(t)).map { PalavraTocavel(it, lingua) } }
        val modo = pecas.preferencias.ajustes.value.modo
        linguas = direcao.linguas
        val asDuas = Lingua.EN in linguas && Lingua.PT in linguas
        atual.value = Mostrando(leitura, modo, direcao.de, podeInverter = asDuas, palavras = palavras, traduzindo = modo == ModoDoBotao.TELA_INTEIRA)
        if (modo == ModoDoBotao.TELA_INTEIRA) traduzir()
    }

    /** A língua de cada texto da leitura que está na tela. */
    private var linguas = emptyList<Lingua>()

    private fun traduzir() {
        val m = atual.value as? Mostrando ?: return
        if (m.de in m.prontas) return
        traducaoEmCurso?.cancel()
        val textos = m.leitura.textos.filterIndexed { i, t -> linguas[i] == m.de && t.area.cruzada(m.leitura.tela).tamanho > 0 }.sortedWith(compareBy({ it.area.topo }, { it.area.esquerda }))
        fun publicar(caixas: List<CaixaTraduzida>, acabou: Boolean) = atual.update { e ->
            if (e is Mostrando && e.leitura === m.leitura) e.copy(prontas = e.prontas + (m.de to caixas), traduzindo = !acabou) else e
        }
        publicar(emptyList(), textos.isEmpty())
        val botoes = coluna(if (m.podeInverter) 3 else 2)
        traducaoEmCurso = escopo.launch {
            try {
                val tradutor = pecas.cerebro().tradutor
                withContext(pecas.fundo) {
                    val montador = Montador(m.leitura, botoes)
                    val caixas = ArrayList<CaixaTraduzida>()
                    tradutor.emPartes(textos.map { it.texto }, m.de, PARTE, { isActive }) { i, t ->
                        if (t.origem != Origem.IGUAL && chave(t.traduzido) != chave(t.original)) caixas += montador.montar(textos[i], t)
                        val acabou = i == textos.lastIndex
                        if (isActive && (acabou || i % PARTE == PARTE - 1)) publicar(caixas.toList(), acabou)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(MARCA, "tradução da tela", e)
                atual.value = Aviso("Não consegui traduzir esta tela. Tente de novo.")
            }
        }
    }

    fun trocarModo(modo: ModoDoBotao) {
        pecas.preferencias.mudar { it.copy(modo = modo) }
        mudar { it.copy(modo = modo, cartao = null) }
        if (modo == ModoDoBotao.TELA_INTEIRA) traduzir()
    }

    fun inverter() {
        mudar { it.copy(de = it.de.oposta, cartao = null) }
        traduzir()
    }

    /** Um toque na tela congelada: abre o que está embaixo do dedo ou fecha. [folga] é o quanto o dedo pode errar. */
    fun tocou(x: Int, y: Int, folga: Int) {
        val m = atual.value as? Mostrando ?: return fechar()
        val aberto = if (m.modo == ModoDoBotao.PALAVRA) palavraEmbaixo(m, x, y, folga) else m.caixas.filter { it.encaixe.area.distancia(x, y) <= folga / 2 }
            .minByOrNull { it.encaixe.area.distancia(x, y) }?.let { Cartao.Frase(it.traducao.emFrase(), it.encaixe.area) }
        when {
            aberto != null -> abrir(aberto)
            m.cartao != null -> abrir(null)
            // Um texto que ainda está sendo traduzido: a pessoa só foi mais rápida.
            m.traduzindo && m.leitura.textos.any { it.area.contem(x, y) } -> Unit
            else -> fechar()
        }
    }

    private fun palavraEmbaixo(m: Mostrando, x: Int, y: Int, folga: Int): Cartao? {
        val palavra = palavraEm(x, y, m.palavras.map { it.palavra }, folga) ?: return null
        val lingua = m.palavras.first { it.palavra === palavra }.lingua
        return Cartao.Palavra(Toque(palavra.frase, palavra.posicao, if (lingua == Lingua.OUTRA) m.de else lingua), palavra.area)
    }

    /** Uma palavra tocada dentro do cartão da frase. */
    fun abrirPalavra(texto: String, posicao: Int, lingua: Lingua) = mudar { m ->
        m.cartao?.let { m.copy(cartao = Cartao.Palavra(Toque(texto, posicao, lingua), it.lugar, volta = (it as? Cartao.Palavra)?.volta ?: it)) } ?: m
    }

    /** O "Voltar" do celular: fecha uma coisa de cada vez. */
    fun voltar() {
        val cartao = (atual.value as? Mostrando)?.cartao ?: return fechar()
        abrir((cartao as? Cartao.Palavra)?.volta)
    }

    fun fecharCartao() = abrir(null)

    private fun abrir(cartao: Cartao?) {
        pecas.leitor.parar()
        mudar { it.copy(cartao = cartao) }
    }

    /** Abriu outra tela por baixo, ou o celular girou: o que foi lido não vale mais. */
    fun telaMudou() {
        if (atual.value != Parado) fechar()
    }

    /** Com a tela congelada na foto, o que rola por baixo não atrapalha. */
    fun rolou() {
        val m = atual.value as? Mostrando ?: return
        if (m.leitura.foto == null) fechar()
    }

    private fun mudar(como: (Mostrando) -> Mostrando) = atual.update { if (it is Mostrando) como(it) else it }

    private companion object {
        const val PACIENCIA = 15_000L
        /** Quantos textos por vez: poucos para os primeiros aparecerem logo. */
        const val PARTE = 8
        const val MARCA = "InglesNaTela"
    }
}

/** Monta as caixas de uma tela, de cima para baixo, sem deixar uma cobrir a outra. */
private class Montador(private val leitura: Leitura, private val botoes: Area?) {
    private val postas = ArrayList<Area>()
    /** Texto encostado na borda da tela fica feio e ruim de ler. */
    private val semBeirada = leitura.tela.let { val beirada = it.largura / 50; it.copy(esquerda = it.esquerda + beirada, direita = it.direita - beirada) }

    fun montar(t: TextoNaTela, traducao: Traducao): CaixaTraduzida {
        val foto = leitura.foto?.takeIf { leitura.temFoto(t.area) }
        // Na foto, os outros textos já aparecem como desenho; sem ela é preciso desviar deles um por um.
        val outros = if (foto != null) postas else postas + leitura.textos.filter { it !== t }.map { it.area }
        val original = linhasDoTexto(t)
        val linhas = original.area.let { a -> a.copy(topo = max(a.topo, outros.filter { it.base in a.topo..t.area.topo && it.naColuna(a) }.maxOfOrNull { it.base } ?: a.topo)) }
        val respiro = (original.letra / 3).toInt()
        val rente = (original.letra / 4).toInt()
        val semNada = foto?.folga(t.area, semBeirada, rente)
        val vazio = semNada?.let { it.copy(esquerda = it.esquerda + respiro, direita = it.direita - respiro) } ?: t.espaco.com(t.area).cruzada(leitura.tela)
        val livre = aosLados(vazio, linhas, outros + listOfNotNull(botoes), respiro)
        val texto = TextoMontado(traducao.traduzido, negrito = foto?.negrito(t, original.letra) == true)
        val encaixe = encaixar(linhas, original.letra, t.espaco, livre, texto) { larga ->
            val base = foto?.descida(larga, leitura.tela) ?: max(t.espaco.base, larga.base)
            min(base, outros.filter { it.topo >= t.area.meioY && it.naColuna(larga) }.minOfOrNull { it.topo } ?: base)
        }
        // A beirada das letras e às vezes o ponto final ficam fora da leitura; a tradução tem que cobrir também.
        val fundo = if (semNada == null) encaixe.area else encaixe.area.com(t.area.folgada(rente).cruzada(semNada))
        postas += fundo
        val cores = foto?.cores(t.area) ?: SEM_FOTO
        return CaixaTraduzida(t, traducao, encaixe, fundo, cores, texto.montar(encaixe, cores.letra))
    }

    private fun Area.naColuna(o: Area) = esquerda < o.direita && direita > o.esquerda

    private fun aosLados(livre: Area, area: Area, outros: List<Area>, vao: Int): Area {
        val naLinha = outros.filter { it.topo < area.base && it.base > area.topo }
        val direita = naLinha.filter { it.esquerda >= area.meioX }.minOfOrNull { it.esquerda - vao } ?: livre.direita
        val esquerda = naLinha.filter { it.direita <= area.meioX }.maxOfOrNull { it.direita + vao } ?: livre.esquerda
        return livre.copy(esquerda = max(livre.esquerda, esquerda), direita = min(livre.direita, direita))
    }

    private companion object {
        /** As cores do app, para quando não dá para ver as do outro. */
        val SEM_FOTO = CoresDoTexto(0xFF182130.toInt(), 0xFFE8EEF7.toInt())
    }
}
