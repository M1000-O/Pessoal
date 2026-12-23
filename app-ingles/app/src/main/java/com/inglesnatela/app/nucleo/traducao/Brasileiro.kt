package com.inglesnatela.app.nucleo.traducao

import com.inglesnatela.app.nucleo.texto.TipoDeToken
import com.inglesnatela.app.nucleo.texto.tokenizar

/**
 * Deixa com jeito brasileiro o que o tradutor às vezes escreve com jeito de Portugal:
 * "Está a chover" vira "Está chovendo" e "Lembras-te?" vira "Você se lembra?".
 *
 * Olha também o texto em inglês, que resolve as dúvidas: "fato" só é "terno" quando o
 * original fala em "suit". Texto que já está em português do Brasil passa sem mudar.
 */
class Brasileiro(ler: (nome: String) -> String) {
    private class DeTu(val voce: String, val tempo: Char, val duvida: Int)
    private class Troca(val de: List<String>, val para: List<String>, val genero: Char?, val exige: List<String>, val nome: Boolean = false)

    private val verbos = VerbosPortugueses(ler("portugues/conjugacoes.tsv"))
    private val tu = linhas(ler("portugues/tu.tsv")).associate { (forma, voce, tempo, duvida) -> forma to DeTu(voce, tempo[0], duvida.toInt()) }
    private val imperativos = linhas(ler("portugues/imperativos.tsv")).associate { (de, para) -> de to para }
    private val infinitivos = ler("portugues/infinitivos.txt").lineSequence().filter(String::isNotEmpty).toHashSet()
    private val adjetivos = ler("portugues/adjetivos.txt").lineSequence().filter(String::isNotEmpty).toHashSet()
    private val verbosEmIngles = ler("portugues/verbos_en.txt").lineSequence().filter(String::isNotEmpty).toHashSet()
    private val auxiliares = listOf("estar", "andar", "ficar").flatMapTo(HashSet()) { verbos.formas(it) }
    private val formasDeTer = verbos.formas("ter")
    private val formasDeRir = verbos.formas("rir")
    private val formasDeIr = verbos.formas("ir")
    /** Verbos que se juntam a outro: "posso fazer", "está fazendo", "tinha feito". */
    private val apoios = VERBOS_DE_APOIO.flatMapTo(HashSet()) { verbos.formas(it) }
    private val verEEstar = listOf("estar", "ficar", "ver", "ouvir", "sentir", "encontrar", "deixar", "haver").flatMapTo(HashSet()) { verbos.formas(it) }
    private val formasDePassar = verbos.formas("passar") + verbos.formas("gastar") + verbos.formas("perder")
    private val formasDePrecisar = verbos.formas("precisar")
    private val formasDeAcabar = verbos.formas("acabar")
    private val trocas: Map<String, List<Troca>> = lerLista(ler("curadoria/brasileiro.txt")).flatMap(::compilar)
        .groupBy { it.de.first() }.mapValues { (_, lista) -> lista.sortedByDescending { it.de.size } }

    fun ajustar(traduzido: String, original: String): String {
        if (traduzido.isBlank()) return traduzido
        if (traduzido.tudoMaiusculo()) return ajustar(traduzido.lowercase(), original).uppercase()
        return Frase(preparar(traduzido, original), original).ajustar()
    }

    /** Acertos que não dependem de separar as palavras. */
    private fun preparar(t: String, original: String): String {
        var s = ASSIM_TAO.replace(t, "$1 $2 assim")
        val ingles = original.lowercase()
        if ("why" in ingles && "because" !in ingles) {
            s = s.replace(Regex("\\b([Pp])orque(?: é que)?\\b(?! \\p{L}+ de)"), "$1or que").replace(Regex("\\bporquê(?=\\s*[?.!,])"), "por quê")
        }
        s = APETECE.replace(s) { m ->
            val (nao, antes, tempo, depois) = m.destructured
            val eu = (antes + depois).lowercase().startsWith("me")
            val estar = mapOf("e" to ("estou" to "está"), "ia" to ("estava" to "estava"), "eu" to ("fiquei" to "ficou")).getValue(tempo).let { if (eu) it.first else it.second }
            val frase = (if (eu) "" else "você ") + nao.lowercase() + "$estar com vontade de"
            if (m.value.first().isUpperCase()) frase.comMaiuscula() else frase
        }
        return if ('"' in original) s.replace(Regex("[«»]"), "\"") else s
    }

    // --- Lista de palavras ---

    private fun linhas(texto: String) = texto.lineSequence().filter(String::isNotBlank).map { it.split('\t') }

