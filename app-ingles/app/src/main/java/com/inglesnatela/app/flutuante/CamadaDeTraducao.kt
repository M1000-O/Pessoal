package com.inglesnatela.app.flutuante

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inglesnatela.app.R
import com.inglesnatela.app.dados.ModoDoBotao
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.telas.Cores
import com.inglesnatela.app.telas.Icone
import com.inglesnatela.app.telas.cor
import com.inglesnatela.app.telas.nome
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * O que aparece por cima dos outros apps depois do toque no botão. A tela fica parada na foto, para a tradução
 * não sair do lugar. [livre] é a tela sem as barras do Android e [bolha] é onde fica o botão.
 */
@Composable
fun CamadaDeTraducao(controle: ControleDaTela, livre: Area, bolha: Area, aoAbrirNoDicionario: (palavra: String, lingua: Lingua) -> Unit, modifier: Modifier = Modifier) {
    val estado by controle.estado.collectAsStateWithLifecycle()
    Box(modifier.fillMaxSize()) {
        when (val e = estado) {
            Parado, Fotografando -> Unit
            Lendo -> {
                Box(Modifier.fillMaxSize().pointerInput(Unit) { tocarOuArrastar({}, controle::fechar) })
                Fecho(bolha, "Lendo a tela", controle::fechar)
            }
            is Aviso -> {
                Box(Modifier.fillMaxSize().pointerInput(Unit) { tocarOuArrastar({ controle.fechar() }, controle::fechar) })
                Recado(e.texto, livre)
                Fecho(bolha, null, controle::fechar)
                LaunchedEffect(e) { delay(TEMPO_DO_AVISO); controle.fechar() }
            }
            is Mostrando -> {
                TelaParada(e, controle)
                Fecho(bolha, if (e.traduzindo) "Traduzindo" else null, controle::fechar)
                Modos(e, livre, bolha, controle)
                e.cartao?.let { CartaoFlutuante(it, livre.semColuna(bolha), controle, aoAbrirNoDicionario) }
            }
        }
    }
}

private const val TEMPO_DO_AVISO = 4_000L

/** Põe uma peça exatamente em cima de uma área da tela. */
fun Modifier.em(area: Area) = layout { peca, _ ->
    val p = peca.measure(Constraints.fixed(max(0, area.largura), max(0, area.altura)))
    layout(p.width, p.height) { p.place(area.esquerda, area.topo) }
}

/** Um toque curto, ou o dedo que saiu do lugar. */
private suspend fun PointerInputScope.tocarOuArrastar(aoTocar: (Offset) -> Unit, aoArrastar: () -> Unit) = awaitEachGesture {
    val inicio = awaitFirstDown().position
    var arrastou = false
    do {
        val dedos = awaitPointerEvent().changes
        if (!arrastou && dedos.any { (it.position - inicio).getDistance() > viewConfiguration.touchSlop }) { arrastou = true; aoArrastar() }
    } while (dedos.any { it.pressed })
    if (!arrastou) aoTocar(inicio)
}

@Composable
private fun TelaParada(e: Mostrando, controle: ControleDaTela) {
    val folga = with(LocalDensity.current) { 12.dp.roundToPx() }
    Box(Modifier.fillMaxSize().pointerInput(controle) { tocarOuArrastar({ controle.tocou(it.x.toInt(), it.y.toInt(), folga) }, controle::fechar) }) {
        e.leitura.foto?.let { foto ->
            val imagem = remember(foto) { foto.imagem.asImageBitmap() }
            // Onde o app não deixa fotografar a foto é preta: ali continua aparecendo o próprio app.
            Canvas(Modifier.fillMaxSize()) {
                withTransform({ for (p in e.leitura.protegidas) clipRect(p.esquerda.toFloat(), p.topo.toFloat(), p.direita.toFloat(), p.base.toFloat(), ClipOp.Difference) }) { drawImage(imagem) }
            }
        }
        if (e.modo == ModoDoBotao.PALAVRA) Palavras(e) else for (c in e.caixas) key(c) { Traduzida(c, aberta = e.cartao?.lugar == c.encaixe.area, controle) }
    }
}

