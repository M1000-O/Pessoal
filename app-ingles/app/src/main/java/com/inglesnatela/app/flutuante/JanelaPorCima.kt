package com.inglesnatela.app.flutuante

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.widget.FrameLayout
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * Uma janela por cima dos outros apps, com o conteúdo feito em Compose.
 *
 * O Compose foi feito para viver dentro de uma atividade, que diz quando ele pode trabalhar; aqui quem faz esse
 * papel é a própria janela. Ela é criada uma vez e fica escondida enquanto não é usada, para abrir na hora.
 */
class JanelaPorCima(contexto: Context, private val janelas: WindowManager, private val aoVoltar: () -> Unit, conteudo: @Composable () -> Unit) {
    private val dono = Dono()
    private val moldura = Moldura(contexto).apply {
        visibility = View.GONE
        setViewTreeLifecycleOwner(dono)
        setViewTreeSavedStateRegistryOwner(dono)
        addView(ComposeView(contexto).apply { setContent(conteudo) })
    }
    private val params = LayoutParams(
        0, 0, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        // Com a última, o teclado que estiver aberto no app de baixo continua onde está.
        LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_LAYOUT_NO_LIMITS or LayoutParams.FLAG_HARDWARE_ACCELERATED or LayoutParams.FLAG_ALT_FOCUSABLE_IM,
        PixelFormat.TRANSLUCENT,
    ).apply { naTelaInteira(); title = "Tradução do Inglês na Tela" }
    private var naTela = false

    fun por(area: Area) {
        params.x = area.esquerda
        params.y = area.topo
        params.width = area.largura
        params.height = area.altura
        if (naTela) janelas.updateViewLayout(moldura, params) else janelas.addView(moldura, params)
        naTela = true
    }

    fun mostrar(sim: Boolean) {
        moldura.visibility = if (sim) View.VISIBLE else View.GONE
    }

    fun tirar() {
        if (naTela) janelas.removeViewImmediate(moldura)
        naTela = false
        dono.lifecycle.currentState = Lifecycle.State.DESTROYED
    }

    private class Dono : SavedStateRegistryOwner {
        private val guardado = SavedStateRegistryController.create(this)
        override val lifecycle = LifecycleRegistry(this)
        override val savedStateRegistry get() = guardado.savedStateRegistry

        init {
            guardado.performRestore(null)
            lifecycle.currentState = Lifecycle.State.RESUMED
        }
    }

    /** Recebe o "Voltar" do celular, que chega como tecla até o Android 12 e como aviso nos mais novos. */
    private inner class Moldura(contexto: Context) : FrameLayout(contexto) {
        private val voltar = if (Build.VERSION.SDK_INT >= 33) OnBackInvokedCallback { aoVoltar() } else null

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (Build.VERSION.SDK_INT >= 33) findOnBackInvokedDispatcher()?.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, voltar!!)
        }

        override fun dispatchKeyEvent(tecla: KeyEvent): Boolean {
            if (tecla.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(tecla)
            if (tecla.action == KeyEvent.ACTION_UP && !tecla.isCanceled) aoVoltar()
            return true
        }
    }
}
