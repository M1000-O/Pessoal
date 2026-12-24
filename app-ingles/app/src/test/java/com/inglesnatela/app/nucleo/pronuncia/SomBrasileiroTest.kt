package com.inglesnatela.app.nucleo.pronuncia

import org.junit.Assert.assertEquals
import org.junit.Test

class SomBrasileiroTest {
    private fun conferir(vararg pares: Pair<String, String>, sotaque: Sotaque = Sotaque.AMERICANO) {
        val erros = pares.mapNotNull { (ipa, esperado) -> somBrasileiro(ipa, sotaque).takeIf { it != esperado }?.let { "$ipa saiu $it, esperado $esperado" } }
        assertEquals("", erros.joinToString("\n"))
    }

    @Test fun `vogais e silaba forte`() = conferir(
        "/ˈɫʊkɪŋ/" to "lúkin", "/ˈfɔɹwɝd/" to "fóruard", "/ˈkæt/" to "két", "/ˈkəp/" to "kâp", "/əˈbaʊt/" to "abáut", "/ˈbɝd/" to "bârd",
        "/ˈɪt/" to "it", "/ˈtu/" to "tu", "/ˈʃɪp/" to "chip", "/ˈʃip/" to "chiip", "/ˈpʊɫ/" to "pul", "/ˈpuɫ/" to "puul", "/ˈhæpi/" to "hépi",
        "/ˈhiɹ/" to "hir", "/ˈpɫeɪd/" to "plêid", "/ˈhoʊm/" to "hôum", "/ˈbɔɪ/" to "bói", "/ˈmjuzɪk/" to "miúzik", "/ˈju/" to "iu",
        "/ˌɔtəˈmætɪk/, /ˌɔtoʊˈmætɪk/" to "oramérik", "/ˈɪntɝˌnɛt/" to "íntarnet",
    )

    @Test fun `consoantes no jeito de ler do brasileiro`() = conferir(
        "/ˈtʃɝtʃ/" to "tchârtch", "/ˈdʒədʒ/" to "djâdj", "/ˈvɪʒən/" to "víjan", "/ˈɫɪsən/" to "líssan", "/ˈɡɛt/" to "guét", "/ˈɡoʊ/" to "gôu",
        "/ˈkwɛstʃən/" to "kuéstchan", "/ˈθɪŋk/" to "think", "/ˈðə/" to "da", "/ˈjɛs/" to "iés", "/ˈwʊd/" to "uud", "/ˈpipəɫ/" to "píipol",
        "/ˈkɪŋ/" to "king", "/ˈsɪŋɝ/" to "síngar", "/ˈfɪŋɡɝ/" to "fíngar", "/ˈmitɪŋz/" to "míirinz",
    )

    @Test fun `t entre vogais e o r de arara no ingles americano`() = conferir(
        "/ˈwɔtɝ/" to "uórar", "/ˈbɛtɝ/" to "bérar", "/ˈsɪti/" to "síri", "/ˈpɑɹti/" to "párdi", "/təˈmeɪtoʊ/" to "tamêirou",
        // A sílaba forte segura o T, e em "button" ele também não vira R.
        "/əˈtæk/" to "aték", "/hoʊˈtɛɫ/" to "houtél", "/ˈbətən/" to "bâtan",
    )

    @Test fun `h que ninguem mais fala em what e a voz do fim`() = conferir("/ˈhwət/" to "uât", "/ˈhwaɪɫ/" to "uáil", "/ˈɫæfd/" to "léft", "/ˈhu/" to "hu")

    @Test fun `ingles britanico`() = conferir(
        "/wˈɔːtɐ/" to "uóta", "/bˈɜːd/" to "bâd", "/ʃˈiːp/" to "chiip", "/nˈəʊ/" to "nôu", "/nˈiə/" to "nía", "/fˈɔːwəd/" to "fóuad", "/dˈɒɡ/" to "dóg",
        sotaque = Sotaque.BRITANICO,
    )

    private val sons = mapOf(
        "i'm" to "/ˈaɪm/, /əm/", "looking" to "/ˈɫʊkɪŋ/", "forward" to "/ˈfɔɹwɝd/", "to" to "/ˈtu/, /tə/", "it" to "/ˈɪt/", "the" to "/ˈðə/, /ði/", "apple" to "/ˈæpəɫ/",
        "and" to "/ˈænd/, /ənd/", "a" to "/ˈeɪ/, /ə/", "car" to "/ˈkɑɹ/", "hey" to "/ˈheɪ/", "what" to "/ˈwət/", "are" to "/ˈɑɹ/", "you" to "/ˈju/", "waiting" to "/ˈweɪtɪŋ/",
        "for" to "/ˈfɔɹ/", "i" to "/ˈaɪ/", "have" to "/ˈhæv/", "twenty" to "/ˈtwɛni/", "five" to "/ˈfaɪv/", "trucks" to "/ˈtɹəks/", "dollars" to "/ˈdɑɫɝz/", "costs" to "/ˈkɔsts/",
        "well" to "/ˈwɛɫ/", "hold" to "/ˈhoʊɫd/", "on" to "/ˈɑn/", "me" to "/ˈmi/", "fifty" to "/ˈfɪfti/", "cents" to "/ˈsɛnts/", "one" to "/ˈwən/", "dollar" to "/ˈdɑɫɝ/", "known" to "/ˈnoʊn/", "john" to "/ˈdʒɑn/", "hour" to "/ˈaʊɝ/",
    )

    private fun frase(t: String) = somDaFrase(t, Sotaque.AMERICANO) { sons[it] }

    @Test fun `frase inteira com palavras fracas sem acento`() {
        assertEquals("áim lúkin fóruard tu it.", frase("I'm looking forward to it."))
        assertEquals("di épol end a kár", frase("The apple and a car"))
        assertEquals("da kár, di áuar", frase("the car, the hour"))
        assertEquals("hêi, uât ar iu uêirin fór?", frase("Hey, what are you waiting for?"))
    }

    @Test fun `numeros, dinheiro, hifen e palavra desconhecida`() {
        assertEquals("ái hev tuéni fáiv trâks", frase("I have 25 trucks"))
        assertEquals("it kósts tuéni dálarz", frase("It costs $20"))
        assertEquals("tuéni dálarz end fífti sénts", frase("$20.50"))
        assertEquals("tuéni dálarz", frase("$20.00"))
        assertEquals("uân dálar", frase("$1"))
        assertEquals("hôuld án mi", frase("Hold on me"))
        assertEquals("uél-nôun", frase("well-known"))
        assertEquals("djánz kár", frase("John's car"))
        assertEquals("Zyxel kár 😀", frase("Zyxel car 😀"))
    }

    @Test fun `sem nenhuma palavra conhecida nao ha o que mostrar`() {
        assertEquals("", frase("Zyxel 😀"))
    }
}