    private fun compilar(campos: List<String>): List<Troca> {
        val (de, para) = campos
        val genero = campos.getOrNull(2)?.firstOrNull()
        val exige = campos.getOrNull(3)?.split(' ')?.filter(String::isNotEmpty).orEmpty()
        val verbo = VERBO.find(de)
        if (verbo == null) {
            val para2 = para.split('/')
            return de.split('/').mapIndexed { i, forma -> Troca(forma.lowercase().split(' '), para2.getOrElse(i) { para2.last() }.split(' '), genero, exige, forma.first().isUpperCase()) }
        }
        val alvo = VERBO.find(para) ?: error("falta o verbo em \"$para\"")
        val origem = verbos.emOrdem(verbo.groupValues[1])
        val destino = verbos.emOrdem(alvo.groupValues[1])
        // O infinitivo vem antes para "guardar" não ser lido como "se eu guardar".
        val pares = LinkedHashMap<String, String>()
        for (i in origem.indices.reversed()) if (origem[i] !in pares || i < origem.size - 1) pares.putIfAbsent(origem[i], destino[i])
        val (p1, p2) = origem[origem.size - 2] to destino[destino.size - 2]
        if (p1.endsWith("o") && p2.endsWith("o")) for (fim in listOf("a", "os", "as")) pares.putIfAbsent(p1.dropLast(1) + fim, p2.dropLast(1) + fim)
        return pares.map { (a, b) -> Troca(de.replace(verbo.value, a).lowercase().split(' '), para.replace(alvo.value, b).split(' '), genero, exige) }
    }

    // --- A frase ---

    /** Uma palavra ou um sinal. [antes] é o espaço que vem antes; [clitico] é o "me" de "deu-me". */
    private class Pedaco(var texto: String, var antes: String, val palavra: Boolean, var clitico: String? = null, var futuro: String? = null) {
        val chave get() = texto.lowercase()
        fun trocar(novo: String) { texto = if (texto.first().isUpperCase()) novo.comMaiuscula() else novo }
    }

