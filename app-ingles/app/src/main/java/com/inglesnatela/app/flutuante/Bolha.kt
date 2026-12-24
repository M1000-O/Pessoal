package com.inglesnatela.app.flutuante

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import androidx.compose.ui.graphics.toArgb
import com.inglesnatela.app.R
import com.inglesnatela.app.telas.Cores
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Onde o botão pode ficar: encostado em um dos lados da tela, sem cobrir as barras do Android. [livre] é a tela sem elas. */
class LugarDaBolha(private val livre: Area, private val lado: Int, private val recuo: Int) {
    private val sobraX = livre.largura - lado - recuo * 2
    private val sobraY = livre.altura - lado - recuo * 2

    /** [x] e [y] vão de 0 a 1: assim o lugar escolhido vale também com o celular deitado. */
    fun em(x: Float, y: Float): Area {
        val esquerda = livre.esquerda + recuo + (sobraX * x.coerceIn(0f, 1f)).roundToInt()
        val topo = livre.topo + recuo + (sobraY * y.coerceIn(0f, 1f)).roundToInt()
        return Area(esquerda, topo, esquerda + lado, topo + lado)
    }

    /** O lado mais perto de onde o botão foi solto, na mesma altura. */
    fun encostar(esquerda: Int, topo: Int): Pair<Float, Float> {
        val y = ((topo - livre.topo - recuo).toFloat() / sobraY.coerceAtLeast(1)).coerceIn(0f, 1f)
        return (if (esquerda + lado / 2 < livre.meioX) 0f else 1f) to (y * 1000).roundToInt() / 1000f
    }
}

/** O botão redondo que fica por cima dos outros apps. */
class Bolha(private val contexto: Context, private val janelas: WindowManager, private val aoUsar: AoUsar) {
    interface AoUsar {
        fun tocar()
        fun segurar()
        fun esconder()
        /** De 0 a 1, como em [LugarDaBolha]. */
        fun mudarDeLugar(x: Float, y: Float)
    }

    private val d = contexto.resources.displayMetrics.density
    private var tamanho = 1f
    private var lado = lado(tamanho)
    private val recuo = (4 * d).roundToInt()
    private var livre = Area(0, 0, lado, lado)
    private lateinit var lugar: LugarDaBolha
    private val params = parametros(lado).apply { title = "Inglês na Tela" }
    private val desenho = Desenho(contexto)
    private var naTela = false
    private var xDoLixo: View? = null

    val janela: View get() = desenho
    val area get() = Area(params.x, params.y, params.x + lado, params.y + lado)
    /** Onde soltar o botão para ele sumir; só existe enquanto ele é arrastado. */
    var lixo: Area? = null
        private set

    private fun lado(tamanho: Float) = (TAMANHO * d * tamanho).roundToInt()

    /** Onde o botão fica quando está à vista. */
    fun lugar(livre: Area, x: Float, y: Float, tamanho: Float = 1f): Area = LugarDaBolha(livre, lado(tamanho), recuo).em(x, y)

    fun mostrar(livre: Area, x: Float, y: Float, tamanho: Float = this.tamanho) {
        this.livre = livre
        this.tamanho = tamanho
        lado = lado(tamanho)
        params.width = lado
        params.height = lado
        lugar = LugarDaBolha(livre, lado, recuo)
        lugar.em(x, y).let { params.x = it.esquerda; params.y = it.topo }
        if (naTela) janelas.updateViewLayout(desenho, params) else janelas.addView(desenho, params)
        naTela = true
        desenho.visibility = View.VISIBLE
    }

    /** Sai da frente sem perder o lugar, para a foto da tela. */
    fun sumir() {
        desenho.visibility = View.INVISIBLE
    }

    fun tirar() {
        guardarLixo()
        if (naTela) janelas.removeViewImmediate(desenho)
        naTela = false
    }

    private fun arrastar(x: Int, y: Int) {
        params.x = x
        params.y = y
        janelas.updateViewLayout(desenho, params)
        if (xDoLixo == null) {
            val a = Area(livre.meioX - lado / 2, livre.base - lado * 2, livre.meioX - lado / 2 + lado, livre.base - lado)
            xDoLixo = Lixo(contexto).also { janelas.addView(it, parametros(lado, tocavel = false).apply { this.x = a.esquerda; this.y = a.topo }) }
            lixo = a
        }
        xDoLixo?.isActivated = emCimaDoLixo()
    }

    private fun emCimaDoLixo() = lixo?.let { hypot((it.meioX - area.meioX).toDouble(), (it.meioY - area.meioY).toDouble()) < lado * 0.9 } == true

    private fun soltar() {
        val some = emCimaDoLixo()
        guardarLixo()
        if (some) return aoUsar.esconder()
        val (x, y) = lugar.encostar(params.x, params.y)
        mostrar(livre, x, y)
        aoUsar.mudarDeLugar(x, y)
    }

