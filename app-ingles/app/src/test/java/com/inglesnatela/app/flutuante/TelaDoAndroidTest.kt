package com.inglesnatela.app.flutuante

import android.graphics.Rect
import android.graphics.RectF
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TelaDoAndroidTest {
    @Test fun `conta o que cada item da tela tem`() {
        val raiz = noDoAndroid(Area(0, 0, 1000, 2000), filhos = listOf(
            noDoAndroid(Area(40, 100, 400, 150), "Accept load") { className = "android.widget.Button"; isClickable = true },
            noDoAndroid(Area(40, 200, 400, 250)) { hintText = "Search loads" },
            noDoAndroid(Area(40, 300, 400, 350), "••••") { isPassword = true },
            noDoAndroid(Area(40, 400, 400, 450)) { contentDescription = "Back" },
            noDoAndroid(Area(40, 2400, 400, 2450), "Hidden") { isVisibleToUser = false },
        )).comoNo()
        val (botao, busca, senha, volta, escondido) = raiz.filhos.toList()
        assertEquals("Accept load", botao.texto)
        assertEquals(Area(40, 100, 400, 150), botao.area)
        assertEquals("android.widget.Button", botao.classe)
        assertTrue(botao.clicavel && botao.visivel && !botao.senha)
        assertEquals("a dica de um campo vazio também está escrita na tela", "Search loads", busca.texto)
        assertTrue(senha.senha)
        assertEquals("Back", volta.descricao)
        assertFalse(escondido.visivel)
        assertNull("sem ligação com o app não dá para saber o lugar das letras", botao.detalhes())
    }

    @Test fun `cada janela sabe de que tipo ela e`() {
        fun janela(tipo: Int, area: Area, titulo: String) = janelaDoAndroid(tipo, area, noDoAndroid(area, titulo))
        val janelas = listOf(
            janela(AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY, Area(900, 800, 1000, 900), "nosso botão"),
            janela(AccessibilityWindowInfo.TYPE_INPUT_METHOD, Area(0, 1300, 1000, 2000), "teclado"),
            janela(AccessibilityWindowInfo.TYPE_SYSTEM, Area(0, 0, 1000, 80), "relógio"),
            janela(AccessibilityWindowInfo.TYPE_APPLICATION, Area(0, 0, 1000, 2000), "Loads"),
        ).comoJanelas()
        assertEquals(listOf(TipoDeJanela.OUTRA, TipoDeJanela.TECLADO, TipoDeJanela.SISTEMA, TipoDeJanela.APP), janelas.map { it.tipo })
        assertEquals("Loads", janelas.last().raiz()!!.texto)
        assertEquals(listOf("Loads"), lerJanelas(janelas, Area(0, 0, 1000, 2000)).textos.map { it.texto.texto })
    }

    @Test fun `o lugar das letras vem com buracos quando uma parte esta fora da tela`() {
        val letras = lugaresDasLetras(arrayOf(RectF(10.4f, 20f, 29.6f, 60f), null, RectF(30f, 20f, 50f, 60f)))
        assertEquals(listOf(Area(10, 20, 30, 60), null, Area(30, 20, 50, 60)), letras)
    }

    companion object {
        fun noDoAndroid(area: Area, texto: String? = null, filhos: List<AccessibilityNodeInfo> = emptyList(), mais: AccessibilityNodeInfo.() -> Unit = {}): AccessibilityNodeInfo =
            AccessibilityNodeInfo.obtain().apply {
                setBoundsInScreen(Rect(area.esquerda, area.topo, area.direita, area.base))
                text = texto
                isVisibleToUser = true
                className = "android.widget.TextView"
                packageName = "com.fretes"
                for (f in filhos) org.robolectric.Shadows.shadowOf(this).addChild(f)
                mais()
            }

        fun janelaDoAndroid(tipo: Int, area: Area, raiz: AccessibilityNodeInfo): AccessibilityWindowInfo = AccessibilityWindowInfo.obtain().also {
            val sombra = org.robolectric.Shadows.shadowOf(it)
            sombra.setType(tipo)
            sombra.setBoundsInScreen(Rect(area.esquerda, area.topo, area.direita, area.base))
            sombra.setRoot(raiz)
        }
    }
}