@Composable
private fun Traduzida(c: CaixaTraduzida, aberta: Boolean, controle: ControleDaTela) = Canvas(
    Modifier.em(c.encaixe.area).semantics {
        text = AnnotatedString(c.traducao.traduzido)
        onClick("ver a frase") { c.encaixe.area.let { controle.tocou(it.meioX, it.meioY, 0) }; true }
    },
) {
    // Um fio a mais em volta esconde o meio-tom das letras de baixo.
    val sobra = 1.dp.toPx()
    val canto = Offset(c.fundo.esquerda - c.encaixe.area.esquerda - sobra, c.fundo.topo - c.encaixe.area.topo - sobra)
    val inteira = Size(c.fundo.largura + sobra * 2, c.fundo.altura + sobra * 2)
    drawRoundRect(Color(c.cores.fundo), canto, inteira, CornerRadius(sobra * 2))
    // Uma linha só, ou um texto centrado, fica no meio da altura; um parágrafo começa no alto, como o original.
    val desce = if (c.encaixe.lado == Lado.MEIO || c.letras.lineCount == 1) max(0f, (size.height - c.letras.height) / 2) else 0f
    translate(top = desce) { drawIntoCanvas { c.letras.draw(it.nativeCanvas) } }
    if (aberta) drawRoundRect(Cores.Som, canto, inteira, CornerRadius(sobra * 4), Stroke(2.dp.toPx()))
}

/** Um traço embaixo de cada palavra que pode ser tocada, na cor da língua dela. */
@Composable
private fun Palavras(e: Mostrando) = Canvas(Modifier.fillMaxSize()) {
    drawRect(Color.Black, alpha = 0.18f)
    for (p in e.palavras) if (p.lingua != Lingua.OUTRA) traco(p.palavra.area, p.lingua.cor)
    e.cartao?.lugar?.let { a ->
        val f = 3.dp.toPx()
        drawRoundRect(Cores.Som, Offset(a.esquerda - f, a.topo - f), Size(a.largura + f * 2, a.altura + f * 2), CornerRadius(f * 2), Stroke(2.dp.toPx()))
    }
}

private fun DrawScope.traco(a: Area, cor: Color) {
    val y = a.base + 2.dp.toPx()
    val grosso = 2.dp.toPx()
    // A sombra faz o traço aparecer também em fundo da mesma cor.
    drawLine(Color.Black, Offset(a.esquerda.toFloat(), y + grosso * 0.6f), Offset(a.direita.toFloat(), y + grosso * 0.6f), grosso, alpha = 0.35f)
    drawLine(cor, Offset(a.esquerda.toFloat(), y), Offset(a.direita.toFloat(), y), grosso)
}

/**
 * O ✕ no lugar do botão e, colados nele, os ícones dos modos: embaixo ou, sem lugar, em cima. Fora o cartão,
 * toda a sobreposição cabe aqui, e o resto da tela fica para o app de baixo.
 */
class ColunaDoBotao(livre: Area, bolha: Area, icones: Int, densidade: Float) {
    val modos: Area
    val inteira: Area

    init {
        val vao = (4 * densidade).roundToInt()
        val pedida = bolha.altura * icones * 9 / 10
        val abaixo = livre.base - bolha.base - vao
        val acima = bolha.topo - livre.topo - vao
        val altura = min(pedida, max(abaixo, acima))
        val topo = if (abaixo >= pedida || abaixo >= acima) bolha.base + vao else bolha.topo - vao - altura
        modos = bolha.copy(topo = topo, base = topo + altura)
        inteira = modos.com(bolha)
    }
}

private fun Area.semColuna(bolha: Area) = if (bolha.meioX > meioX) copy(direita = bolha.esquerda) else copy(esquerda = bolha.direita)

