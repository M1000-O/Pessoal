package com.inglesnatela.app.flutuante

import android.content.Context
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.WindowManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class BolhaTest {
    private val livre = Area(0, 80, 1000, 1900)
    private val lugar = LugarDaBolha(livre, lado = 140, recuo = 10)
    private val feito = ArrayList<String>()
    private val contexto = RuntimeEnvironment.getApplication()

    private val aoUsar = object : Bolha.AoUsar {
        override fun tocar() { feito += "tocar" }
        override fun segurar() { feito += "segurar" }
        override fun esconder() { feito += "esconder" }
        override fun mudarDeLugar(x: Float, y: Float) { feito += "lugar %.0f %.1f".format(java.util.Locale.ROOT, x, y) }
    }

    @Test fun `fica encostada em um dos lados, dentro da tela`() {
        assertEquals(Area(850, 754, 990, 894), lugar.em(1f, 0.4f))
        assertEquals(Area(10, 90, 150, 230), lugar.em(0f, 0f))
        assertEquals(Area(850, 1750, 990, 1890), lugar.em(1f, 1f))
    }

    @Test fun `solta em qualquer lugar vai para o lado mais perto, na mesma altura`() {
        assertEquals(0f to 0.4f, lugar.encostar(200, 754))
        assertEquals(1f to 0.4f, lugar.encostar(600, 754))
        assertEquals("passou da borda", 1f to 1f, lugar.encostar(950, 5000))
    }

    private fun bolha(): Bolha = Bolha(contexto, contexto.getSystemService(Context.WINDOW_SERVICE) as WindowManager, aoUsar).also { it.mostrar(livre, 1f, 0.4f) }

    private fun Bolha.dedo(acao: Int, x: Float, y: Float) = janela.dispatchTouchEvent(MotionEvent.obtain(SystemClock.uptimeMillis(), SystemClock.uptimeMillis(), acao, x, y, 0))
    private fun passar(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    @Test fun `toque curto traduz e segurar abre o escrever`() {
        val b = bolha()
        b.dedo(MotionEvent.ACTION_DOWN, 900f, 800f)
        passar(80)
        b.dedo(MotionEvent.ACTION_UP, 902f, 801f)
        assertEquals(listOf("tocar"), feito)
        b.dedo(MotionEvent.ACTION_DOWN, 900f, 800f)
        passar(900)
        b.dedo(MotionEvent.ACTION_UP, 900f, 800f)
        assertEquals("segurar não conta como toque também", listOf("tocar", "segurar"), feito)
    }

    @Test fun `arrastar muda de lugar e nao traduz`() {
        val b = bolha()
        b.dedo(MotionEvent.ACTION_DOWN, 900f, 800f)
        b.dedo(MotionEvent.ACTION_MOVE, 500f, 1000f)
        b.dedo(MotionEvent.ACTION_MOVE, 100f, 1200f)
        passar(900)
        b.dedo(MotionEvent.ACTION_UP, 100f, 1200f)
        assertEquals(listOf("lugar 0 0.6"), feito)
        assertTrue("ficou do outro lado: ${b.area}", b.area.esquerda in 0..10)
    }

    @Test fun `solta em cima do x some da tela`() {
        val b = bolha()
        b.dedo(MotionEvent.ACTION_DOWN, b.area.meioX.toFloat(), b.area.meioY.toFloat())
        b.dedo(MotionEvent.ACTION_MOVE, 600f, 1500f)
        val x = b.lixo!!
        b.dedo(MotionEvent.ACTION_MOVE, x.meioX.toFloat(), x.meioY.toFloat())
        b.dedo(MotionEvent.ACTION_UP, x.meioX.toFloat(), x.meioY.toFloat())
        assertEquals(listOf("esconder"), feito)
        assertEquals("o x some junto", null, b.lixo)
    }

    @Test fun `e pequena e muda para o tamanho escolhido sem sair do lugar`() {
        val b = bolha()
        val d = contexto.resources.displayMetrics.density
        assertEquals(40 * d, b.area.largura.toFloat(), 1f)
        b.mostrar(livre, 1f, 0.4f, tamanho = 1.4f)
        assertEquals(56 * d, b.area.largura.toFloat(), 1f)
        assertEquals("continua encostada na borda", livre.direita - 4 * d, b.area.direita.toFloat(), 1f)
        assertEquals(b.area, b.lugar(livre, 1f, 0.4f, tamanho = 1.4f))
    }

    @Test fun `depois que o celular gira ela continua na tela`() {
        val b = bolha()
        val deitada = Area(0, 60, 1900, 1000)
        b.mostrar(deitada, 1f, 0.4f)
        assertTrue("${b.area}", deitada.cobre(b.area) == 1f && b.area.direita > 1850)
    }
}
