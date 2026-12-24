package com.inglesnatela.app.telas

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inglesnatela.app.Pecas
import com.inglesnatela.app.R
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.traducao.Origem
import com.inglesnatela.app.nucleo.treino.Salvo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

enum class Aba(val nome: String, @DrawableRes val desenho: Int) {
    TRADUZIR("Traduzir", R.drawable.ic_traduzir),
    DICIONARIO("Dicionário", R.drawable.ic_dicionario),
    TREINAR("Treinar", R.drawable.ic_treinar),
    AJUSTES("Ajustes", R.drawable.ic_ajustes),
}

/** O que sobe por cima da tela: uma palavra tocada ou uma frase salva. */
sealed interface Folha {
    data class Palavra(val toque: Toque) : Folha
    data class Frase(val frase: FraseTraduzida) : Folha
}

/** Onde a pessoa está no app e o que há em cada tela. Continua vivo quando o celular gira. */
@Stable
class ModeloDoApp(val pecas: Pecas, val escopo: CoroutineScope, abaInicial: Aba = Aba.TRADUZIR) {
    var aba by mutableStateOf(abaInicial)
    var folha: Folha? by mutableStateOf(null)
    val traducao = ModeloDeTraducao(pecas, escopo)
    val dicionario = ModeloDoDicionario(pecas, escopo)
    val treino = ModeloDeTreino(pecas, escopo)

    /** Durante o treino o menu some, para sobrar espaço e não haver toque errado. */
    val treinando get() = aba == Aba.TREINAR && treino.atual != null

    fun abrirPalavra(palavra: String, lingua: Lingua) {
        folha = null
        dicionario.abrir(palavra, lingua)
        aba = Aba.DICIONARIO
    }

    fun abrirSalvo(s: Salvo) {
        folha = if (' ' in s.en.trim()) Folha.Frase(FraseTraduzida(s.en, s.pt, Lingua.EN, Origem.MOTOR, emptyList(), emptyList())) else Folha.Palavra(Toque(s.en, 0, Lingua.EN))
    }
}

@Composable
fun AppInteiro(pecas: Pecas, abaInicial: Aba = Aba.TRADUZIR) {
    val escopo = rememberCoroutineScope()
    AppInteiro(remember { ModeloDoApp(pecas, escopo, abaInicial) })
}

@Composable
fun AppInteiro(modelo: ModeloDoApp) = CompositionLocalProvider(LocalPecas provides modelo.pecas) {
    Tema {
        val ajustes by modelo.pecas.preferencias.ajustes.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) { modelo.pecas.aquecer() }
        // O botão flutuante é para os outros apps; aqui ele só aparece onde a pessoa liga e ajusta o botão.
        val ajustando = !ajustes.boasVindasVistas || modelo.aba == Aba.AJUSTES
        LifecycleResumeEffect(ajustando) {
            modelo.pecas.semBotao.value = !ajustando
            onPauseOrDispose { modelo.pecas.semBotao.value = false }
        }
        if (!ajustes.boasVindasVistas) Scaffold(containerColor = Cores.Fundo) { margem -> TelaBoasVindas({ modelo.pecas.preferencias.mudar { it.copy(boasVindasVistas = true) } }, Modifier.padding(margem)) }
        else BoxWithConstraints(Modifier.fillMaxSize()) {
            // Com o celular deitado falta altura: o menu vai para o lado.
            if (maxHeight < 480.dp && maxWidth > maxHeight) Row(Modifier.fillMaxSize()) { if (!modelo.treinando) MenuDoLado(modelo); Conteudo(modelo, Modifier.weight(1f)) {} }
            else Conteudo(modelo, Modifier) { MenuEmbaixo(modelo) }
        }
        modelo.folha?.let { FolhaAberta(modelo, it) }
    }
}

@Composable
private fun Conteudo(modelo: ModeloDoApp, modifier: Modifier, menu: @Composable () -> Unit) {
    val avisos = remember { SnackbarHostState() }
    Scaffold(modifier, bottomBar = { if (!modelo.treinando) menu() }, snackbarHost = { SnackbarHost(avisos) }, containerColor = Cores.Fundo) { margem ->
        val dentro = Modifier.padding(margem).consumeWindowInsets(margem).imePadding()
        val tocar: (Toque) -> Unit = { modelo.folha = Folha.Palavra(it) }
        when (modelo.aba) {
            Aba.TRADUZIR -> TelaTraduzir(modelo.traducao, tocar, dentro)
            Aba.DICIONARIO -> TelaDicionario(modelo.dicionario, tocar, { modelo.traducao.escrever(it); modelo.aba = Aba.TRADUZIR }, dentro)
            Aba.TREINAR -> TelaTreinar(
                modelo.treino, modelo::abrirSalvo,
                aoTirar = { s ->
                    modelo.pecas.banco.tirar(s.id)
                    modelo.escopo.launch {
                        avisos.currentSnackbarData?.dismiss()
                        if (avisos.showSnackbar("“${s.en.take(40)}” saiu dos salvos", "Desfazer") == SnackbarResult.ActionPerformed) modelo.pecas.banco.guardar(s)
                    }
                },
                tocar, dentro,
            )
            Aba.AJUSTES -> TelaAjustes({ modelo.escopo.launch { avisos.showSnackbar(it) } }, dentro)
        }
    }
}

/** Com letra grande no celular o nome cresce só até caber, em vez de aparecer cortado. */
@Composable
private fun NomeDaAba(aba: Aba) = ComLetraAte(1.25f) {
    Text(aba.nome, maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(8.sp, MaterialTheme.typography.labelMedium.fontSize, 0.5.sp))
}

@Composable
private fun MenuEmbaixo(modelo: ModeloDoApp) = NavigationBar(containerColor = Cores.Superficie) {
    for (aba in Aba.entries) NavigationBarItem(
        modelo.aba == aba, { modelo.aba = aba }, { Icone(aba.desenho, null, tamanho = 22.dp, cor = if (modelo.aba == aba) Cores.Portugues else Cores.Apagado) }, label = { NomeDaAba(aba) },
        colors = NavigationBarItemDefaults.colors(indicatorColor = Cores.Elevada, selectedTextColor = Cores.Texto, unselectedTextColor = Cores.Apagado),
    )
}

@Composable
private fun MenuDoLado(modelo: ModeloDoApp) = NavigationRail(containerColor = Cores.Superficie) {
    Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(2.dp)) {
        for (aba in Aba.entries) NavigationRailItem(
            modelo.aba == aba, { modelo.aba = aba }, { Icone(aba.desenho, null, tamanho = 22.dp, cor = if (modelo.aba == aba) Cores.Portugues else Cores.Apagado) }, label = { NomeDaAba(aba) },
            colors = NavigationRailItemDefaults.colors(indicatorColor = Cores.Elevada, selectedTextColor = Cores.Texto, unselectedTextColor = Cores.Apagado),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolhaAberta(modelo: ModeloDoApp, folha: Folha) = ModalBottomSheet({ modelo.folha = null }, sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)), containerColor = Cores.Superficie, contentWindowInsets = { WindowInsets(0) }) {
    ComLetraDoApp { Box(Modifier.verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.safeDrawing).padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
        when (folha) {
            is Folha.Palavra -> CartaoDePalavra(folha.toque, modelo::abrirPalavra)
            is Folha.Frase -> CartaoDeFrase(folha.frase, { modelo.folha = Folha.Palavra(it) })
        }
    } }
}