    private inner class Frase(texto: String, original: String) {
        private val p = ArrayList<Pedaco>()
        private val final: String
        private val ingles = tokenizar(original).map { it.texto.lowercase().replace('’', '\'') }
        private val palavrasEmIngles = ingles.toHashSet()
        private val falaComVoce = ingles.any { it in VOCE_EM_INGLES }
        private val dizVoce = ingles.any { it in SUJEITO_VOCE } || '?' in original && "your" in ingles
        private val proibe = ingles.firstOrNull { it != "please" } in setOf("don't", "never") || ingles.take(2) == listOf("do", "not")
        private val ordens = comecosDeOrdem()
        private val titulo get() = p.count { it.palavra && it.texto.first().isUpperCase() } * 2 > p.count { it.palavra } + 1

        init {
            var ate = 0
            for (t in tokenizar(texto)) {
                p += separarClitico(t.texto, texto.substring(ate, t.inicio), t.tipo == TipoDeToken.PALAVRA)
                ate = t.fim
            }
            final = texto.substring(ate)
        }

        fun ajustar(): String {
            trocarPalavras()
            for (x in p) if (x.palavra) x.texto = grafia(x.texto)
            minusculasDosMeses()
            estarFazendo()
            pronomeDepoisDePreposicao()
            gerundioSolto()
            juntarVerbos()
            darOrdens()
            tuViraVoce()
            pronomesDeTu()
            pronomeEntreVerbos()
            colocarCliticos()
            return p.joinToString("") { it.antes + (it.clitico?.let { c -> enclise(it.texto, c) } ?: it.texto) } + final
        }

        // Palavras

        private fun trocarPalavras() {
            val mudaramDeGenero = ArrayList<Pair<Pedaco, Char>>()
            var i = 0
            while (i < p.size) {
                val troca = if (p[i].palavra) trocas[p[i].chave]?.firstOrNull { serve(it, i) } else null
                if (troca == null) { i++; continue }
                val primeira = p[i]
                val maiuscula = primeira.texto.first().isUpperCase()
                val novas = troca.para.mapIndexed { n, w -> Pedaco(if (n == 0 && maiuscula) w.comMaiuscula() else w, if (n == 0) primeira.antes else " ", true) }
                novas.first().clitico = primeira.clitico
                novas.first().futuro = primeira.futuro
                repeat(troca.de.size) { p.removeAt(i) }
                p.addAll(i, novas)
                if (troca.genero != null) mudaramDeGenero += novas.first() to troca.genero
                i += novas.size
            }
            for ((palavra, genero) in mudaramDeGenero) concordar(p.indexOf(palavra), genero)
        }

        private fun serve(t: Troca, i: Int): Boolean {
            if (i + t.de.size > p.size || !t.nome && nomeProprio(i)) return false
            for (n in 1 until t.de.size) if (p[i + n].chave != t.de[n] || p[i + n].antes.isEmpty()) return false
            if (t.exige.any { it.startsWith("!") && it.drop(1) in palavrasEmIngles }) return false
            val pedidas = t.exige.filter { !it.startsWith("!") }
            return pedidas.isEmpty() || pedidas.any { q ->
                if (q.endsWith("*")) ingles.any { it.startsWith(q.dropLast(1)) } else q in palavrasEmIngles || "$q's" in palavrasEmIngles
            }
        }

        /** Maiúscula no meio de uma frase comum é nome: "Metro News" não vira "Metrô News". */
        private fun nomeProprio(i: Int) = !titulo && p[i].texto.first().isUpperCase() && (i - 1 downTo 0).firstOrNull { p[it].palavra || p[it].texto.last() in ".!?:" }.let { it != null && p[it].palavra }

        /** "o ecrã partido" vira "a tela quebrada": artigo e adjetivo acompanham o gênero novo. */
        private fun concordar(i: Int, genero: Char) {
            var j = i - 1
            while (j >= 0 && p[j].palavra) {
                val novo = noGenero(p[j].chave, genero, false) ?: break
                p[j].trocar(novo)
                j--
            }
            var k = i + 1
            var ligado = false
            while (k < p.size && p[k].palavra && p[k].chave in LIGACOES) { ligado = ligado || p[k].chave !in ADVERBIOS_DE_GRAU; k++ }
            if (k < p.size && p[k].palavra) noGenero(p[k].chave, genero, ligado)?.takeIf { p[k].chave !in ARTIGOS.keys && p[k].chave !in ARTIGOS.values }?.let { p[k].trocar(it) }
        }

        /** A palavra no outro gênero; igual se já está nele; nulo se ela não muda com o gênero. */
        private fun noGenero(w: String, genero: Char, participio: Boolean): String? {
            val (de, para) = if (genero == 'f') "o" to "a" else "a" to "o"
            if (genero == 'f') ARTIGOS[w]?.let { return it } else ARTIGOS_AO_CONTRARIO[w]?.let { return it }
            if (genero == 'f' && w in ARTIGOS_AO_CONTRARIO || genero == 'm' && w in ARTIGOS) return w
            val s = if (w.endsWith("s")) "s" else ""
            val raiz = w.removeSuffix("s")
            if (raiz.length < 3 || raiz.last() !in "oa") return null
            val masculino = raiz.dropLast(1) + "o"
            if (masculino !in adjetivos && !(participio && PARTICIPIO.matches(masculino))) return null
            return if (raiz.endsWith(de)) raiz.dropLast(1) + para + s else w
        }

        private fun minusculasDosMeses() {
            if (titulo) return
            for (i in 1 until p.size) {
                val w = p[i]
                if (!w.palavra || !w.texto.first().isUpperCase() || w.chave !in MESES_E_DIAS || !p[i - 1].palavra) continue
                if (w.chave == "janeiro" && p.getOrNull(i - 2)?.chave == "rio") continue
                w.texto = w.chave
            }
        }

        // "estar a fazer"

        private fun estarFazendo() {
            var i = 0
            while (i < p.size) {
                if (p[i].chave !in auxiliares || p[i].clitico != null) { i++; continue }
                var j = i + 1
                while (j < p.size && j - i <= 2 && p[j].palavra && (p[j].chave in ADVERBIOS || p[j].chave.endsWith("mente"))) j++
                if (!gerundio(j)) { i++; continue }
                var k = j + 1
                // "a rir e a chorar"
                while (k < p.size && p[k].chave in setOf("e", "ou") && gerundio(k + 1)) k += 2
                i = k
            }
        }

        /** Troca "a fazer", que começa em [i], por "fazendo". */
        private fun gerundio(i: Int): Boolean {
            if (p.getOrNull(i)?.chave != "a" || i + 1 >= p.size) return false
            val verbo = p[i + 1]
            val eInfinitivo = verbo.chave in infinitivos || verbo.chave.length > 5 && INFINITIVO.matches(verbo.chave) && verbo.chave !in SO_NOME
            if (!eInfinitivo || verbo.futuro != null) return false
            verbo.texto = verbo.chave.dropLast(2) + mapOf('a' to "ando", 'e' to "endo", 'i' to "indo", 'o' to "ondo", 'ô' to "ondo", 'í' to "indo").getValue(verbo.chave[verbo.texto.length - 2])
            p.removeAt(i)
            return true
        }

        /** "para o fazer" é "para fazê-lo"; "para o jantar" continua sendo a janta. */
        private fun pronomeDepoisDePreposicao() {
            var i = 1
            while (i < p.size - 1) {
                val verbo = p[i + 1]
                if (p[i].chave in OBJETOS && p[i - 1].chave in ANTES_DE_OBJETO && verbo.clitico == null && verbo.chave in infinitivos && verbo.chave !in INFINITIVO_QUE_E_NOME) {
                    verbo.clitico = p[i].chave
                    p.removeAt(i)
                }
                i++
            }
        }

        /**
         * "Vi-o a correr" é "Eu o vi correndo". Só vale perto de um verbo que pede isso ("estou aqui a esperar",
         * "há gente a gritar") e se o inglês tem um "-ing" que ainda não apareceu em português.
         */
        private fun gerundioSolto() {
            var sobram = ingles.count { it.length > 4 && it.endsWith("ing") && it !in NAO_E_GERUNDIO } - p.count { it.chave.endsWith("ndo") && it.chave !in NOMES_EM_NDO }
            var i = 1
            while (i < p.size && sobram > 0) {
                if (p[i].chave == "a" && pedeGerundio(i) && gerundio(i)) sobram--
                i++
            }
        }

        private fun pedeGerundio(i: Int): Boolean {
            for (j in i - 1 downTo maxOf(0, i - 7)) {
                val w = p[j]
                if (!w.palavra || w.chave == "que") return false
                if (w.chave in verEEstar || w.chave in formasDePassar && p.subList(j, i).any { it.chave in TEMPO }) return true
                if (w.chave in infinitivos || PEDEM_A.containsMatchIn(w.chave)) return false
            }
            return false
        }

        /** "preciso de fazer", "tenho de fazer", "acabou por fazer" e "já não faço" como se diz no Brasil. */
        private fun juntarVerbos() {
            var i = 0
            while (i < p.size - 1) {
                val w = p[i]
                val seguinte = p[i + 1]
                val eVerboDepois = p.getOrNull(i + 2)?.let { it.palavra && (it.chave in infinitivos || it.chave in setOf("me", "te", "se", "nos") && p.getOrNull(i + 3)?.chave in infinitivos) } == true
                when {
                    seguinte.chave == "de" && eVerboDepois && w.chave in formasDePrecisar -> p.removeAt(i + 1)
                    seguinte.chave == "de" && eVerboDepois && w.chave in formasDeTer -> seguinte.texto = "que"
                    seguinte.chave == "por" && eVerboDepois && w.chave in formasDeAcabar && p[i + 2].chave in infinitivos -> { seguinte.texto = "a"; gerundio(i + 1) }
                    w.chave == "já" && seguinte.chave == "não" && NAO_MAIS.containsMatchIn(ingles.joinToString(" ")) -> {
                        if (w.texto.first().isUpperCase()) seguinte.texto = "Não"
                        seguinte.antes = w.antes
                        p.removeAt(i)
                        var v = i + 1
                        while (v < p.size && p[v].chave in ENTRE_SUJEITO_E_VERBO) v++
                        if (v < p.size && p[v].palavra) p.add(v + 1, Pedaco("mais", " ", true))
                    }
                }
                i++
            }
        }

        // Ordens

        /** Onde o inglês dá uma ordem: "Click here and tell me" tem duas. */
        private fun comecosDeOrdem(): List<Int> = ingles.indices.filter { i ->
            var j = i - 1
            while (j >= 0 && ingles[j] in ANTES_DA_ORDEM) j--
            val comeca = j < 0 || !ingles[j].last().isLetterOrDigit()
            comeca && ingles[i] in verbosEmIngles && ingles.getOrNull(i + 1) !in NAO_E_ORDEM && ingles[i] !in ANTES_DA_ORDEM && !ePergunta(i)
        }

        /** "Do you want it" e "Have any questions?" começam como ordem, mas perguntam. */
        private fun ePergunta(i: Int): Boolean {
            if (ingles[i] in setOf("do", "have") && ingles.getOrNull(i + 1) in setOf("i", "you", "he", "she", "we", "they")) return true
            val fim = ingles.drop(i + 1).firstOrNull { it.first() in ".!?,;" }
            return fim != null && '?' in fim
        }

        private fun darOrdens() {
            if (ordens.isEmpty()) return
            val noInicio = ordens.first() <= 2
            for (i in p.indices) {
                val novo = if (p[i].chave == "pára") "pare" else imperativos[p[i].chave] ?: continue
                if (p[i].clitico == "se") continue // "Vende-se" não é ordem.
                val antes = p.getOrNull(i - 1)
                val primeira = (0 until i).all { !p[it].palavra || p[it].chave in ANTES_DA_ORDEM_EM_PORTUGUES }
                val comeca = primeira || antes?.palavra == false || antes?.chave in ANTES_DA_ORDEM_EM_PORTUGUES
                if (!comeca || !(primeira && noInicio || p[i].clitico != null || p[i].chave in SO_ORDEM)) continue
                p[i].trocar(novo)
                if (p[i].clitico == "te") p[i].clitico = "se"
            }
            for (w in p) if (w.chave == "pára") w.trocar("para")
        }

        // "tu" e "você"

        private fun tuViraVoce() {
            var temVoce = false
            var trocou = false
            val haCerteza = p.any { (tu[it.chave]?.duvida ?: 2) < 2 }
            var i = 0
            while (i < p.size) {
                val w = p[i]
                if (w.chave == "tu" || w.chave == "você") {
                    if (w.chave == "tu") w.trocar("você")
                    temVoce = true
                    i++
                    continue
                }
                // O motor às vezes escreve "Lembra-te?" no lugar de "Lembras-te?".
                val perguntaSemS = w.clitico == "te" && w.chave in imperativos && '?' in final + p.last().texto && (0 until i).none { p[it].palavra }
                val nova = when {
                    w.chave == "deste" && w.clitico != null -> DeTu("deu", 'I', 0)
                    perguntaSemS -> DeTu(w.chave, 'I', 0)
                    else -> tu[w.chave]
                }
                if (nova == null || !w.palavra || !eVerbo(i, nova, haCerteza)) { i++; continue }
                w.trocar(nova.voce)
                trocou = true
                if (w.clitico == "te") w.clitico = "se"
                var k = i
                while (k > 0 && p[k - 1].palavra && p[k - 1].chave in ENTRE_SUJEITO_E_VERBO) {
                    k--
                    if (p[k].chave == "te") p[k].trocar("se")
                }
                reflexivoNaSequencia(i)
                val negada = k < i && p[k].chave in setOf("não", "nunca", "nem") && nova.tempo == 'S' && proibe
                if (!temVoce && (dizVoce || perguntaSemS) && !negada) {
                    inserirVoce(k, i)
                    temVoce = true
                    i++
                }
                i++
            }
            // Sem outro sujeito, "te" preso a uma ordem também é da própria pessoa.
            if (trocou) for (w in p) if (w.chave == "ti") w.trocar("você")
        }

        private fun eVerbo(i: Int, f: DeTu, haCerteza: Boolean): Boolean {
            if (f.duvida == 0) return true
            if (p[i].clitico in setOf("me", "te") && f.tempo != 'F') return true
            var j = i - 1
            while (j >= 0 && p[j].palavra && p[j].chave in ENTRE_SUJEITO_E_VERBO) j--
            val antes = p.getOrNull(j)?.takeIf { it.palavra }?.chave
            // Em "não a tomes", o que conta é o "não".
            val negado = p.getOrNull(i - 1)?.chave in OBJETOS && p.getOrNull(i - 2)?.chave in setOf("não", "nunca")
            val colado = p.getOrNull(if (negado) i - 2 else i - 1)?.takeIf { it.palavra }?.chave
            return when {
                f.tempo == 'F' -> falaComVoce && antes in ANTES_DO_INFINITIVO
                f.duvida == 1 -> (falaComVoce || proibe || p.any { it.chave in PALAVRAS_DE_TU }) && !vemDepoisDeNome(colado)
                colado in setOf("não", "nunca", "me", "te", "tu") -> falaComVoce || proibe
                else -> falaComVoce && !haCerteza && (antes == null && f.tempo == 'I' || antes in ANTES_DO_VERBO)
            }
        }

        /** Em "batatas fritas" e "as firmas", o que vem antes mostra que não é verbo. */
        private fun vemDepoisDeNome(antes: String?): Boolean =
            antes != null && antes !in ENTRE_SUJEITO_E_VERBO && (antes in ANTES_DE_NOME || antes.endsWith("s") && antes !in COM_S_ANTES_DE_VERBO)

        /** "podes sentar-te": o "te" do segundo verbo também é da própria pessoa. */
        private fun reflexivoNaSequencia(i: Int) {
            var j = i + 1
            while (j < p.size && p[j].palavra && (p[j].chave in setOf("de", "a", "que", "não", "te") || p[j].chave in infinitivos || p[j].chave in ADVERBIOS)) {
                if (p[j].clitico == "te") p[j].clitico = "se"
                if (p[j].chave == "te" && p.getOrNull(j + 1)?.chave in infinitivos) p[j].trocar("se")
                j++
            }
        }

        private fun inserirVoce(k: Int, verbo: Int) {
            val antes = p.getOrNull(k - 1)?.takeIf { it.palavra }
            if (antes?.chave == "quem" && k == verbo) {
                p.add(verbo + 1, Pedaco("você", " ", true))
                return
            }
            inserir(k, "você")
            if (antes?.chave == "que" && '?' in final + p.last().texto && (k < 2 || !p[k - 2].palavra)) {
                antes.texto = "que"
                p.add(k - 1, Pedaco(if (k < 2) "O" else "o", antes.antes, true))
                antes.antes = " "
            }
        }

        /** Põe uma palavra na posição [i]; se ali começava a frase, a maiúscula passa para ela. */
        private fun inserir(i: Int, palavra: String) {
            val w = p[i]
            val maiuscula = w.texto.first().isUpperCase() && (0 until i).none { p[it].palavra }
            p.add(i, Pedaco(if (maiuscula) palavra.comMaiuscula() else palavra, w.antes, true))
            w.antes = " "
            if (maiuscula) w.texto = w.texto.replaceFirstChar(Char::lowercase)
        }

        private fun pronomesDeTu() {
            for (i in p.indices) {
                val w = p[i]
                when (w.chave) {
                    in POSSESSIVOS -> w.trocar(POSSESSIVOS.getValue(w.chave))
                    "ti" -> w.trocar("você")
                    "si" -> if (falaComVoce && ingles.none { it.endsWith("self") }) w.trocar("você")
                    "consigo" -> if ("with" in palavrasEmIngles && falaComVoce && p.getOrNull(i + 1)?.chave !in infinitivos) w.trocar("com você")
                    in VOSSOS -> p.getOrNull(i + 1)?.takeIf { it.palavra }?.let { nome ->
                        nome.antes = w.antes
                        w.texto = ""
                        w.antes = ""
                        nome.texto += " de vocês"
                    }
                }
            }
            p.removeAll { it.texto.isEmpty() }
        }

        // "deu-me" e "me deu"

        /** "Não me pode ajudar" e "vai-me ajudar" viram "Não pode me ajudar" e "vai me ajudar". */
        private fun pronomeEntreVerbos() {
            var i = 0
            while (i < p.size) {
                val solto = p[i].palavra && p[i].clitico == null && p[i].chave in PRONOMES_QUE_ANDAM
                val v = if (solto) i + 1 else i
                val c = if (solto) p[i].chave else p[i].clitico
                val apoio = p.getOrNull(v)?.takeIf { it.palavra && it.chave in apoios && it.futuro == null }
                if (c == null || apoio == null || solto && c in OBJETOS && apoio.chave in infinitivos) { i++; continue }
                var k = v + 1
                while (k < p.size && k - v <= 3 && p[k].palavra && (p[k].chave in setOf("que", "de", "a") || p[k].chave in ADVERBIOS)) k++
                val principal = p.getOrNull(k)?.takeIf { it.palavra && it.clitico == null }
                val infinitivo = principal != null && principal.chave in infinitivos
                val gerundio = principal != null && principal.chave.endsWith("ndo") && principal.chave !in NOMES_EM_NDO
                val participio = principal != null && apoio.chave in formasDeTer && PARTICIPIO.matches(principal.chave)
                val anda = when (c) {
                    // "Pode-se ver o mar" fala de qualquer pessoa: ali o "se" fica.
                    "se" -> gerundio || participio || infinitivo && apoio.chave in formasDeIr
                    in OBJETOS -> infinitivo
                    else -> infinitivo || gerundio || participio
                }
                if (!anda) { i++; continue }
                if (c in OBJETOS) principal!!.clitico = c else p.add(k, Pedaco(c, " ", true))
                if (solto) {
                    if (p[i].texto.first().isUpperCase()) apoio.texto = apoio.texto.comMaiuscula()
                    apoio.antes = p[i].antes
                    p.removeAt(i)
                } else apoio.clitico = null
                i = k + 1
            }
        }

        /** O "eu", "ele"... que falta antes do verbo em [i], tirado do inglês. */
        private fun sujeitoPara(i: Int, clitico: String): String? {
            val verbo = p[i].chave
            val noInicio = (0 until i).none { p[it].palavra }
            if (noInicio) {
                if (clitico == "se" && dizVoce && '?' in final + p.last().texto && 3 in pessoas(verbo)) return "você"
                return SUJEITOS[ingles.firstOrNull()?.substringBefore('\'')]?.takeIf { combina(it, verbo) }?.first
            }
            if (p[i - 1].palavra || p[i - 1].texto.last() !in ",;:.!?") return null
            return ingles.indices.filter { it > 0 && ingles[it - 1].last() in ",;:.!?" }.firstNotNullOfOrNull { n ->
                SUJEITOS[ingles[n].substringBefore('\'')]?.takeIf { combina(it, verbo) }?.first
            }
        }

        private fun colocarCliticos() {
            var i = 0
            while (i < p.size) {
                val w = p[i]
                val c = w.clitico
                if (c == null) { i++; continue }
                if (c == "vos") {
                    w.clitico = null
                    p.add(i + 1, Pedaco(if (PEDE_A.containsMatchIn(w.chave)) "a vocês" else "vocês", " ", true))
                    i += 2
                    continue
                }
                // "Vamo-nos" é "Vamos", "ir-se embora" é "ir embora" e "rir-se" é "rir".
                if (w.chave == "vamos" && c == "nos" || p.getOrNull(i + 1)?.chave == "embora" || w.chave in formasDeRir && c !in OBJETOS) { w.clitico = null; i++; continue }
                val futuro = w.futuro
                if (futuro != null) { w.texto += futuro; w.futuro = null }
                val anterior = p.getOrNull(i - 1)?.takeIf { it.palavra }?.chave
                val infinitivo = futuro == null && (w.chave in infinitivos || w.chave.endsWith("r") && w.chave !in setOf("quer", "requer"))
                val gerundio = w.chave.endsWith("ndo")
                val objeto = c in OBJETOS
                val pessoal = c == "me" || c == "te"
                // "ter-me contado" é "ter me contado".
                val seguinte = p.getOrNull(i + 1)
                if (!objeto && w.chave in formasDeTer && seguinte?.palavra == true && PARTICIPIO.matches(seguinte.chave)) {
                    w.clitico = null
                    p.add(i + 1, Pedaco(c, " ", true))
                    sujeitoPara(i, c)?.let { inserir(i, it) }
                    i += 2
                    continue
                }
                val sujeito = if (infinitivo || gerundio) null else sujeitoPara(i, c)
                val muda = sujeito != null || futuro != null || pessoal || when {
                    infinitivo -> !objeto && anterior != null && anterior !in setOf("e", "ou", "é", "mas")
                    gerundio -> !objeto && (anterior in auxiliares || p.getOrNull(i - 2)?.chave in auxiliares)
                    else -> anterior != null
                }
                if (muda) {
                    w.clitico = null
                    inserir(i, c)
                    if (sujeito != null) inserir(i, sujeito)
                }
                i++
            }
        }

        /** Se o sujeito do inglês pode ser o do verbo. "Foi-lhe dito" não tem sujeito, mesmo com "He was told". */
        private fun combina(sujeito: Pair<String, Int>, verbo: String) = verbo !in setOf("foi", "foram", "é", "era") && sujeito.second in pessoas(verbo)
    }

