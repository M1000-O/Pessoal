package com.inglesnatela.app.telas

import android.os.Looper
import com.inglesnatela.app.Pecas
import com.inglesnatela.app.PecasDeTeste
import com.inglesnatela.app.nucleo.treino.DIA
import com.inglesnatela.app.nucleo.treino.Resposta
import com.inglesnatela.app.nucleo.treino.TipoDeExercicio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ModeloDeTreinoTest {
    private lateinit var pecas: Pecas
    private lateinit var modelo: ModeloDeTreino

    @Before fun montar() {
        pecas = PecasDeTeste.montar()
        pecas.preferencias.mudar { it.copy(nivel = "A1", novasPorDia = 3) }
        modelo = ModeloDeTreino(pecas, CoroutineScope(Dispatchers.Main.immediate))
    }

    private fun hoje() = modelo.hoje(pecas.banco.salvos.value)
    private fun esperar() = shadowOf(Looper.getMainLooper()).idle()

    @Test fun `palavras novas entram na agenda so de quem quer aprender`() {
        assertEquals(3, hoje().novas)
        modelo.comecar(); esperar()
        val primeira = modelo.atual!!
        assertEquals(TipoDeExercicio.CONHECER, primeira.tipo)
        assertTrue("ainda não foi salva", pecas.banco.salvos.value.isEmpty())
        modelo.conhecer(aprender = true)
        assertEquals(listOf(primeira.salvo.id), pecas.banco.salvos.value.map { it.id })
        val segunda = modelo.atual!!.salvo.en
        modelo.conhecer(aprender = false)
        modelo.conhecer(aprender = false)
        assertEquals("a nova volta para ser lembrada", TipoDeExercicio.ENTENDER to primeira.salvo.id, modelo.atual!!.let { it.tipo to it.salvo.id })
        modelo.responder(Resposta.BOM)
        assertNull(modelo.atual)
        assertEquals(1, modelo.resumo!!.acertos)
        assertEquals(1, pecas.banco.salvos.value.single().repeticoes)
        // Hoje ainda cabem duas; a que já era conhecida não volta.
        assertEquals(2, hoje().novas)
        modelo.comecar(); esperar()
        assertTrue(modelo.atual!!.salvo.en != segunda)
    }

    @Test fun `errar conta uma vez so e a palavra volta no fim`() {
        pecas.preferencias.mudar { it.copy(novasPorDia = 0) }
        for (en in listOf("load", "road")) pecas.banco.guardar(pecas.banco.salvar(en, en, "toque").copy(proximo = 0))
        modelo.comecar(); esperar()
        modelo.responder(Resposta.ERREI)
        modelo.responder(Resposta.BOM)
        assertEquals("load", modelo.atual!!.salvo.en)
        modelo.responder(Resposta.BOM)
        assertEquals(2 to 1, modelo.resumo!!.let { it.feitos to it.acertos })
        assertEquals(2 to 1, hoje().let { it.feitosHoje to it.seguidos })
        assertEquals("errou na primeira: recomeça", 0, pecas.banco.salvos.value.first().repeticoes)
        assertEquals(listOf(false, false, false, false, false, false, true), hoje().semana)
    }

    @Test fun `treino livre de fala nao mexe na agenda`() {
        val s = pecas.banco.salvar("see", "ver", "toque", "I saw him yesterday.")
        modelo.comecarFala(); esperar()
        var falas = 0
        while (modelo.atual != null) {
            assertEquals(TipoDeExercicio.FALAR, modelo.atual!!.tipo)
            assertTrue(modelo.atual!!.salvo.paraFalar.length <= ModeloDeTreino.CABE_NA_FALA)
            modelo.responder(Resposta.BOM)
            falas++
        }
        assertEquals(8, falas)
        assertEquals(s, pecas.banco.salvos.value.single())
        assertEquals(0, hoje().feitosHoje)
    }

    @Test fun `treinou ontem a noite, ja da para treinar hoje cedo`() {
        val s = pecas.banco.salvar("load", "carga", "toque")
        pecas.banco.guardar(s.copy(proximo = System.currentTimeMillis() + DIA))
        assertEquals(0, hoje().paraRever)
        val amanhaCedo = ModeloDeTreino(pecas, CoroutineScope(Dispatchers.Main.immediate)) { (com.inglesnatela.app.dados.diaDe(System.currentTimeMillis()) + 1) * DIA + 12 * 3_600_000 }
        assertEquals(1, amanhaCedo.hoje(pecas.banco.salvos.value).paraRever)
    }
}
