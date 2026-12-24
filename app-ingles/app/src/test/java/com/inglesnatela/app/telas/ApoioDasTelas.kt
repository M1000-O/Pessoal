package com.inglesnatela.app.telas

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult

/** Espera um texto aparecer; a tradução roda fora da tela e demora um pouco. */
fun ComposeTestRule.esperar(texto: String, parte: Boolean = false) =
    waitUntil("“$texto” não apareceu", 15_000) { onAllNodes(hasText(texto, substring = parte)).fetchSemanticsNodes().isNotEmpty() }

/** Toca no meio de uma palavra dentro de um texto. */
fun SemanticsNodeInteraction.tocarNaPalavra(palavra: String) {
    val no = fetchSemanticsNode()
    val texto = no.config.getOrNull(SemanticsProperties.Text)!!.first().text
    val medidas = ArrayList<TextLayoutResult>()
    no.config[SemanticsActions.GetTextLayoutResult].action!!(medidas)
    val meio = medidas.single().getBoundingBox(texto.indexOf(palavra) + palavra.length / 2).center
    performTouchInput { click(meio) }
}
