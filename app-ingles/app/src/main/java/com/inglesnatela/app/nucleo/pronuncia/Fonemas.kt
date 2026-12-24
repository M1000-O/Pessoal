package com.inglesnatela.app.nucleo.pronuncia

enum class Sotaque { AMERICANO, BRITANICO }

/** Um som da fala. [forca] só vale para vogal: 1 na sílaba forte, 2 na meio forte, 0 na fraca. */
internal class Fonema(val som: String, val vogal: Boolean, val forca: Int = 0) {
    val fraca get() = vogal && forca == 0
    val forte get() = vogal && forca == 1
}

/**
 * Separa a pronúncia do dicionário ("/ˈwɔtɝ/, /…/") em sons; vale a primeira variante.
 * A marca de força pode vir antes da sílaba ("ˈlʊk") ou antes da vogal ("lˈʊk").
 */
internal fun lerIpa(ipa: String): List<Fonema> {
    val t = ipa.substringBefore(',').replace("\u0361", "").replace("g", "ɡ").replace("r", "ɹ").replace("ɫ", "l").replace("l̩", "əl").replace("n̩", "ən").replace("ɚ", "ɝ").replace("hw", "w")
    val sons = ArrayList<Fonema>()
    var forca = 0
    var i = 0
    while (i < t.length) {
        when (t[i]) {
            'ˈ', '\'' -> forca = 1
            'ˌ' -> forca = 2
            else -> {
                val vogal = VOGAIS.firstOrNull { t.startsWith(it, i) }
                val som = vogal ?: CONSOANTES.firstOrNull { t.startsWith(it, i) }
                if (som != null) {
                    sons += Fonema(som, vogal != null, if (vogal != null) forca else 0)
                    if (vogal != null) forca = 0
                    i += som.length
                    continue
                }
            }
        }
        i++
    }
    // Depois de som sem voz, o "d" do passado é "t"; parte das bases escreve "lɑːfd".
    if (sons.size > 1 && sons.last().som == "d" && sons[sons.size - 2].som in SEM_VOZ) sons[sons.size - 1] = Fonema("t", false)
    return sons
}

private val SEM_VOZ = setOf("p", "k", "f", "s", "ʃ", "tʃ", "θ")

private val VOGAIS = "aɪ aʊ eɪ oʊ əʊ ɔɪ ɪə iə eə ɛə ʊə iː uː ɑː ɔː ɜː oː eː ɝ ɜ ɪ i ʊ u ə ɐ ʌ ɛ e æ ɑ ɒ ɔ a o".split(' ')
private val CONSOANTES = "tʃ dʒ p b t d k ɡ f v θ ð s z ʃ ʒ h m n ŋ l ɹ w j x ɾ".split(' ')

internal val I_LONGO = setOf("i", "iː")
internal val U_LONGO = setOf("u", "uː")

/** O "i" de "sheep" e o "u" de "fool": longos quando vem consoante depois, menos antes de R. */
internal fun eLongo(sons: List<Fonema>, i: Int, longos: Set<String>) =
    sons[i].som in longos && sons.getOrNull(i + 1).let { it != null && !it.vogal && it.som != "ɹ" }

/** O T de "water": no inglês americano soa como o R de "arara". */
internal fun tVibra(sons: List<Fonema>, i: Int): Boolean {
    val antes = sons.getOrNull(i - 1) ?: return false
    val depois = sons.getOrNull(i + 1) ?: return false
    // Em "button" e "mountain" o T não vibra.
    val antesDeN = depois.som == "ə" && sons.getOrNull(i + 2)?.som == "n"
    return sons[i].som == "t" && (antes.vogal || antes.som == "ɹ") && depois.fraca && !antesDeN
}
