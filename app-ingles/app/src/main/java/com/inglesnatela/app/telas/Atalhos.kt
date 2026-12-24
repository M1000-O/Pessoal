package com.inglesnatela.app.telas

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast

/** Abre uma tela do Android ou de outro app; responde falso se ela não existe neste aparelho. */
fun abrir(contexto: Context, pedido: Intent): Boolean = try {
    contexto.startActivity(pedido.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

fun abrirLoja(contexto: Context, app: String) {
    if (!abrir(contexto, Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$app")))) abrir(contexto, Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$app")))
}

fun abrirAcessibilidade(contexto: Context) = abrir(contexto, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

/** A tela do Android com as permissões deste app. */
fun abrirInformacoesDoApp(contexto: Context) = abrir(contexto, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", contexto.packageName, null)))

/** Se a pessoa já ligou o botão flutuante nas configurações de acessibilidade. */
fun botaoLigado(contexto: Context): Boolean =
    Settings.Secure.getString(contexto.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty().split(':').any { it.substringBefore('/') == contexto.packageName }

fun copiar(contexto: Context, texto: String) {
    contexto.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Inglês na Tela", texto))
    // Do Android 13 em diante o próprio sistema avisa que copiou.
    if (Build.VERSION.SDK_INT < 33) Toast.makeText(contexto, "Copiado", Toast.LENGTH_SHORT).show()
}

fun colado(contexto: Context): String = contexto.getSystemService(ClipboardManager::class.java).primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(contexto)?.toString().orEmpty()
