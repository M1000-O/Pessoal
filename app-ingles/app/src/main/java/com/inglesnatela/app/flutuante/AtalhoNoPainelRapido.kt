package com.inglesnatela.app.flutuante

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.annotation.RequiresApi
import com.inglesnatela.app.AtividadePrincipal
import com.inglesnatela.app.R
import com.inglesnatela.app.pecas

/** "Traduzir a tela" no painel que desce do alto da tela, para quem não quer o botão sempre à vista. */
class AtalhoNoPainelRapido : TileService() {
    override fun onStartListening() {
        qsTile?.apply { state = Tile.STATE_INACTIVE }?.updateTile()
    }

    override fun onClick() = if (isLocked) unlockAndRun(::traduzir) else traduzir()

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun traduzir() {
        pecas.botaoNaTela?.let { return it.traduzirPorBaixoDoPainel() }
        // Com o serviço desligado, o caminho é mostrar como se liga.
        val pedido = AtividadePrincipal.nosAjustes(this).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 0, pedido, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        else @Suppress("DEPRECATION") startActivityAndCollapse(pedido)
    }

    companion object {
        /** O Android pergunta à pessoa se ela quer pôr o atalho no painel. */
        @RequiresApi(33)
        fun oferecer(contexto: Context) = contexto.getSystemService(StatusBarManager::class.java).requestAddTileService(
            ComponentName(contexto, AtalhoNoPainelRapido::class.java), contexto.getString(R.string.atalho), Icon.createWithResource(contexto, R.drawable.ic_traduzir), contexto.mainExecutor,
        ) { if (it == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) Toast.makeText(contexto, "O atalho já está no painel.", Toast.LENGTH_SHORT).show() }
    }
}
