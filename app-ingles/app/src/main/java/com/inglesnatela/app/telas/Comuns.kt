package com.inglesnatela.app.telas

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.inglesnatela.app.nucleo.Lingua

@Composable
fun Icone(@DrawableRes desenho: Int, descricao: String?, modifier: Modifier = Modifier, cor: Color = MaterialTheme.colorScheme.onSurface, tamanho: Dp = 20.dp) =
    Icon(painterResource(desenho), descricao, modifier.size(tamanho), cor)

/** A caixa em que fica cada assunto da tela. */
@Composable
fun Caixa(modifier: Modifier = Modifier, aoTocar: (() -> Unit)? = null, cor: Color = Cores.Superficie, recuo: Dp = 16.dp, conteudo: @Composable ColumnScope.() -> Unit) {
    val dentro: @Composable () -> Unit = { Column(Modifier.padding(recuo), content = conteudo) }
    val borda = BorderStroke(1.dp, Cores.Linha)
    if (aoTocar == null) Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = cor, contentColor = Cores.Texto, border = borda, content = dentro)
    else Surface(aoTocar, modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = cor, contentColor = Cores.Texto, border = borda, content = dentro)
}

@Composable
fun TituloDaTela(texto: String, modifier: Modifier = Modifier) =
    Text(texto, modifier.padding(top = 20.dp, bottom = 14.dp).semantics { heading() }, style = MaterialTheme.typography.headlineMedium)

@Composable
fun TituloDaParte(texto: String, modifier: Modifier = Modifier) =
    Text(texto, modifier.padding(top = 22.dp, bottom = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)

@Composable
fun Explicacao(texto: String, modifier: Modifier = Modifier) = Text(texto, modifier, color = Cores.Apagado, style = MaterialTheme.typography.bodyMedium)

@Composable
fun Etiqueta(texto: String, cor: Color, modifier: Modifier = Modifier) =
    Surface(modifier, shape = MaterialTheme.shapes.small, color = cor.copy(alpha = 0.14f), contentColor = cor) {
        Text(texto, Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium, softWrap = false, maxLines = 1)
    }

val Lingua.nome get() = when (this) { Lingua.EN -> "inglês"; Lingua.PT -> "português"; Lingua.OUTRA -> "outra língua" }
val Lingua.cor get() = if (this == Lingua.PT) Cores.Portugues else Cores.Ingles

@Composable
fun BotaoCheio(texto: String, aoTocar: () -> Unit, modifier: Modifier = Modifier, @DrawableRes desenho: Int? = null, ativo: Boolean = true) =
    Button(aoTocar, modifier.heightIn(min = 48.dp), enabled = ativo, shape = MaterialTheme.shapes.medium, contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)) { Miolo(texto, desenho) }

@Composable
fun BotaoVazado(texto: String, aoTocar: () -> Unit, modifier: Modifier = Modifier, @DrawableRes desenho: Int? = null, cor: Color = Cores.Texto, ativo: Boolean = true) =
    OutlinedButton(
        aoTocar, modifier.heightIn(min = 48.dp), enabled = ativo, shape = MaterialTheme.shapes.medium, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = cor), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) { Miolo(texto, desenho) }

