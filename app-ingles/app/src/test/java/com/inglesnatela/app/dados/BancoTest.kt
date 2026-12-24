package com.inglesnatela.app.dados

import androidx.test.core.app.ApplicationProvider
import com.inglesnatela.app.nucleo.treino.DIA
import com.inglesnatela.app.nucleo.treino.agendar
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BancoTest {
    private val agora = 1_800_000_000_000L
    private val banco = Banco(ApplicationProvider.getApplicationContext(), agora = { agora })

    @After fun fechar() = banco.close()

    private fun reaberto() = Banco(ApplicationProvider.getApplicationContext(), agora = { agora })

    @Test fun `o que foi salvo continua la depois de fechar`() {
        banco.salvar("load", "carga", "tela", frase = "The load is late.")
        banco.salvar("driver's license", "carteira de motorista", "dicionario")
        val lido = reaberto().use { it.salvos.value }
        assertEquals(banco.salvos.value, lido)
        assertEquals(listOf("load" to "The load is late.", "driver's license" to null), lido.map { it.en to it.frase })
    }

    @Test fun `salvar duas vezes nao duplica`() {
        val a = banco.salvar("Load", "carga", "tela")
        val b = banco.salvar("load ", "carga", "dicionario")
        assertEquals(a.id, b.id)
        assertEquals(1, banco.salvos.value.size)
        assertEquals("outro sentido é outra coisa para treinar", 2, banco.run { salvar("load", "carregar", "tela"); salvos.value.size })
    }

    @Test fun `achar, tirar e devolver`() {
        val s = banco.salvar("load", "carga", "tela")
        assertEquals(s, banco.achar("LOAD", "Carga"))
        banco.tirar(s.id)
        assertNull(banco.achar("load", "carga"))
        banco.devolver(s)
        assertEquals(listOf(s), reaberto().use { it.salvos.value })
    }

    @Test fun `treino muda a data e conta o dia`() {
        val s = banco.salvar("load", "carga", "tela")
        banco.salvar("driver", "motorista", "tela")
        assertEquals(2, banco.devidos().size)
        banco.treinado(agendar(s, 4, agora), acertou = true)
        assertEquals(listOf("driver"), banco.devidos().map { it.en })
        val outro = reaberto()
        assertEquals(agora + DIA, outro.achar("load", "carga")!!.proximo)
        assertEquals(1, outro.treinosPorDia().size)
        assertEquals(DiaDeTreino(diaDe(agora), feitos = 1, acertos = 1), outro.treinosPorDia().single())
        outro.close()
    }

    @Test fun `palavra que a pessoa ja sabe nao volta como nova`() {
        banco.jaSei("the")
        assertTrue("the" in reaberto().use { it.conhecidas() })
    }

    @Test fun `copia de seguranca devolve tudo sem duplicar`() {
        val s = banco.salvar("load", "carga", "tela", frase = "The load is late.")
        banco.salvar("“quoted” — ação", "aspas", "tela")
        banco.treinado(agendar(s, 5, agora), acertou = true)
        banco.jaSei("the")
        val copia = CopiaDeSeguranca.fazer(banco)
        val antes = banco.salvos.value

        assertEquals("nada novo ao importar por cima", 0, CopiaDeSeguranca.trazer(copia, banco))
        assertEquals(antes, banco.salvos.value)

        antes.forEach { banco.tirar(it.id) }
        assertEquals(2, CopiaDeSeguranca.trazer(copia, banco))
        assertEquals(antes.toSet(), banco.salvos.value.toSet())
        assertEquals(1, banco.treinosPorDia().single().feitos)
    }

    @Test fun `na copia vale o treino mais recente`() {
        val s = banco.salvar("load", "carga", "tela")
        val copia = CopiaDeSeguranca.fazer(banco)
        val treinada = agendar(s, 4, agora + 1)
        banco.treinado(treinada, acertou = true)
        CopiaDeSeguranca.trazer(copia, banco)
        assertEquals(treinada, banco.achar("load", "carga"))
    }

    @Test fun `arquivo que nao e copia avisa em vez de apagar`() {
        banco.salvar("load", "carga", "tela")
        for (ruim in listOf("", "{}", "não é nada", "[1,2]", """{"versao":99,"salvos":[]}""")) {
            assertTrue(ruim, runCatching { CopiaDeSeguranca.trazer(ruim, banco) }.exceptionOrNull() is CopiaInvalida)
        }
        assertEquals(1, banco.salvos.value.size)
    }
}
