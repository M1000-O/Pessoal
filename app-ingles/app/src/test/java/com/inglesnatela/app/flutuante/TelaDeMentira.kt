package com.inglesnatela.app.flutuante

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.children

/**
 * Uma tela de outro app feita com peças comuns do Android. O botão a lê pelos mesmos dois caminhos de sempre:
 * o que o app informa e o que se vê na foto.
 */
class TelaDeMentira(contexto: Context, val largura: Int, val altura: Int, montar: Pecinhas.() -> View) {
    /** Quanto a leitura da imagem corta no fim de cada palavra. A do Google às vezes deixa de fora o ponto final. */
    var corte = 0
    private val raiz = FrameLayout(contexto).apply {
        addView(Pecinhas(contexto).montar(), FrameLayout.LayoutParams(-1, -1))
        measure(View.MeasureSpec.makeMeasureSpec(this@TelaDeMentira.largura, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(this@TelaDeMentira.altura, View.MeasureSpec.EXACTLY))
        layout(0, 0, this@TelaDeMentira.largura, this@TelaDeMentira.altura)
    }
    val area = Area(0, 0, largura, altura)
    val imagem: Bitmap = Bitmap.createBitmap(largura, altura, Bitmap.Config.ARGB_8888).also { raiz.draw(Canvas(it)) }

    fun ler(comFoto: Boolean = true): Leitura {
        val lido = lerJanelas(listOf(Janela(TipoDeJanela.APP, area) { raiz.emNo() }), area)
        // A foto não mostra o que passa da borda.
        val vistos = raiz.naImagem().mapNotNull { t -> t.pedacos.filter { area.cobre(it.area) > 0.7f }.ifEmpty { null }?.let { p -> t.copy(pedacos = p, area = p.map { it.area }.reduce(Area::com)) } }
        return if (comFoto) montarLeitura(lido, FotoDaTela(imagem), vistos, area) else montarLeitura(lido, null, null, area)
    }

    private fun View.lugar(): Area {
        var x = 0
        var y = 0
        var v: View? = this
        while (v != null) { x += v.left; y += v.top; v = v.parent as? View }
        return Area(x, y, x + width, y + height)
    }

    private fun View.emNo(): No = lugar().let { a -> when (this) {
        is TextView -> No(a, text.toString(), classe = "android.widget.TextView", visivel = a.cruzada(area).tamanho > 0, clicavel = isClickable, detalhes = { detalhes() })
        is ViewGroup -> No(a, visivel = a.cruzada(area).tamanho > 0, clicavel = isClickable, filhos = children.map { it.emNo() })
        else -> No(a, descricao = contentDescription?.toString(), visivel = a.cruzada(area).tamanho > 0)
    } }

    private fun TextView.detalhes(): DetalhesDoTexto {
        val a = lugar()
        return DetalhesDoTexto(textSize, text.indices.map { i ->
            val linha = layout.getLineForOffset(i)
            val x = layout.getPrimaryHorizontal(i).toInt()
            val fim = if (i + 1 < layout.getLineEnd(linha)) layout.getPrimaryHorizontal(i + 1).toInt() else layout.getLineRight(linha).toInt()
            Area(a.esquerda + totalPaddingLeft + x, a.topo + totalPaddingTop + layout.getLineTop(linha), a.esquerda + totalPaddingLeft + fim, a.topo + totalPaddingTop + layout.getLineBottom(linha))
        })
    }

    /** O que a leitura da imagem devolveria: cada palavra com a caixa rente às letras. */
    private fun View.naImagem(): List<TextoNaTela> = when (this) {
        is ViewGroup -> children.toList().flatMap { it.naImagem() }
        is Faixa -> listOf(bloco(contentDescription.toString(), tinta, { inicio -> tinta.measureText(contentDescription.toString(), 0, inicio) + 40f }, { height / 2f + tinta.textSize / 3 }, { 0 }))
        is TextView -> if (text.isBlank()) emptyList() else listOf(bloco(text.toString(), paint, { totalPaddingLeft + layout.getPrimaryHorizontal(it) }, { totalPaddingTop + layout.getLineBaseline(layout.getLineForOffset(it)).toFloat() }, { layout.getLineForOffset(it) }))
        else -> emptyList()
    }

    private fun View.bloco(texto: String, tinta: Paint, x: (Int) -> Float, y: (Int) -> Float, linha: (Int) -> Int): TextoNaTela {
        val a = lugar()
        val pedacos = Regex("\\S+").findAll(texto).map { p ->
            val r = Rect().also { tinta.getTextBounds(p.value, 0, p.value.length, it) }
            val px = a.esquerda + x(p.range.first).toInt()
            val py = a.topo + y(p.range.first).toInt()
            PedacoLido(p.value, Area(px + r.left, py + r.top, px + r.right - corte, py + r.bottom), linha(p.range.first))
        }.toList()
        return TextoNaTela(texto, pedacos.map { it.area }.reduce(Area::com), OrigemDoTexto.IMAGEM, pedacos)
    }

    /** Um desenho com letras: o app não informa o que está escrito, só a foto mostra. */
    class Faixa(contexto: Context, texto: String, private val fundo: Int, tamanho: Float) : View(contexto) {
        val tinta = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = tamanho; typeface = Typeface.DEFAULT_BOLD }
        init { contentDescription = texto }
        override fun onDraw(canvas: Canvas) {
            canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fundo })
            canvas.drawText(contentDescription.toString(), 40f, height / 2f + tinta.textSize / 3, tinta)
        }
    }

    class Pecinhas(private val contexto: Context) {
        private val d = contexto.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        fun texto(t: String, sp: Float, cor: Int, negrito: Boolean = false) = TextView(contexto).apply {
            text = t; setTextColor(cor); textSize = sp; includeFontPadding = false
            if (negrito) typeface = Typeface.DEFAULT_BOLD
        }

        fun botao(t: String, fundo: Int, cor: Int) = texto(t, 16f, cor, true).apply { gravity = Gravity.CENTER; isClickable = true; background = cantos(fundo, 12) }
        fun faixa(t: String, fundo: Int) = Faixa(contexto, t, fundo, 20 * d)
        fun cantos(cor: Int, raio: Int) = GradientDrawable().apply { setColor(cor); cornerRadius = raio * d }

        fun caixa(vararg filhos: View, deitada: Boolean = false, fundo: Int? = null, recuo: Int = 0, entre: Int = 0, raio: Int = 0) = LinearLayout(contexto).apply {
            orientation = if (deitada) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            fundo?.let { background = cantos(it, raio) }
            setPadding(dp(recuo), dp(recuo), dp(recuo), dp(recuo))
            for ((i, f) in filhos.withIndex()) {
                val p = f.layoutParams as? LinearLayout.LayoutParams ?: LinearLayout.LayoutParams(if (deitada) -2 else -1, -2)
                if (i > 0) if (deitada) p.leftMargin = dp(entre) else p.topMargin = dp(entre)
                addView(f, p)
            }
        }

        fun <V : View> V.com(largura: Int = -1, altura: Int = -2, peso: Float = 0f, lado: Int = Gravity.NO_GRAVITY) = apply {
            layoutParams = LinearLayout.LayoutParams(if (peso > 0) 0 else if (largura > 0) dp(largura) else largura, if (altura > 0) dp(altura) else altura, peso).apply { gravity = lado }
        }
    }

    companion object {
        private val AZUL = Color.rgb(20, 90, 200)
        private val ESCURO = Color.rgb(28, 32, 40)
        private val CINZA = Color.rgb(96, 104, 118)

        /** Um app de cargas claro, com lista, botões, um anúncio desenhado e um menu embaixo. */
        fun cargas(contexto: Context, largura: Int, altura: Int) = TelaDeMentira(contexto, largura, altura) {
            caixa(
                caixa(texto("Available loads", 22f, ESCURO, true), recuo = 18, fundo = Color.WHITE),
                caixa(
                    texto("Chicago, IL to Dallas, TX", 18f, ESCURO, true),
                    texto("Pick up by 8:00 AM tomorrow", 14f, CINZA),
                    texto("The driver must arrive 15 minutes early.", 16f, ESCURO),
                    caixa(botao("Decline", Color.rgb(232, 236, 243), ESCURO).com(altura = 46, peso = 1f), botao("Accept load", AZUL, Color.WHITE).com(altura = 46, peso = 1f), deitada = true, entre = 10),
                    fundo = Color.WHITE, recuo = 16, entre = 10, raio = 16,
                ).com(),
                faixa("Get paid the same day", Color.rgb(0, 110, 90)).com(altura = 84),
                texto("Make sure the trailer is sealed before you leave the yard. If the seal is broken, call support right away.", 16f, ESCURO),
                caixa(texto("In transit", 14f, AZUL, true), texto("Delivered", 14f, CINZA), texto("Running late", 14f, CINZA), deitada = true, entre = 28),
                caixa(texto("Notifications", 16f, ESCURO), texto("Let me know when a new load shows up", 14f, CINZA), entre = 4),
                caixa(texto("Dark mode", 16f, ESCURO), texto("Turn it on at night", 14f, CINZA), entre = 4),
                fundo = Color.rgb(243, 245, 249), recuo = 14, entre = 16,
            )
        }

        /** Uma conversa em tela escura, com uma resposta em português no meio. */
        fun conversa(contexto: Context, largura: Int, altura: Int) = TelaDeMentira(contexto, largura, altura) {
            val fundo = Color.rgb(12, 18, 24)
            val dele = Color.rgb(32, 44, 52)
            val meu = Color.rgb(0, 92, 75)
            fun fala(t: String, hora: String, cor: Int, lado: Int) = caixa(texto(t, 16f, Color.rgb(233, 237, 239)).com(-2), texto(hora, 11f, Color.rgb(134, 150, 160)).com(-2, lado = Gravity.END), fundo = cor, recuo = 10, entre = 3, raio = 12).com(-2, lado = lado)
            caixa(
                texto("Mike", 20f, Color.WHITE, true),
                fala("Hey, are you running late?", "10:42 AM", dele, Gravity.START),
                fala("Estou preso no trânsito.", "10:43 AM", meu, Gravity.END),
                fala("I'm stuck in traffic. I'll be there in half an hour.", "10:44 AM", meu, Gravity.END),
                fala("No worries, take your time.", "10:45 AM", dele, Gravity.START),
                fala("Let me know when you get to the gate and I'll open it for you.", "10:45 AM", dele, Gravity.START),
                fundo = fundo, recuo = 14, entre = 12,
            )
        }
    }
}