/** Quanto do botão o desenho dentro dele ocupa. */
private const val MIOLO = 0.46f

/** O ✕ aparece onde a pessoa acabou de tocar: o mesmo lugar abre e fecha. [fazendo] diz o que ainda está em andamento. */
@Composable
private fun Fecho(bolha: Area, fazendo: String?, aoFechar: () -> Unit) =
    Surface(
        aoFechar, Modifier.em(bolha).semantics { contentDescription = "Fechar a tradução"; role = Role.Button; if (fazendo != null) { stateDescription = fazendo; liveRegion = LiveRegionMode.Polite } },
        shape = CircleShape, color = Cores.Superficie, contentColor = Cores.Texto, border = BorderStroke(1.dp, Cores.Linha), shadowElevation = 4.dp,
    ) {
        Box(Modifier.fillMaxSize(), Alignment.Center) {
            Icone(R.drawable.ic_fechar, null, tamanho = bolha.miolo())
            if (fazendo != null) CircularProgressIndicator(Modifier.fillMaxSize().padding(1.5.dp), color = Cores.Portugues, strokeWidth = 2.5.dp)
        }
    }

@Composable
private fun Area.miolo() = with(LocalDensity.current) { (largura * MIOLO).toDp() }

@Composable
private fun Recado(texto: String, livre: Area) = Box(Modifier.em(livre).padding(12.dp), Alignment.BottomCenter) {
    Surface(Modifier.widthIn(max = 340.dp).semantics { liveRegion = LiveRegionMode.Polite }, shape = RoundedCornerShape(18.dp), color = Cores.Superficie, contentColor = Cores.Texto, border = BorderStroke(1.dp, Cores.Linha), shadowElevation = 4.dp) {
        Text(texto, Modifier.padding(horizontal = 14.dp, vertical = 9.dp), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
}

/** Traduzir a tela inteira ou uma palavra por vez, e para que lado. */
@Composable
private fun Modos(e: Mostrando, livre: Area, bolha: Area, controle: ControleDaTela) {
    val vira = e.podeInverter && e.modo == ModoDoBotao.TELA_INTEIRA
    val lugar = ColunaDoBotao(livre, bolha, if (vira) 3 else 2, LocalDensity.current.density).modos
    Surface(Modifier.em(lugar).testTag("modos"), shape = CircleShape, color = Cores.Superficie, contentColor = Cores.Texto, border = BorderStroke(1.dp, Cores.Linha), shadowElevation = 4.dp) {
        Column(Modifier.padding(2.dp)) {
            Modo("Traduzir a tela toda", R.drawable.ic_tela, e.modo == ModoDoBotao.TELA_INTEIRA, bolha.miolo()) { controle.trocarModo(ModoDoBotao.TELA_INTEIRA) }
            Modo("Traduzir uma palavra por vez", R.drawable.ic_palavra, e.modo == ModoDoBotao.PALAVRA, bolha.miolo()) { controle.trocarModo(ModoDoBotao.PALAVRA) }
            if (vira) Box(Modifier.weight(1f).fillMaxWidth().clip(CircleShape).clickable(role = Role.Button, onClick = controle::inverter).semantics { contentDescription = "Traduzir o ${e.de.oposta.nome} desta tela" }, Alignment.Center) {
                Icone(R.drawable.ic_trocar, null, cor = e.de.oposta.cor, tamanho = bolha.miolo())
            }
        }
    }
}

@Composable
private fun ColumnScope.Modo(nome: String, desenho: Int, escolhido: Boolean, tamanho: Dp, aoTocar: () -> Unit) =
    Surface(aoTocar, Modifier.weight(1f).fillMaxWidth().semantics { contentDescription = nome; selected = escolhido; role = Role.Tab }, shape = CircleShape, color = if (escolhido) Cores.Elevada else Color.Transparent) {
        Box(contentAlignment = Alignment.Center) { Icone(desenho, null, cor = if (escolhido) Cores.Portugues else Cores.Apagado, tamanho = tamanho) }
    }
