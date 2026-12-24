package com.inglesnatela.app.flutuante

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityService.ScreenshotResult
import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.Display
import androidx.annotation.RequiresApi
import com.inglesnatela.app.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/** Fotografa a tela e lê o que está escrito nela, pelo que os apps informam e pela imagem. */
class Captura(private val servico: AccessibilityService, private val lerImagem: LerImagem) {
    /** [sairDaFrente] tira o botão da foto; [fotografei] avisa que ela já foi tirada. */
    suspend fun ler(tela: Area, sairDaFrente: suspend () -> Unit, fotografei: () -> Unit): Leitura = coroutineScope {
        val prazo = SystemClock.elapsedRealtime() + TEMPO_DOS_APPS * servico.resources.getInteger(R.integer.lentidao)
        val lido = async(Dispatchers.Default) { lerJanelas(servico.windows.comoJanelas(), tela) { isActive && SystemClock.elapsedRealtime() < prazo } }
        sairDaFrente()
        // Antes do Android 11 não há foto: vale só o que os apps informam.
        val foto = if (Build.VERSION.SDK_INT >= 30) fotografar(tela) else null
        fotografei()
        val imagem = foto?.let {
            try {
                lerImagem.ler(it)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(MARCA, "leitura da imagem", e)
                null
            }
        }
        withContext(Dispatchers.Default) { montarLeitura(lido.await(), foto?.let(::FotoDaTela), imagem, tela) }
    }

    @RequiresApi(30)
    private suspend fun fotografar(tela: Area): Bitmap? {
        repeat(TENTATIVAS) {
            var erro = 0
            val resultado = suspendCancellableCoroutine<ScreenshotResult?> { espera ->
                servico.takeScreenshot(Display.DEFAULT_DISPLAY, servico.mainExecutor, object : AccessibilityService.TakeScreenshotCallback {
                    override fun onSuccess(foto: ScreenshotResult) = espera.resume(foto) { _, sobra, _ -> sobra.hardwareBuffer.close() }
                    override fun onFailure(codigo: Int) { erro = codigo; espera.resume(null) }
                })
            }
            if (resultado != null) return withContext(Dispatchers.Default) { resultado.comoImagem(tela) }
            Log.w(MARCA, "sem foto da tela: $erro")
            // O Android só deixa tirar três fotos por segundo.
            if (erro != AccessibilityService.ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT) return null
            delay(ENTRE_FOTOS)
        }
        return null
    }

    /** Uma cópia que dá para ler ponto a ponto, do tamanho exato da tela. */
    @RequiresApi(30)
    private fun ScreenshotResult.comoImagem(tela: Area): Bitmap? = hardwareBuffer.use { guardada ->
        val daPlaca = Bitmap.wrapHardwareBuffer(guardada, colorSpace) ?: return null
        val copia = daPlaca.copy(Bitmap.Config.ARGB_8888, false).also { daPlaca.recycle() }
        if (copia.width == tela.largura && copia.height == tela.altura) copia else Bitmap.createScaledBitmap(copia, tela.largura, tela.altura, true)
    }

    private companion object {
        const val TEMPO_DOS_APPS = 1_500L
        const val TENTATIVAS = 3
        const val ENTRE_FOTOS = 350L
        const val MARCA = "InglesNaTela"
    }
}