    // --- Regras sobre uma palavra ---

    private fun separarClitico(texto: String, antes: String, palavra: Boolean): Pedaco {
        val m = if (palavra && '-' in texto) COM_CLITICO.matchEntire(texto) else null
        m ?: return Pedaco(texto, antes, palavra)
        val (verbo, clitico, futuro) = m.destructured
        val c = clitico.lowercase()
        val v = verbo.lowercase()
        val inteiro = when {
            c.startsWith("l") && c !in setOf("lhe", "lhes") -> verboCortado(v, futuro.isNotEmpty())
            c == "nos" && v.endsWith("mo") -> v + "s"
            c in setOf("no", "na", "nas") && !(v.endsWith("m") || v.endsWith("ão") || v.endsWith("õe")) -> return Pedaco(texto, antes, true)
            else -> v
        }
        val puro = if (c in setOf("me", "te", "se", "lhe", "lhes", "nos", "vos")) c else c.trimStart('l', 'n')
        return Pedaco(if (verbo.first().isUpperCase()) inteiro.comMaiuscula() else inteiro, antes, true, puro, futuro.lowercase().ifEmpty { null })
    }

    /** O verbo antes de perder a última letra: "vê(-lo)" é "ver", "fá(-lo)" é "faz". */
    private fun verboCortado(v: String, futuro: Boolean): String = when {
        futuro && v in setOf("fá", "trá", "di") -> v.replace('á', 'a') + "r"
        v in CORTADOS -> CORTADOS.getValue(v)
        v.endsWith("mo") -> v + "s"
        v == "pô" -> "pôr"
        else -> v.dropLast(1) + (SEM_ACENTO[v.last()] ?: v.last()) + "r"
    }

