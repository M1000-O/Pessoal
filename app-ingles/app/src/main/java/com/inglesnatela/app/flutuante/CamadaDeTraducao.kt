package com.inglesnatela.app.flutuante

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inglesnatela.app.R
import com.inglesnatela.app.dados.ModoDoBotao
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.telas.ComLetraAte
import com.inglesnatela.app.telas.Cores
import com.inglesnatela.app.telas.Icone
import com.inglesnatela.app.telas.cor
import com.inglesnatela.app.telas.nome
import kotlinx.coroutines.delay
import kotlin.math.max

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
                Recado("Lendo a tela…", livre)
                Fecho(bolha, trabalhando = true, controle::fechar)
            }
            is Aviso -> {
                Box(Modifier.fillMaxSize().pointerInput(Unit) { tocarOuArrastar({ controle.fechar() }, controle::fechar) })
                Recado(e.texto, livre)
                Fecho(bolha, trabalhando = false, controle::fechar)
                LaunchedEffect(e) { delay(TEMPO_DO_AVISO); controle.fechar() }
            }
            is Mostrando -> {
                TelaParada(e, controle)
                Fecho(bolha, e.traduzindo, controle::fechar)
                when (val cartao = e.cartao) {
                    null -> Barra(e, livre, bolha, controle)
                    else -> CartaoFlutuante(cartao, livre, controle, aoAbrirNoDicionario)
                }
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
    // Um fio a mais em volta esconde a beirada das letras de baixo.
    val sobra = 1.dp.toPx()
    val canto = Offset(-sobra, -sobra)
    val inteira = Size(size.width + sobra * 2, size.height + sobra * 2)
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

/** O ✕ aparece onde a pessoa acabou de tocar: o mesmo lugar abre e fecha. */
@Composable
private fun Fecho(bolha: Area, trabalhando: Boolean, aoFechar: () -> Unit) =
    Surface(aoFechar, Modifier.em(bolha).semantics { contentDescription = "Fechar a tradução"; role = Role.Button }, shape = CircleShape, color = Cores.Superficie, contentColor = Cores.Texto, border = BorderStroke(1.dp, Cores.Linha), shadowElevation = 6.dp) {
        Box(Modifier.fillMaxSize(), Alignment.Center) {
            Icone(R.drawable.ic_fechar, null, tamanho = 24.dp)
            if (trabalhando) CircularProgressIndicator(Modifier.fillMaxSize().padding(2.dp), color = Cores.Portugues, strokeWidth = 3.dp)
        }
    }

@Composable
private fun Recado(texto: String, livre: Area) = Box(Modifier.em(livre).padding(24.dp), Alignment.BottomCenter) {
    Surface(Modifier.widthIn(max = 420.dp).semantics { liveRegion = LiveRegionMode.Polite }, shape = RoundedCornerShape(24.dp), color = Cores.Superficie, contentColor = Cores.Texto, border = BorderStroke(1.dp, Cores.Linha), shadowElevation = 6.dp) {
        Text(texto, Modifier.padding(horizontal = 20.dp, vertical = 14.dp), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}

/** Traduzir a tela inteira ou uma palavra por vez, e para que lado. Fica na ponta da tela que tem menos texto. */
@Composable
private fun Barra(e: Mostrando, livre: Area, bolha: Area, controle: ControleDaTela) {
    val tamanho = with(LocalDensity.current) { 290.dp.roundToPx() to 72.dp.roundToPx() }
    val embaixo = remember(e.leitura, livre, bolha) {
        val (largura, altura) = tamanho
        fun tampado(topo: Int) = Area(livre.meioX - largura / 2, topo, livre.meioX + largura / 2, topo + altura).let { b -> e.leitura.textos.sumOf { b.cruzada(it.area).tamanho } + b.cruzada(bolha).tamanho * 4 }
        tampado(livre.base - altura) <= tampado(livre.topo)
    }
    Box(Modifier.em(livre).padding(10.dp), if (embaixo) Alignment.BottomCenter else Alignment.TopCenter) {
        Surface(shape = RoundedCornerShape(26.dp), color = Cores.Superficie, contentColor = Cores.Texto, border = BorderStroke(1.dp, Cores.Linha), shadowElevation = 6.dp) {
            ComLetraAte(1.2f) {
                Row(Modifier.padding(4.dp), Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
                    Modo("Tela", R.drawable.ic_tela, e.modo == ModoDoBotao.TELA_INTEIRA) { controle.trocarModo(ModoDoBotao.TELA_INTEIRA) }
                    Modo("Palavra", R.drawable.ic_palavra, e.modo == ModoDoBotao.PALAVRA) { controle.trocarModo(ModoDoBotao.PALAVRA) }
                    if (e.podeInverter && e.modo == ModoDoBotao.TELA_INTEIRA) Sentido(e.de, controle::inverter)
                }
            }
        }
    }
}

@Composable
private fun Modo(nome: String, desenho: Int, escolhido: Boolean, aoTocar: () -> Unit) =
    Surface(aoTocar, Modifier.semantics { selected = escolhido; role = Role.Tab }, shape = RoundedCornerShape(22.dp), color = if (escolhido) Cores.Elevada else Color.Transparent) {
        Row(Modifier.heightIn(min = 44.dp).padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Icone(desenho, null, cor = if (escolhido) Cores.Portugues else Cores.Apagado, tamanho = 18.dp)
            Text(nome, color = if (escolhido) Cores.Texto else Cores.Apagado, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
        }
    }

/** "EN → PT"; tocar traduz a outra língua que também está na tela. */
@Composable
private fun Sentido(de: Lingua, aoTocar: () -> Unit) = Box(
    Modifier.clickable(role = Role.Button, onClick = aoTocar).semantics(mergeDescendants = true) { contentDescription = "Traduzir o ${de.oposta.nome} desta tela" }.heightIn(min = 44.dp).padding(horizontal = 12.dp),
    Alignment.Center,
) {
    Text(buildAnnotatedString {
        withStyle(SpanStyle(color = de.cor)) { append(if (de == Lingua.EN) "EN" else "PT") }
        withStyle(SpanStyle(color = Cores.Apagado)) { append(" → ") }
        withStyle(SpanStyle(color = de.oposta.cor)) { append(if (de == Lingua.EN) "PT" else "EN") }
    }, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
}
