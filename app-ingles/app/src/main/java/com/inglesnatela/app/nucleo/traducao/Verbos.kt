package com.inglesnatela.app.nucleo.traducao

/** O que as expressões precisam saber sobre os verbos de uma língua. */
interface Verbos {
    /** Todas as escritas possíveis do verbo, em minúsculas. */
    fun formas(verbo: String): Set<String>

    /** Põe [alvo] na mesma forma em que [escrito] está para [verbo]. [antes] são as palavras anteriores da frase. */
    fun trocar(escrito: String, verbo: String, alvo: String, antes: List<String>): String

    /** Separa contrações em palavras: "don't" é "do" + "n't". A soma das partes tem o tamanho da palavra. */
    fun separar(palavra: String): List<String> = listOf(palavra)
}

enum class Forma { BASE, TERCEIRA, PASSADO, PARTICIPIO, GERUNDIO }

object VerbosIngleses : Verbos {
    private val irregulares: Map<String, Pair<String, String>> = (
        "be was been;have had had;do did done;go went gone;get got gotten;give gave given;take took taken;make made made;come came come;become became become;" +
            "overcome overcame overcome;run ran run;hit hit hit;put put put;let let let;cut cut cut;cost cost cost;set set set;split split split;quit quit quit;read read read;" +
            "keep kept kept;sleep slept slept;oversleep overslept overslept;sweep swept swept;lose lost lost;leave left left;feel felt felt;meet met met;say said said;tell told told;" +
            "sell sold sold;hold held held;stand stood stood;understand understood understood;think thought thought;bring brought brought;catch caught caught;teach taught taught;" +
            "buy bought bought;fight fought fought;throw threw thrown;blow blew blown;know knew known;grow grew grown;draw drew drawn;fly flew flown;show showed shown;see saw seen;" +
            "speak spoke spoken;break broke broken;wake woke woken;steal stole stolen;freeze froze frozen;choose chose chosen;bite bit bitten;hide hid hidden;drive drove driven;" +
            "ride rode ridden;write wrote written;rise rose risen;eat ate eaten;fall fell fallen;beat beat beaten;hang hung hung;sit sat sat;win won won;spend spent spent;" +
            "send sent sent;lend lent lent;build built built;pay paid paid;stick stuck stuck;hear heard heard;ring rang rung;sing sang sung;drink drank drunk;begin began begun;" +
            "swim swam swum;shoot shot shot;slide slid slid;slay slayed slayed;find found found;feed fed fed;lead led led;light lit lit;shake shook shaken;wear wore worn;" +
            "tear tore torn;swear swore sworn;forget forgot forgotten;forgive forgave forgiven;mean meant meant;deal dealt dealt;burn burned burned;learn learned learned;shut shut shut;" +
            "spread spread spread;bet bet bet;hurt hurt hurt;bend bent bent;lie lied lied;tie tied tied;die died died;dig dug dug;spill spilled spilled;screw screwed screwed;" +
            "seek sought sought;sink sank sunk;spin spun spun;strike struck struck;swing swung swung"
        ).split(';').associate { val (base, passado, participio) = it.split(' '); base to (passado to participio) }
    private val dobramConsoante = "stop stab rub drop grab ship chat chip clip dip drag flip hop hug jog knit nod pat pin plan plug pop rip rob shop skip slam slap slip snap spot step stir strip tap tip trap trip wrap zip nag beg bug wag cut hit put let get set sit run win quit split bet dig spin swim begin forget hog pig scar tag blog vlog gossip".split(' ').toSet() - "gossip"

    fun conjugar(verbo: String, forma: Forma): String {
        val fim = verbo.last()
        val comE = fim == 'e' && !verbo.endsWith("ee") && !verbo.endsWith("ye") && !verbo.endsWith("oe")
        val comY = fim == 'y' && verbo[verbo.length - 2] !in "aeiou"
        val base = if (verbo in dobramConsoante) verbo + fim else verbo
        return when (forma) {
            Forma.BASE -> verbo
            Forma.TERCEIRA -> when {
                verbo == "be" -> "is"
                verbo == "have" -> "has"
                comY -> verbo.dropLast(1) + "ies"
                fim in "sxzo" || verbo.endsWith("ch") || verbo.endsWith("sh") -> verbo + "es"
                else -> verbo + "s"
            }
            Forma.PASSADO -> irregulares[verbo]?.first ?: regular(verbo, base, comE, comY)
            Forma.PARTICIPIO -> irregulares[verbo]?.second ?: regular(verbo, base, comE, comY)
            Forma.GERUNDIO -> when {
                verbo == "be" -> "being"
                verbo.endsWith("ie") -> verbo.dropLast(2) + "ying"
                comE -> verbo.dropLast(1) + "ing"
                else -> base + "ing"
            }
        }
    }

    private fun regular(verbo: String, base: String, comE: Boolean, comY: Boolean) = when {
        comE || verbo.last() == 'e' -> verbo + "d"
        comY -> verbo.dropLast(1) + "ied"
        else -> base + "ed"
    }

    override fun formas(verbo: String): Set<String> = when (verbo) {
        "be" -> SER.keys
        "have" -> setOf("have", "'ve", "has", "had", "having")
        "get" -> setOf("get", "gets", "got", "gotten", "getting")
        else -> Forma.entries.mapTo(LinkedHashSet()) { conjugar(verbo, it) }
    }