    /** Verbo com o pronome depois: "ver" + "o" é "vê-lo", "dizem" + "o" é "dizem-no". */
    private fun enclise(verbo: String, clitico: String): String = when {
        clitico == "nos" && verbo.endsWith("mos") -> verbo.dropLast(1) + "-nos"
        clitico !in OBJETOS -> "$verbo-$clitico"
        verbo.last() in "rsz" -> {
            val vogal = verbo[verbo.length - 2]
            val hiato = vogal == 'i' && verbo.length > 3 && verbo[verbo.length - 3] in "aeou" && !verbo.endsWith("guir") // atraí-la, construí-lo
            verbo.dropLast(2) + (if (hiato) 'í' else COM_ACENTO[vogal] ?: vogal) + "-l" + clitico
        }
        verbo.endsWith("m") || verbo.endsWith("ão") || verbo.endsWith("õe") -> "$verbo-n$clitico"
        else -> "$verbo-$clitico"
    }

    private fun grafia(w: String): String {
        var s = w
        if (s.endsWith("ámos")) s = s.dropLast(4) + "amos"
        return AGUDO.replace(s) { (if (it.value[0] == 'é') "ê" else "ô") }
    }

    /** A que pessoas a forma pode pertencer: 1 (eu), 3 (ele), 4 (nós), 6 (eles). */
    private fun pessoas(v: String): Set<Int> = when {
        v in SO_EU -> setOf(1)
        v in SO_ELE -> setOf(3)
        v in EU_E_ELE || Regex(".*(ava|ia|sse|ra)").matches(v) -> setOf(1, 3)
        v.endsWith("mos") -> setOf(4)
        Regex(".*(am|em|ão|êm)").matches(v) -> setOf(6)
        v.endsWith("ei") || v.endsWith("i") || v.endsWith("o") -> setOf(1)
        else -> setOf(3)
    }

