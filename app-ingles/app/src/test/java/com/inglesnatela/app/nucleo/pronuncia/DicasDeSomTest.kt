package com.inglesnatela.app.nucleo.pronuncia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DicasDeSomTest {
    private fun titulos(palavra: String, ipa: String) = dicasDeSom(palavra, ipa).map { it.titulo }

    @Test fun `th dos dois tipos`() {
        assertTrue(titulos("think", "/ˈθɪŋk/").first() == "TH soprado")
        assertTrue(titulos("mother", "/ˈməðɝ/").first() == "TH com voz")
    }

    @Test fun `ed no fim tem tres sons`() {
        fun ed(palavra: String, ipa: String) = dicasDeSom(palavra, ipa).single { it.titulo == "-ed no fim" }.texto
        assertTrue(ed("worked", "/ˈwɝkt/").contains("“t”"))
        assertTrue(ed("played", "/ˈpɫeɪd/").contains("“d”"))
        assertTrue(ed("wanted", "/ˈwɔntɪd/").contains("“id”"))
        assertTrue("red não é passado", titulos("red", "/ˈɹɛd/").none { it == "-ed no fim" })
        assertTrue("need não é passado", titulos("need", "/ˈnid/").none { it == "-ed no fim" })
    }

    @Test fun `letra que nao se fala`() {
        for ((palavra, ipa, letra) in listOf(
            Triple("know", "/ˈnoʊ/", "K"), Triple("write", "/ˈɹaɪt/", "W"), Triple("hour", "/ˈaʊɝ/", "H"), Triple("could", "/ˈkʊd/", "L"), Triple("walk", "/ˈwɔk/", "L"),
            Triple("listen", "/ˈɫɪsən/", "T"), Triple("climb", "/ˈkɫaɪm/", "B"), Triple("debt", "/ˈdɛt/", "B"), Triple("island", "/ˈaɪɫənd/", "S"), Triple("sign", "/ˈsaɪn/", "G"),
        )) assertTrue(palavra, "$letra mudo" in titulos(palavra, ipa))
        for ((palavra, ipa) in listOf("house" to "/ˈhaʊs/", "cold" to "/ˈkoʊɫd/", "after" to "/ˈæftɝ/", "number" to "/ˈnəmbɝ/", "signal" to "/ˈsɪɡnəɫ/")) assertTrue(palavra, titulos(palavra, ipa).none { "mudo" in it })
    }

    @Test fun `erros mais comuns do brasileiro`() {
        assertTrue("S no começo" in titulos("street", "/ˈstɹit/"))
        assertTrue("R inglês" in titulos("red", "/ˈɹɛd/"))
        assertTrue("H soprado" in titulos("head", "/ˈhɛd/"))
        assertTrue("I curto" in titulos("ship", "/ˈʃɪp/"))
        assertTrue("I longo" in titulos("sheep", "/ˈʃip/"))
        assertTrue("A de “cat”" in titulos("bad", "/ˈbæd/"))
        assertTrue("T antes de I" in titulos("team", "/ˈtim/"))
        assertTrue("Fim seco" in titulos("book", "/ˈbʊk/"))
        assertTrue("M no fim" in titulos("gym", "/ˈdʒɪm/"))
        assertTrue("L no fim" in titulos("ball", "/ˈbɔɫ/"))
    }

    @Test fun `i e u antes de r nao sao longos`() {
        assertTrue("I longo" !in titulos("hear", "/ˈhiɹ/"))
        assertTrue("U longo" !in titulos("poor", "/ˈpuɹ/"))
    }

    @Test fun `ed britanico depois de som sem voz e t`() {
        assertTrue(dicasDeSom("laughed", "/lˈɑːfd/", Sotaque.BRITANICO).single { it.titulo == "-ed no fim" }.texto.contains("“t”"))
    }

    @Test fun `no maximo tres e nenhuma repetida`() {
        for ((palavra, ipa) in listOf("strengths" to "/ˈstɹɛŋkθs/", "thirteenth" to "/ˈθɝˈtinθ/", "three" to "/ˈθɹi/")) {
            val t = titulos(palavra, ipa)
            assertTrue("$palavra: $t", t.size in 1..3)
            assertEquals(t, t.distinct())
        }
    }

    @Test fun `ingles britanico tambem`() {
        assertTrue("TH soprado" in titulos("think", "/θˈɪŋk/"))
        assertTrue("I longo" in titulos("sheep", "/ʃˈiːp/"))
    }
}