    private fun guardarLixo() {
        xDoLixo?.let(janelas::removeViewImmediate)
        xDoLixo = null
        lixo = null
    }

    @SuppressLint("ViewConstructor")
    private inner class Desenho(contexto: Context) : View(contexto) {
        private val tinta = Paint(Paint.ANTI_ALIAS_FLAG)
        private val icone: Drawable = contexto.getDrawable(R.drawable.icone_frente)!!
        private val folga = ViewConfiguration.get(contexto).scaledTouchSlop
        private val segurou = Runnable { esperando = false; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); aoUsar.segurar() }
        /** O dedo desceu e ainda não se sabe se é toque, demora ou arrasto. */
        private var esperando = false
        private var arrastando = false
        private var dedoX = 0f
        private var dedoY = 0f
        private var deX = 0
        private var deY = 0

        init {
            contentDescription = "Traduzir a tela"
            isClickable = true
            isLongClickable = true
        }

        override fun onLayout(mudou: Boolean, esquerda: Int, topo: Int, direita: Int, base: Int) {
            // O gesto de voltar também começa na borda; em cima do botão vale o toque nele.
            if (Build.VERSION.SDK_INT >= 29) systemGestureExclusionRects = listOf(Rect(0, 0, width, height))
        }

        override fun onDraw(canvas: Canvas) {
            val meio = width / 2f
            tinta.style = Paint.Style.FILL
            tinta.color = Cores.Fundo.toArgb()
            canvas.drawCircle(meio, meio, meio - d, tinta)
            tinta.style = Paint.Style.STROKE
            tinta.strokeWidth = 1.5f * d
            tinta.color = Cores.Portugues.toArgb()
            canvas.drawCircle(meio, meio, meio - d * 1.5f, tinta)
            // O desenho do ícone ocupa o miolo; a moldura dele passa das bordas do botão.
            val sobra = (width * 0.28f).roundToInt()
            icone.setBounds(-sobra, -sobra, width + sobra, height + sobra)
            icone.draw(canvas)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    esperando = true
                    arrastando = false
                    dedoX = e.rawX; dedoY = e.rawY; deX = params.x; deY = params.y
                    postDelayed(segurou, ViewConfiguration.getLongPressTimeout().toLong())
                }
                MotionEvent.ACTION_MOVE -> {
                    if (esperando && hypot(e.rawX - dedoX, e.rawY - dedoY) > folga) { esperando = false; arrastando = true; removeCallbacks(segurou) }
                    if (arrastando) arrastar(deX + (e.rawX - dedoX).roundToInt(), deY + (e.rawY - dedoY).roundToInt())
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    removeCallbacks(segurou)
                    if (arrastando) soltar() else if (esperando && e.actionMasked == MotionEvent.ACTION_UP) performClick()
                    esperando = false
                    arrastando = false
                }
            }
            return true
        }

        override fun performClick(): Boolean {
            super.performClick()
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            aoUsar.tocar()
            return true
        }

        override fun performLongClick(): Boolean {
            aoUsar.segurar()
            return true
        }
    }

    /** O ✕ que aparece embaixo enquanto o botão é arrastado; acende quando ele está em cima. */
    private class Lixo(contexto: Context) : View(contexto) {
        private val tinta = Paint(Paint.ANTI_ALIAS_FLAG)
        private val x: Drawable = contexto.getDrawable(R.drawable.ic_fechar)!!.mutate()

        override fun onDraw(canvas: Canvas) {
            val meio = width / 2f
            tinta.color = (if (isActivated) Cores.Erro else Cores.Superficie).toArgb()
            canvas.drawCircle(meio, meio, meio, tinta)
            x.setTint((if (isActivated) Cores.Fundo else Cores.Texto).toArgb())
            val sobra = width / 4
            x.setBounds(sobra, sobra, width - sobra, height - sobra)
            x.draw(canvas)
        }

        override fun dispatchSetActivated(activated: Boolean) = invalidate()
    }

    private companion object {
        /** Pequeno, para tampar pouco do app de baixo. */
        const val TAMANHO = 40

        fun parametros(lado: Int, tocavel: Boolean = true) = WindowManager.LayoutParams(
            lado, lado, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                if (tocavel) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply { naTelaInteira() }
    }
}

/** Conta as posições a partir do canto da tela, e não de onde acabam as barras do Android ou a câmera. */
fun WindowManager.LayoutParams.naTelaInteira() {
    gravity = Gravity.TOP or Gravity.START
    layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    if (Build.VERSION.SDK_INT >= 30) { fitInsetsTypes = 0; isFitInsetsIgnoringVisibility = true }
}
