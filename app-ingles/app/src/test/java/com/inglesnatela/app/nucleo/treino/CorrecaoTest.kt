package com.inglesnatela.app.nucleo.treino

import com.inglesnatela.app.nucleo.treino.Correcao.CERTO
import com.inglesnatela.app.nucleo.treino.Correcao.ERRADO
import com.inglesnatela.app.nucleo.treino.Correcao.QUASE
import org.junit.Assert.assertEquals
import org.junit.Test

class CorrecaoTest {
    private fun conferir(resposta: String, esperado: String, correcao: Correcao) = assertEquals("$resposta / $esperado", correcao, corrigir(resposta, esperado))

    @Test fun `o mesmo dito de outro jeito esta certo`() {
        conferir("I am going to the store", "I'm going to the store.", CERTO)
        conferir("i dont know", "I don't know.", CERTO)
        conferir("  THE LOAD  ", "the load", CERTO)
        conferir("I have 2 trucks", "I have two trucks.", CERTO)
        conferir("my favourite colour", "my favorite color", CERTO)
        conferir("give up", "to give up", CERTO)
        conferir("cannot", "can't", CERTO)
        conferir("I'm gonna go", "I am going to go", CERTO)
    }

    @Test fun `erro pequeno e quase`() {
        conferir("the lod", "the load", QUASE)
        conferir("I recieved the package", "I received the package.", QUASE)
        conferir("I am going to store", "I am going to the store", QUASE)
        conferir("She turned down offer", "She turned down the offer", QUASE)
        conferir("their is a problem", "there is a problem", QUASE)
    }

    @Test fun `outra palavra ou outra frase e erro`() {
        conferir("the truck", "the load", ERRADO)
        conferir("cat", "car", ERRADO)
        conferir("I go", "I am going to the store", ERRADO)
        conferir("", "load", ERRADO)
        conferir("...", "load", ERRADO)
        conferir("I can go", "I can't go", ERRADO)
        conferir("He is here", "She is here", ERRADO)
    }

    @Test fun `varias respostas valem`() {
        conferir("cargo", "load; cargo", CERTO)
        conferir("load", "load / cargo", CERTO)
        conferir("km/h", "km/h", CERTO)
    }
}
