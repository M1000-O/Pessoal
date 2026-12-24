package com.inglesnatela.app.nucleo.pronuncia

import org.junit.Assert.assertEquals
import org.junit.Test

class NumerosEmInglesTest {
    @Test fun `como se le cada numero`() {
        val casos = listOf(
            "0" to "zero", "7" to "seven", "25" to "twenty five", "100" to "one hundred", "105" to "one hundred five", "1,000" to "one thousand",
            "12,345" to "twelve thousand three hundred forty five", "2000000" to "two million", "3.5" to "three point five",
            "1999" to "nineteen ninety nine", "1905" to "nineteen oh five", "1900" to "nineteen hundred", "2005" to "two thousand five", "2026" to "twenty twenty six",
            "1st" to "first", "2nd" to "second", "23rd" to "twenty third", "20th" to "twentieth", "10:30" to "ten thirty", "10:05" to "ten oh five", "5:00" to "five o'clock",
            "5pm" to "five pm", "abc" to null, "12/25" to null, "007" to "zero zero seven",
        )
        for ((n, esperado) in casos) assertEquals(n, esperado, numeroEmIngles(n))
    }
}
