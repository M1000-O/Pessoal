package com.inglesnatela.app.nucleo.treino

import com.inglesnatela.app.nucleo.dicionario.DicionarioDeTeste
import com.inglesnatela.app.nucleo.traducao.Expressoes
import com.inglesnatela.app.nucleo.traducao.ListasDeTeste
import com.inglesnatela.app.nucleo.traducao.VerbosIngleses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NovidadesTest {
    private val novidades = Novidades(DicionarioDeTeste.dicionario, Expressoes(ListasDeTeste.ler("curadoria/expressoes_en.txt"), VerbosIngleses).paraEstudar)

    @Test fun `palavras do nivel e uma expressao`() {
        val n = novidades.escolher("A1", jaVistas = emptySet(), quantas = 5, dia = 1)
        // "the", "to" e "I" são as mais usadas, mas ninguém precisa treiná-las.
        assertEquals(listOf("go", "good", "right", "see"), n.filter { it.origem == "nivel" }.map { it.en }.sorted())
        val expressao = n.single { it.origem == "expressao" }
        assertTrue(expressao.frase!!.isNotBlank())
        val right = n.first { it.en == "right" }
        assertEquals("certo", right.pt)
        assertEquals("Turn right at the corner.", right.frase)
    }

    @Test fun `quando o nivel acaba continua no seguinte`() {
        val n = novidades.escolher("B1", jaVistas = setOf("load"), quantas = 2, dia = 1)
        assertEquals(setOf("saw", "polish"), novidades.escolher("B1", setOf("load"), quantas = 3, dia = 1).filter { it.origem == "nivel" }.map { it.en }.toSet())
        assertTrue(n.isNotEmpty())
    }

    @Test fun `nada repetido, nem o que ja foi visto`() {
        val vistas = novidades.escolher("A1", emptySet(), quantas = 8, dia = 1).map { it.chave }.toSet()
        assertEquals(8, vistas.size)
        assertEquals(emptySet<String>(), novidades.escolher("A1", vistas, quantas = 8, dia = 1).map { it.chave }.toSet().intersect(vistas))
    }

    @Test fun `a expressao muda de um dia para o outro`() {
        fun doDia(dia: Long) = novidades.escolher("A1", emptySet(), quantas = 4, dia = dia).single { it.origem == "expressao" }.en
        assertEquals(doDia(1), doDia(1))
        assertNotEquals(doDia(1), doDia(2))
    }
}