    private companion object {
        fun lista(s: String): Set<String> = s.split(' ').toHashSet()

        val VERBO = Regex("\\{([^}]+)\\}")
        val ASSIM_TAO = Regex("\\bassim (tão|tanto) ([\\p{L}-]+)")
        val AGUDO = Regex("[éó](?=[mn][aeiouáâãàéêíóôú])")
        val PARTICIPIO = Regex("[\\p{L}]+(?:[ai]d[oa]s?|íd[oa]s?)|dit[oa]s?|feit[oa]s?|vist[oa]s?|post[oa]s?|escrit[oa]s?|abert[oa]s?|vindo|pago|gasto|ganho")
        val INFINITIVO = Regex("\\p{L}+[aeiô]r")
        val SO_NOME = lista("lugar celular popular escolar militar familiar particular similar regular singular exemplar mulher colher qualquer")
        val COM_CLITICO = Regex("([\\p{L}]{2,}(?:-[\\p{L}]+)*?)-(me|te|se|lhes?|nos|vos|[ln]?[oa]s?)(?:-(ei|ás|á|emos|eis|ão|ia|ias|íamos|íeis|iam))?", RegexOption.IGNORE_CASE)
        val CORTADOS = mapOf("fá" to "faz", "trá" to "traz", "di" to "diz", "fi" to "fiz", "qui" to "quis", "pu" to "pus", "fê" to "fez", "qué" to "quer")
        val SEM_ACENTO = mapOf('á' to 'a', 'ê' to 'e', 'ô' to 'o', 'í' to 'i')

        val COM_ACENTO = mapOf('a' to 'á', 'e' to 'ê', 'o' to 'ô')

        val OBJETOS = setOf("o", "a", "os", "as")
        val ARTIGOS = (
            "o a os as um uma uns umas do da dos das no na nos nas ao à aos às pelo pela pelos pelas num numa nuns numas dum duma este esta estes estas esse essa esses essas " +
                "aquele aquela aqueles aquelas deste desta destes destas desse dessa desses dessas daquele daquela daqueles daquelas neste nesta nestes nestas nesse nessa nesses nessas " +
                "naquele naquela naqueles naquelas meu minha meus minhas teu tua teus tuas seu sua seus suas nosso nossa nossos nossas vosso vossa vossos vossas todo toda todos todas " +
                "outro outra outros outras algum alguma alguns algumas nenhum nenhuma muito muita muitos muitas pouco pouca poucos poucas quanto quanta quantos quantas " +
                "tanto tanta tantos tantas mesmo mesma mesmos mesmas próprio própria próprios próprias primeiro primeira primeiros primeiras segundo segunda último última últimos últimas " +
                "bom boa bons boas mau má maus más dois duas ambos ambas vários várias"
            ).split(' ').chunked(2).associate { (m, f) -> m to f }
        val ARTIGOS_AO_CONTRARIO = ARTIGOS.entries.associate { (m, f) -> f to m }
        val ADVERBIOS_DE_GRAU = lista("muito mais bem tão meio um pouco totalmente completamente todo")
        val LIGACOES = lista("é está foi era estava fica ficou são estão foram ficaram parece muito mais bem tão totalmente completamente")
        val MESES_E_DIAS = lista(
            "janeiro fevereiro março abril maio junho julho agosto setembro outubro novembro dezembro segunda-feira terça-feira quarta-feira quinta-feira sexta-feira sábado domingo segundas-feiras terças-feiras quartas-feiras quintas-feiras sextas-feiras sábados domingos",
        )
        val ADVERBIOS = lista("sempre apenas só ainda já também mesmo agora aqui lá aí todos todas tudo ele ela eles elas você vocês nós eu não quase talvez bem")

        val VOCE_EM_INGLES = lista("you your yours yourself yourselves you're you've you'll you'd u ur ya y'all")
        val SUJEITO_VOCE = lista("you you're you've you'll you'd u ya y'all")
        val PALAVRAS_DE_TU = lista("tu te ti contigo teu tua teus tuas")
        val POSSESSIVOS = mapOf("teu" to "seu", "tua" to "sua", "teus" to "seus", "tuas" to "suas")
        val VOSSOS = lista("vosso vossa vossos vossas")
        // Sem "se": com "tu" ele nunca é reflexivo, é sempre o "se" de condição.
        val ENTRE_SUJEITO_E_VERBO = lista("me te lhe lhes nos o a os as não nunca já ainda também só sempre realmente nem jamais quase")
        val ANTES_DO_INFINITIVO = lista("para por sem de até ao se quando enquanto onde como quem que melhor importante conforme assim caso depois antes logo bom preciso")
        val ANTES_DO_VERBO = lista("que se quando como onde porque quem talvez enquanto e mas")
        val ANTES_DE_NOME = lista("de do da dos das em no na nos nas com sem por para um uma uns umas os as à ao às aos muitas muitos meu minha seu sua teu tua")
        val COM_S_ANTES_DE_VERBO = lista("mas depois mais vezes nós vocês eles elas antes menos anos pois às")

        val ANTES_DA_ORDEM = lista("please just now then and but so also always first or")
        val NAO_E_ORDEM = lista("is are was were has had will would can of does did may might must should could 's isn't aren't wasn't won't doesn't")
        val ANTES_DA_ORDEM_EM_PORTUGUES = lista("e ou mas então depois agora apenas só por favor primeiro sempre também")
        val SO_ORDEM = lista("vem diz faz põe traz vê senta espera abre escolhe clica desliza escreve lê liga desliga fica olha ouve entra sai come bebe dorme corre guarda seleciona digita envia coloca remove adiciona verifica insere vira segue")

        val SUJEITOS = mapOf("i" to ("eu" to 1), "he" to ("ele" to 3), "she" to ("ela" to 3), "we" to ("nós" to 4), "they" to ("eles" to 6))
        val SO_EU = lista("fui sou estou vou dou sei hei fiz pus pude tive estive vim vi li dei ri")
        val SO_ELE = lista("fez pôs pôde teve esteve veio viu foi é está deu vai há riu leu caiu saiu quer diz faz traz vê lê dá tem vem põe")
        val EU_E_ELE = lista("quis disse trouxe soube coube houve")
        val VERBOS_DE_APOIO = lista("poder estar ir querer dever conseguir saber vir precisar ter andar haver costumar")
        val PRONOMES_QUE_ANDAM = lista("me te se lhe lhes nos o a os as")
        val ANTES_DE_OBJETO = lista("de para por sem até")
        val INFINITIVO_QUE_E_NOME = lista("jantar ser poder dever prazer saber olhar andar parecer amanhecer anoitecer entardecer pesar lugar celular bem-estar")
        val NAO_E_GERUNDIO = lista("thing things something nothing anything everything during morning evening king ring string spring wedding building meeting ceiling feeling wing being going")
        val NOMES_EM_NDO = lista("quando segundo mundo fundo submundo vagabundo profundo comando bando brando")
        /** Palavras que pedem "a" antes de outro verbo: "ajudar a", "disposto a", "direito a", "nada a", "o primeiro a". */
        val PEDEM_A = Regex(
            "^(come[çc]|continu|volt|pass|ajud|aprend|ensin|lev|obrig|convid|for[çc]|vem|vêm|veio|vier|cheg|tend|atrev|recus|dedic|limit|habitu|acostum|disp|propens|pront|prest|direit|destin|inspir|pression|" +
                "incentiv|encoraj|autoriz|conden|desafi|sujeit|algo|nad|tudo|muit|mais|menos|cois|igual|equival|quant|devid|gra[çc]|rela[çc]|respeit|resist|candidat|convit|aspir|torn|retorn|regress|convenc|" +
                "persuad|instig|induz|estimul|motiv|inclin|relut|favor|contr|compar|junt|frent|anterior|posterior|daí|partir|primeir|últim|únic|segund)",
        )
        val TEMPO = lista("hora horas minuto minutos dia dias noite noites tarde manhã semana semanas mês meses ano anos tempo vida")
        val NAO_MAIS = Regex("\\b(any ?more|no longer|any longer)\\b")
        val APETECE = Regex("(?i)\\b(não )?(?:(me|te) )?apetec(eu|e|ia)\\b(?:-(me|te))?")
        val PEDE_A = Regex("^(dev|dig|diss|diz|cont|dou|dei|deu|dar|mostr|ped|peç|agrade|pergunt|escrev|oferec|desej|expli|garant|promet|envi|apresent|ensin|fal|trag|troux|traz|compr|propo)")
    }
}
