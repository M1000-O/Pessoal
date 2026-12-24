package com.inglesnatela.app.flutuante

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

/** Lê o que está escrito em uma imagem. */
fun interface LerImagem {
    suspend fun ler(imagem: Bitmap): List<TextoNaTela>
}

/** [certeza] vai de 0 a 1; 0 quer dizer que a biblioteca não informou. */
class PalavraLida(val texto: String, val area: Area, val certeza: Float)

/** [inclinacao] em graus. */
class LinhaLida(val palavras: List<PalavraLida>, val inclinacao: Float)

/** Um texto para cada bloco lido. Letra inclinada fica de fora: a tradução reta por cima dela ficaria estranha, e quase sempre é parte de uma foto. */
fun textosDaImagem(blocos: List<List<LinhaLida>>): List<TextoNaTela> = blocos.mapNotNull { linhas ->
    val pedacos = linhas.filter { abs(it.inclinacao) <= INCLINACAO_MAXIMA }
        .flatMapIndexed { n, linha -> linha.palavras.map { PedacoLido(it.texto, it.area, n, certeza = if (it.certeza > 0) it.certeza else 1f) } }
    if (pedacos.isEmpty()) null else TextoNaTela(pedacos.joinToString(" ") { it.texto }, pedacos.map { it.area }.reduce(Area::com), OrigemDoTexto.IMAGEM, pedacos)
}

private const val INCLINACAO_MAXIMA = 8f

/** O leitor de imagem do Google que vai dentro do app e funciona sem internet. */
class LeitorDeImagem : LerImagem {
    private val leitor by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    override suspend fun ler(imagem: Bitmap): List<TextoNaTela> = suspendCancellableCoroutine { espera ->
        leitor.process(InputImage.fromBitmap(imagem, 0))
            .addOnSuccessListener { espera.resume(textosDaImagem(it.textBlocks.map(::linhas))) }
            .addOnFailureListener { espera.resumeWithException(it) }
    }

    private fun linhas(bloco: Text.TextBlock) = bloco.lines.map { linha ->
        LinhaLida(linha.elements.mapNotNull { e -> e.boundingBox?.let { PalavraLida(e.text, Area(it.left, it.top, it.right, it.bottom), e.confidence) } }, linha.angle)
    }
}