    override fun trocar(escrito: String, verbo: String, alvo: String, antes: List<String>): String {
        if (verbo == "be" && alvo == "be") return escrito
        val forma = if (verbo == "be") SER.getValue(escrito) else forma(escrito, verbo, antes)
        return if (alvo == "be") ser(forma, antes) else conjugar(alvo, forma)
    }

    override fun separar(palavra: String): List<String> {
        val p = palavra.lowercase()
        val corte = when {
            p.endsWith("n't") && p.length > 3 -> p.length - 3
            else -> CONTRACOES.firstOrNull { p.endsWith(it) && p.length > it.length }?.let { p.length - it.length } ?: return listOf(palavra)
        }
        return listOf(palavra.substring(0, corte), palavra.substring(corte))
    }

    /** "let" pode ser presente, passado ou particípio: as palavras de antes decidem. */
    private fun forma(escrito: String, verbo: String, antes: List<String>): Forma {
        val possiveis = when (escrito) {
            "'ve" -> listOf(Forma.BASE)
            "got" -> listOf(Forma.PASSADO, Forma.PARTICIPIO)
            else -> Forma.entries.filter { conjugar(verbo, it) == escrito }
        }
        if (possiveis.size == 1) return possiveis.single()
        val anteriores = antes.asReversed().filter { it !in ADVERBIOS }
        val vizinha = anteriores.firstOrNull()
        val auxiliar = if (vizinha in PRONOMES) anteriores.getOrNull(1)?.takeIf { it in PEDEM_BASE || it in PEDEM_PARTICIPIO } else vizinha
        return when {
            auxiliar in PEDEM_PARTICIPIO && Forma.PARTICIPIO in possiveis -> Forma.PARTICIPIO
            Forma.BASE in possiveis && (vizinha == null || auxiliar in PEDEM_BASE) -> Forma.BASE
            Forma.PASSADO in possiveis -> Forma.PASSADO
            else -> possiveis.first()
        }
    }

    private fun ser(forma: Forma, antes: List<String>): String {
        val anteriores = antes.asReversed().filter { it !in ADVERBIOS }
        val sujeito = anteriores.firstOrNull()
        val auxiliar = if (sujeito in PRONOMES) anteriores.getOrNull(1) else sujeito
        return when (forma) {
            Forma.BASE -> if (sujeito == null || auxiliar in PEDEM_BASE) "be" else if (sujeito == "i") "am" else "are"
            Forma.TERCEIRA -> "is"
            Forma.PASSADO -> if (sujeito in setOf("we", "you", "they") || sujeito?.endsWith("s") == true) "were" else "was"
            Forma.PARTICIPIO -> "been"
            Forma.GERUNDIO -> "being"
        }
    }

    private val SER = mapOf(
        "am" to Forma.BASE, "'m" to Forma.BASE, "are" to Forma.BASE, "'re" to Forma.BASE, "is" to Forma.TERCEIRA, "'s" to Forma.TERCEIRA,
        "was" to Forma.PASSADO, "were" to Forma.PASSADO, "be" to Forma.BASE, "been" to Forma.PARTICIPIO, "being" to Forma.GERUNDIO,
    )
    private val CONTRACOES = listOf("'m", "'re", "'ve", "'ll", "'s", "'d")
    private val ADVERBIOS = "never always just really already not n't even also finally still almost probably actually ever totally completely".split(' ').toSet()
    private val PRONOMES = "i you he she it we they me him her us them this that someone everyone".split(' ').toSet()
    private val PEDEM_PARTICIPIO = "have has had 've be am is are was were been being 'm 're got gets".split(' ').toSet()
    private val PEDEM_BASE = "to will 'll wo would 'd can ca could shall should must may might do does did let's please gonna wanna gotta help let make".split(' ').toSet()
}

/** Verbos do português a partir da tabela gerada por dados/preparar_portugues.py. */
class VerbosPortugueses(tabela: String) : Verbos {
    /** verbo → todas as formas, sempre na mesma ordem de tempo e pessoa. */
    private val conjugacoes: Map<String, List<String>> = tabela.lineSequence().filter(String::isNotBlank).associate { linha ->
        val colunas = linha.split('\t')
        colunas[0] to colunas.drop(1).flatMap { it.split(' ') } + colunas[0]
    }

    /** Todas as formas, na mesma posição para qualquer verbo; a última é o infinitivo e a penúltima, o particípio. */
    fun emOrdem(verbo: String): List<String> = conjugacoes[verbo] ?: error("falta conjugar \"$verbo\": rode dados/preparar_portugues.py")

    override fun formas(verbo: String): Set<String> {
        val formas = emOrdem(verbo).toMutableSet()
        if (verbo == "estar") formas += COLOQUIAIS.keys
        return formas
    }

    override fun trocar(escrito: String, verbo: String, alvo: String, antes: List<String>): String {
        val formas = emOrdem(verbo)
        val normal = if (verbo == "estar") COLOQUIAIS[escrito] ?: escrito else escrito
        // "falar" é infinitivo e também futuro do subjuntivo: sem "se" ou "quando" antes, vale o infinitivo.
        val posicao = if (normal == verbo) formas.lastIndex else formas.indexOf(normal)
        return emOrdem(alvo)[posicao]
    }

    override fun separar(palavra: String): List<String> = listOf(if (palavra.equals("pra", ignoreCase = true)) palavra.take(1) + "ara" else palavra)

    private companion object {
        val COLOQUIAIS = mapOf("tô" to "estou", "tá" to "está", "tamo" to "estamos", "tão" to "estão", "tava" to "estava", "tavam" to "estavam", "tive" to "estive")
    }
}
