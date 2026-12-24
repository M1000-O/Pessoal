package com.inglesnatela.app.telas

import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.height
import com.inglesnatela.app.Pecas
import com.inglesnatela.app.PecasDeTeste
import com.inglesnatela.app.nucleo.treino.DIA
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class TelasTest {
    @get:Rule val tela = createComposeRule()
    private lateinit var pecas: Pecas

    @Before fun montar() {
        pecas = PecasDeTeste.montar()
        pecas.preferencias.mudar { it.copy(boasVindasVistas = true, novasPorDia = 0) }
    }

    private fun abrir(aba: Aba = Aba.TRADUZIR) = tela.setContent { AppInteiro(pecas, abaInicial = aba) }
    private fun escrever(texto: String) = tela.onNode(hasSetTextAction()).performTextInput(texto)

    @Test fun `traduz enquanto escreve e salva`() {
        abrir()
        escrever("The truck broke down on the highway.")
        tela.esperar("O caminhão quebrou na rodovia.")
        tela.onNodeWithText("Salvar").performScrollTo().performClick()
        tela.esperar("Salvo")
        assertEquals("The truck broke down on the highway." to "O caminhão quebrou na rodovia.", pecas.banco.salvos.value.single().let { it.en to it.pt })
        tela.onNodeWithText("Salvo").performScrollTo().performClick()
        tela.esperar("Salvar")
        assertTrue(pecas.banco.salvos.value.isEmpty())
    }

    @Test fun `portugues vira ingles sem escolher a direcao`() {
        abrir()
        escrever("O caminhão está na estrada.")
        tela.esperar("The truck is on the road.")
        tela.onNodeWithText("português → inglês").assertIsDisplayed()
    }

    @Test fun `tocar em uma palavra abre o cartao dela`() {
        abrir()
        escrever("I saw him yesterday.")
        tela.esperar("Eu o vi ontem.")
        tela.onNode(hasText("I saw him yesterday.") and !hasSetTextAction()).tocarNaPalavra("saw")
        tela.esperar("passado de see")
        tela.onNodeWithText("ver").assertIsDisplayed()
        tela.onNodeWithContentDescription("Salvar see").performClick()
        assertEquals(Triple("see", "ver", "I saw him yesterday."), pecas.banco.salvos.value.single().let { Triple(it.en, it.pt, it.frase) })
    }

    @Test fun `buscar went abre go`() {
        abrir(Aba.DICIONARIO)
        escrever("went")
        tela.esperar("passado de go")
        tela.onNodeWithText("passado de go").performClick()
        tela.esperar("Abrir go")
        tela.onNodeWithText("ir, ", substring = true).assertExists()
        tela.onNodeWithText("Abrir go").performScrollTo().performClick()
        tela.esperar("went")
        tela.onNodeWithText("go").assertExists()
    }

    @Test fun `da para diminuir a letra do app inteiro`() {
        fun altura(texto: String) = tela.onNodeWithText(texto).getUnclippedBoundsInRoot().height
        abrir(Aba.AJUSTES)
        val antes = altura("Seu nível")
        repeat(4) { tela.onNodeWithContentDescription("Diminuir a letra").performScrollTo().performClick() }
        tela.onNodeWithText("80%").assertExists()
        assertEquals(antes.value * 0.8f, altura("Seu nível").value, 1f)
        assertEquals(0.8f, pecas.preferencias.ajustes.value.letra, 0.001f)
        // A folha que sobe com uma palavra fica do mesmo tamanho que o resto.
        tela.onNodeWithText("Traduzir").performClick()
        escrever("I saw him yesterday.")
        tela.esperar("Eu o vi ontem.")
        tela.onNode(hasText("I saw him yesterday.") and !hasSetTextAction()).tocarNaPalavra("saw")
        tela.esperar("passado de see")
        val pequena = altura("passado de see")
        pecas.preferencias.mudar { it.copy(letra = 1f) }
        tela.waitForIdle()
        assertEquals(altura("passado de see").value * 0.8f, pequena.value, 1f)
    }

    @Test fun `a letra tem um minimo e um maximo`() {
        abrir(Aba.AJUSTES)
        repeat(12) { tela.onNodeWithContentDescription("Diminuir a letra").performScrollTo().performClick() }
        tela.onNodeWithText("60%").assertExists()
        repeat(20) { tela.onNodeWithContentDescription("Aumentar a letra").performScrollTo().performClick() }
        tela.onNodeWithText("140%").assertExists()
    }

    @Test fun `da para mudar o tamanho do botao flutuante`() {
        val app = RuntimeEnvironment.getApplication()
        Settings.Secure.putString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "${app.packageName}/x")
        abrir(Aba.AJUSTES)
        repeat(2) { tela.onNodeWithContentDescription("Aumentar o botão").performScrollTo().performClick() }
        assertEquals(1.2f, pecas.preferencias.ajustes.value.botao, 0.001f)
        repeat(9) { tela.onNodeWithContentDescription("Diminuir o botão").performScrollTo().performClick() }
        assertEquals(0.8f, pecas.preferencias.ajustes.value.botao, 0.001f)
        repeat(9) { tela.onNodeWithContentDescription("Aumentar o botão").performScrollTo().performClick() }
        assertEquals(1.4f, pecas.preferencias.ajustes.value.botao, 0.001f)
        assertEquals("a letra é outra coisa", 1f, pecas.preferencias.ajustes.value.letra, 0.001f)
    }

    @Test fun `com o celular deitado a resposta aparece inteira e o menu some`() {
        RuntimeEnvironment.setQualifiers("w740dp-h360dp-land-xhdpi")
        pecas.banco.salvar("load", "carga", "teste").let { pecas.banco.guardar(it.copy(proximo = 0)) }
        abrir(Aba.TREINAR)
        tela.esperar("Começar")
        tela.onNodeWithText("Dicionário").assertExists()
        tela.onNodeWithText("Começar").performClick()
        tela.esperar("Mostrar resposta")
        tela.onNodeWithText("Dicionário").assertDoesNotExist()
        tela.onNodeWithText("Mostrar resposta").performClick()
        tela.esperar("carga")
        tela.onNodeWithText("carga").assertIsDisplayed()
    }

    @Test fun `treino de tres itens chega ao fim`() {
        val ontem = System.currentTimeMillis() - DIA
        for ((en, pt) in listOf("load" to "carga", "driver" to "motorista", "road" to "estrada")) {
            val s = pecas.banco.salvar(en, pt, "teste")
            pecas.banco.guardar(s.copy(proximo = ontem))
        }
        abrir(Aba.TREINAR)
        tela.esperar("3 para rever")
        tela.onNodeWithText("Começar").performClick()
        repeat(3) {
            tela.esperar("Mostrar resposta")
            tela.onNodeWithText("Mostrar resposta").performClick()
            tela.esperar("Bom")
            tela.onNodeWithText("Bom").performClick()
        }
        tela.esperar("Treino feito")
        tela.onNodeWithText("3 de 3", substring = true).assertExists()
        assertTrue(pecas.banco.salvos.value.all { it.repeticoes == 1 && it.proximo > System.currentTimeMillis() })
    }
}