@Composable
private fun Miolo(texto: String, desenho: Int?) {
    if (desenho != null) {
        Icon(painterResource(desenho), null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
    }
    Text(texto, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
}

/** Botão só com desenho. [descricao] é lida pelo leitor de tela e nos testes. */
@Composable
fun BotaoDesenho(@DrawableRes desenho: Int, descricao: String, aoTocar: () -> Unit, modifier: Modifier = Modifier, cor: Color = Cores.Texto, fundo: Color = Color.Transparent, ativo: Boolean = true) =
    Surface(modifier.size(48.dp), shape = CircleShape, color = fundo) {
        IconButton(aoTocar, enabled = ativo) { Icone(desenho, descricao, cor = if (ativo) cor else Cores.Apagado) }
    }

/** O mesmo, no tamanho que cabe nos cartões por cima dos outros apps. */
@Composable
fun BotaoPequeno(@DrawableRes desenho: Int, descricao: String, aoTocar: () -> Unit, modifier: Modifier = Modifier, cor: Color = Cores.Apagado) =
    Box(modifier.size(40.dp, 36.dp).clip(CircleShape).clickable(role = Role.Button, onClick = aoTocar).semantics { contentDescription = descricao }, Alignment.Center) { Icone(desenho, null, cor = cor, tamanho = 19.dp) }

/** O botão principal de um cartão pequeno. [descricao] diz por inteiro o que o nome curto não diz. */
@Composable
fun BotaoCurto(texto: String, descricao: String, aoTocar: () -> Unit, @DrawableRes desenho: Int) = Row(
    Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable(role = Role.Button, onClick = aoTocar).semantics { contentDescription = descricao }.heightIn(min = 34.dp).padding(start = 11.dp, end = 14.dp),
    Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
) {
    val cor = MaterialTheme.colorScheme.onPrimary
    Icone(desenho, null, cor = cor, tamanho = 16.dp)
    Text(texto, color = cor, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
}

/** Uma linha que leva a outro lugar ou abre alguma coisa. */
@Composable
fun Linha(titulo: String, aoTocar: (() -> Unit)?, modifier: Modifier = Modifier, detalhe: String? = null, @DrawableRes desenho: Int? = null, fim: @Composable () -> Unit = { Icone(com.inglesnatela.app.R.drawable.ic_seguinte, null, cor = Cores.Apagado) }) =
    Row(
        modifier.fillMaxWidth().then(if (aoTocar != null) Modifier.clickable(onClick = aoTocar) else Modifier).heightIn(min = 56.dp).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (desenho != null) Icone(desenho, null, cor = Cores.Apagado)
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge)
            if (detalhe != null) Explicacao(detalhe)
        }
        Box { fim() }
    }

/** Campo de texto sem moldura, que cresce de [linhas] e depois rola. */
@Composable
fun CampoDeTexto(
    texto: String, aoEscrever: (String) -> Unit, dica: String, modifier: Modifier = Modifier, estilo: TextStyle = MaterialTheme.typography.bodyLarge, linhas: IntRange = 1..1,
    teclado: KeyboardOptions = KeyboardOptions.Default, acoes: KeyboardActions = KeyboardActions.Default, fundo: Color = Cores.Elevada, inicio: @Composable (() -> Unit)? = null, fim: @Composable (() -> Unit)? = null,
) = TextField(
    texto, aoEscrever, modifier, textStyle = estilo, placeholder = { Text(dica, style = estilo) }, leadingIcon = inicio, trailingIcon = fim, keyboardOptions = teclado, keyboardActions = acoes,
    singleLine = linhas.last == 1, minLines = linhas.first, maxLines = linhas.last, shape = MaterialTheme.shapes.medium,
    colors = TextFieldDefaults.colors(
        focusedContainerColor = fundo, unfocusedContainerColor = fundo, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
        focusedPlaceholderColor = Cores.Apagado, unfocusedPlaceholderColor = Cores.Apagado, cursorColor = Cores.Portugues,
    ),
)

/**
 * Texto em que cada palavra pode ser tocada. [aceso] é a palavra que a voz está lendo e [cores]
 * pinta trechos, como as palavras que saíram certas na fala.
 */
@Composable
fun TextoTocavel(texto: String, estilo: TextStyle, aoTocar: ((posicao: Int) -> Unit)?, modifier: Modifier = Modifier, aceso: IntRange? = null, cores: List<Pair<IntRange, Color>> = emptyList()) {
    var medida by remember { mutableStateOf<TextLayoutResult?>(null) }
    val tocar by rememberUpdatedState(aoTocar)
    val pintado = remember(texto, aceso, cores) {
        buildAnnotatedString {
            append(texto)
            for ((onde, cor) in cores) if (onde.last < texto.length) addStyle(SpanStyle(color = cor), onde.first, onde.last + 1)
            if (aceso != null && aceso.last < texto.length) addStyle(SpanStyle(background = Cores.Som.copy(alpha = 0.32f)), aceso.first, aceso.last + 1)
        }
    }
    val toque = if (aoTocar == null) Modifier else Modifier.pointerInput(texto) { detectTapGestures { p -> medida?.let { tocar?.invoke(it.getOffsetForPosition(p)) } } }
    Text(pintado, modifier.then(toque), style = estilo, onTextLayout = { medida = it })
}
