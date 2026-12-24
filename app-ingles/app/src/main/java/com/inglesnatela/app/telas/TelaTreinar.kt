package com.inglesnatela.app.telas

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inglesnatela.app.R
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.texto.chave
import com.inglesnatela.app.nucleo.treino.Correcao
import com.inglesnatela.app.nucleo.treino.Exercicio
import com.inglesnatela.app.nucleo.treino.Resposta
import com.inglesnatela.app.nucleo.treino.Resumo
import com.inglesnatela.app.nucleo.treino.Salvo
import com.inglesnatela.app.nucleo.treino.TipoDeExercicio
import com.inglesnatela.app.nucleo.treino.corrigir
import com.inglesnatela.app.nucleo.treino.quandoVolta
import com.inglesnatela.app.dados.diaDe

/** Acima disto a busca aparece em cima dos salvos. */
private const val PEDE_BUSCA = 12

/** Frases mais compridas que isto são lembradas de cabeça; escrever tudo no celular cansaria. */
private const val CABE_ESCREVER = 45

@Composable
fun TelaTreinar(modelo: ModeloDeTreino, aoAbrir: (Salvo) -> Unit, aoTirar: (Salvo) -> Unit, aoTocar: (Toque) -> Unit, modifier: Modifier = Modifier) {
    val atual = modelo.atual
    val resumo = modelo.resumo
    when {
        atual != null -> Sessao(modelo, atual, aoTocar, modifier)
        resumo != null -> Fim(modelo, resumo, modifier)
        else -> Inicio(modelo, aoAbrir, aoTirar, modifier)
    }
}

// --- Antes do treino ---

@Composable
private fun Inicio(modelo: ModeloDeTreino, aoAbrir: (Salvo) -> Unit, aoTirar: (Salvo) -> Unit, modifier: Modifier) {
    val pecas = LocalPecas.current
    val salvos by pecas.banco.salvos.collectAsStateWithLifecycle()
    val ajustes by pecas.preferencias.ajustes.collectAsStateWithLifecycle()
    val hoje = remember(salvos, ajustes, modelo.vez) { modelo.hoje(salvos) }
    var busca by rememberSaveable { mutableStateOf("") }
    val lista = remember(salvos, busca) { chave(busca).let { b -> salvos.asReversed().filter { b in chave(it.en) || b in chave(it.pt) } } }
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 16.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { TituloDaTela("Treinar") }
        item { TreinoDeHoje(modelo, hoje) }
        if (pecas.ouvinte.disponivel) item {
            Caixa(Modifier.padding(top = 12.dp)) {
                Text("Treinar a fala", style = MaterialTheme.typography.titleLarge)
                Explicacao("Leia frases em voz alta. O app mostra quais palavras saíram certas e como melhorar as outras.", Modifier.padding(top = 2.dp, bottom = 12.dp))
                BotaoVazado("Começar a falar", modelo::comecarFala, desenho = R.drawable.ic_falar, cor = Cores.Som)
            }
        }
        item { TituloDaParte(if (salvos.isEmpty()) "Salvos" else "Salvos (${salvos.size})") }
        if (salvos.isEmpty()) item { Explicacao("Toque em Salvar quando encontrar uma palavra ou frase que quer lembrar. Ela aparece aqui e entra no treino.") }
        if (salvos.size > PEDE_BUSCA) item { CampoDeTexto(busca, { busca = it }, "Buscar nos salvos", Modifier.fillMaxWidth().padding(bottom = 6.dp), inicio = { Icone(R.drawable.ic_buscar, null, cor = Cores.Apagado) }) }
        items(lista, key = { it.id }) { LinhaDoSalvo(it, aoAbrir, aoTirar) }
    }
}

@Composable
private fun TreinoDeHoje(modelo: ModeloDeTreino, hoje: Hoje) = Caixa(cor = Cores.Elevada) {
    val total = hoje.paraRever + hoje.novas
    Text("Treino de hoje", color = Cores.Apagado, style = MaterialTheme.typography.labelLarge)
    Text(
        when {
            total == 0 && hoje.feitosHoje > 0 -> "Feito por hoje"
            total == 0 -> "Nada para rever hoje"
            hoje.novas == 0 -> "${hoje.paraRever} para rever"
            hoje.paraRever == 0 -> if (hoje.novas == 1) "1 palavra nova" else "${hoje.novas} palavras novas"
            else -> "${hoje.paraRever} para rever e ${hoje.novas} ${if (hoje.novas == 1) "nova" else "novas"}"
        },
        style = MaterialTheme.typography.headlineMedium,
    )
    Semana(hoje)
    if (total > 0) BotaoCheio("Começar", { modelo.comecar() }, Modifier.fillMaxWidth(), R.drawable.ic_comecar, ativo = !modelo.preparando)
    else BotaoVazado("Aprender mais 5 palavras", { modelo.comecar(aMais = 5) }, Modifier.fillMaxWidth(), R.drawable.ic_mais, ativo = !modelo.preparando)
}

/** Os últimos sete dias: cheio quando houve treino. */
@Composable
private fun Semana(hoje: Hoje) = Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 16.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
    val dia = diaDe(System.currentTimeMillis())
    Row(Modifier.semantics(mergeDescendants = true) { contentDescription = "Treinou em ${hoje.semana.count { it }} dos últimos 7 dias" }, Arrangement.spacedBy(8.dp)) {
        hoje.semana.forEachIndexed { i, treinou ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(20.dp).background(if (treinou) Cores.Portugues else Color.Transparent, CircleShape).border(1.5.dp, if (treinou) Cores.Portugues else Cores.Linha, CircleShape), Alignment.Center) {
                    if (treinou) Icone(R.drawable.ic_certo, null, cor = Cores.Fundo, tamanho = 13.dp)
                }
                // 01/01/1970 foi uma quinta-feira.
                Text("qui sex sáb dom seg ter qua".split(' ')[((dia - 6 + i) % 7).toInt()].take(3), color = if (i == 6) Cores.Texto else Cores.Apagado, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    if (hoje.seguidos > 1) Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icone(R.drawable.ic_sequencia, null, cor = Cores.Som)
        Text("${hoje.seguidos} dias", color = Cores.Som, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun LinhaDoSalvo(s: Salvo, aoAbrir: (Salvo) -> Unit, aoTirar: (Salvo) -> Unit) = Row(Modifier.fillMaxWidth().clickable { aoAbrir(s) }.heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
        Text(s.en, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(s.pt, color = Cores.Apagado, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    Text(voltaEm(s.proximo), Modifier.padding(start = 10.dp), color = Cores.Apagado, style = MaterialTheme.typography.labelMedium)
    BotaoDesenho(R.drawable.ic_apagar, "Tirar ${s.en} dos salvos", { aoTirar(s) }, cor = Cores.Apagado)
}

private fun voltaEm(proximo: Long): String = when (val dias = diaDe(proximo) - diaDe(System.currentTimeMillis())) {
    in Long.MIN_VALUE..0 -> "hoje"
    1L -> "amanhã"
    else -> "$dias dias"
}

// --- Durante o treino ---

@Composable
private fun Sessao(modelo: ModeloDeTreino, exercicio: Exercicio, aoTocar: (Toque) -> Unit, modifier: Modifier) {
    BackHandler { modelo.sair() }
    Column(modifier.fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 20.dp, top = 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            BotaoDesenho(R.drawable.ic_fechar, "Sair do treino", modelo::sair, cor = Cores.Apagado)
            LinearProgressIndicator({ modelo.andamento }, Modifier.weight(1f).height(8.dp), color = Cores.Portugues, trackColor = Cores.Elevada, drawStopIndicator = {})
        }
        key(modelo.vez) {
            when (exercicio.tipo) {
                TipoDeExercicio.CONHECER -> Conhecer(modelo, exercicio.salvo, aoTocar)
                TipoDeExercicio.ENTENDER -> Entender(modelo, exercicio.salvo, aoTocar)
                TipoDeExercicio.OUVIR -> Escrever(modelo, exercicio.salvo, aoTocar, ouvindo = true)
                TipoDeExercicio.TRADUZIR -> Escrever(modelo, exercicio.salvo, aoTocar, ouvindo = false)
                TipoDeExercicio.FALAR -> Falar(modelo, exercicio.salvo, aoTocar)
            }
        }
    }
}

/** O exercício em cima, rolando se precisar, e os botões sempre à vista embaixo. */
@Composable
private fun ColumnScope.Exercicio(pergunta: String, botoes: @Composable ColumnScope.() -> Unit, conteudo: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp), Arrangement.spacedBy(14.dp)) {
        Text(pergunta, color = Cores.Apagado, style = MaterialTheme.typography.titleMedium)
        conteudo()
    }
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp), Arrangement.spacedBy(8.dp), content = botoes)
}

/** Lê o inglês sozinho quando ele aparece: ouvir é metade do treino. */
@Composable
private fun LerAoAparecer(texto: String) {
    val pecas = LocalPecas.current
    LaunchedEffect(texto) { pecas.leitor.falar(texto, Lingua.EN) }
}

@Composable
private fun EmIngles(texto: String, aoTocar: (Toque) -> Unit, pratica: PraticaDeFala = rememberPraticaDeFala(texto)) {
    val pecas = LocalPecas.current
    val lendo by pecas.leitor.lendo.collectAsStateWithLifecycle()
    TextoTocavel(texto, if (texto.length <= 22) Letras.Palavra else Letras.Ingles, { aoTocar(Toque(texto, it, Lingua.EN)) }, aceso = lendo?.takeIf { it.texto == texto }?.trecho, cores = pratica.cores)
    LinhaDoSom(texto, estilo = Letras.SomGrande)
    ResultadoDaFala(pratica)
    AcoesDoIngles(texto, pratica, salvo = false, aoSalvar = null)
}

/** Rola até este pedaço quando ele aparece; em tela baixa a resposta ficaria atrás dos botões. */
@Composable
private fun Modifier.aVista(): Modifier {
    val pedido = remember { BringIntoViewRequester() }
    LaunchedEffect(Unit) { pedido.bringIntoView() }
    return bringIntoViewRequester(pedido)
}

/** A tradução e a frase de onde a palavra veio. */
@Composable
private fun Significado(s: Salvo, aoTocar: (Toque) -> Unit, modifier: Modifier = Modifier) = Column(modifier, Arrangement.spacedBy(8.dp)) {
    Text(s.pt, color = Cores.Portugues, style = MaterialTheme.typography.titleLarge)
    s.frase?.let { frase -> Surface(shape = MaterialTheme.shapes.medium, color = Cores.Superficie) { TextoTocavel(frase, MaterialTheme.typography.bodyLarge, { aoTocar(Toque(frase, it, Lingua.EN)) }, Modifier.fillMaxWidth().padding(14.dp)) } }
}

@Composable
private fun ColumnScope.Conhecer(modelo: ModeloDeTreino, s: Salvo, aoTocar: (Toque) -> Unit) {
    LerAoAparecer(s.en)
    Exercicio(if (s.origem == "expressao") "Expressão nova" else "Palavra nova", {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BotaoVazado("Já sei", { modelo.conhecer(aprender = false) }, Modifier.weight(1f))
            BotaoCheio("Quero aprender", { modelo.conhecer(aprender = true) }, Modifier.weight(1.4f))
        }
    }) {
        EmIngles(s.en, aoTocar)
        Significado(s, aoTocar)
        ComoFalar(s.en)
    }
}

@Composable
private fun ColumnScope.Entender(modelo: ModeloDeTreino, s: Salvo, aoTocar: (Toque) -> Unit) {
    var mostrar by remember { mutableStateOf(false) }
    LerAoAparecer(s.en)
    Exercicio("O que quer dizer?", { if (mostrar) Notas(modelo, s, null) else BotaoCheio("Mostrar resposta", { mostrar = true }, Modifier.fillMaxWidth()) }) {
        EmIngles(s.en, aoTocar)
        if (mostrar) Significado(s, aoTocar, Modifier.aVista())
        else if (s.frase != null) Surface(shape = MaterialTheme.shapes.medium, color = Cores.Superficie) { Text(s.frase, Modifier.fillMaxWidth().padding(14.dp), style = MaterialTheme.typography.bodyLarge) }
    }
}

/** Escrever em inglês o que ouviu, ou o que está em português. */
@Composable
private fun ColumnScope.Escrever(modelo: ModeloDeTreino, s: Salvo, aoTocar: (Toque) -> Unit, ouvindo: Boolean) {
    val pecas = LocalPecas.current
    var resposta by remember { mutableStateOf("") }
    var correcao: Correcao? by remember { mutableStateOf(null) }
    var mostrar by remember { mutableStateOf(false) }
    val escreve = s.en.length <= CABE_ESCREVER
    if (ouvindo) LerAoAparecer(s.en)
    fun conferir() {
        if (resposta.isNotBlank()) correcao = corrigir(resposta, s.en)
        mostrar = true
        if (!ouvindo) pecas.leitor.falar(s.en, Lingua.EN)
    }
    Exercicio(if (ouvindo) "O que você ouviu?" else "Como se diz em inglês?", {
        if (mostrar) Notas(modelo, s, correcao?.let(::sugerida))
        else if (escreve) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BotaoVazado(if (ouvindo) "Não entendi" else "Não lembro", { resposta = ""; conferir() }, Modifier.weight(1f))
            BotaoCheio("Conferir", ::conferir, Modifier.weight(1f), ativo = resposta.isNotBlank())
        } else BotaoCheio("Mostrar resposta", ::conferir, Modifier.fillMaxWidth())
    }) {
        if (!ouvindo) Text(s.pt, color = Cores.Portugues, style = if (s.pt.length <= 22) Letras.Palavra else Letras.Ingles)
        else if (!mostrar) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            Acao(R.drawable.ic_ouvir, "Ouvir de novo", { pecas.leitor.falar(s.en, Lingua.EN) }, Cores.Ingles)
            Acao(R.drawable.ic_devagar, "Devagar", { pecas.leitor.falar(s.en, Lingua.EN, devagar = true) }, Cores.Ingles)
        }
        if (!mostrar && escreve) CampoDeTexto(
            resposta, { resposta = it }, "Escreva em inglês", Modifier.fillMaxWidth().semantics { contentDescription = "Sua resposta" },
            teclado = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done), acoes = KeyboardActions { if (resposta.isNotBlank()) conferir() },
        )
        if (mostrar) Column(Modifier.aVista(), Arrangement.spacedBy(14.dp)) {
            correcao?.let { c ->
                val (texto, cor) = when (c) { Correcao.CERTO -> "Certo" to Cores.Certo; Correcao.QUASE -> "Quase: confira a escrita" to Cores.Som; Correcao.ERRADO -> "Ainda não" to Cores.Erro }
                Text(texto, color = cor, style = MaterialTheme.typography.titleMedium)
                if (c != Correcao.CERTO) Explicacao("Você escreveu “${resposta.trim()}”.")
            }
            EmIngles(s.en, aoTocar)
            if (ouvindo) Significado(s, aoTocar)
        }
    }
}

private fun sugerida(c: Correcao) = when (c) { Correcao.CERTO -> Resposta.BOM; Correcao.QUASE -> Resposta.DIFICIL; Correcao.ERRADO -> Resposta.ERREI }

@Composable
private fun ColumnScope.Falar(modelo: ModeloDeTreino, s: Salvo, aoTocar: (Toque) -> Unit) {
    val texto = s.paraFalar
    val pratica = rememberPraticaDeFala(texto)
    var semFalar by remember { mutableStateOf(false) }
    val acerto = pratica.acerto
    Exercicio("Leia em voz alta", {
        when {
            acerto == null && !semFalar -> {
                BotaoCheio(if (pratica.ouvindo) "Parar" else "Falar", pratica::alternar, Modifier.fillMaxWidth(), if (pratica.ouvindo) R.drawable.ic_parar else R.drawable.ic_falar)
                TextButton({ if (modelo.vale) semFalar = true else modelo.responder(Resposta.BOM) }, Modifier.align(Alignment.CenterHorizontally)) { Text(if (modelo.vale) "Não posso falar agora" else "Pular esta") }
            }
            modelo.vale -> Notas(modelo, s, acerto?.let { if (it >= 0.95f) Resposta.BOM else if (it >= 0.6f) Resposta.DIFICIL else Resposta.ERREI })
            else -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BotaoVazado("Repetir", pratica::alternar, Modifier.weight(1f), R.drawable.ic_falar)
                BotaoCheio("Continuar", { modelo.responder(Resposta.BOM) }, Modifier.weight(1f))
            }
        }
    }) {
        EmIngles(texto, aoTocar, pratica)
        Explicacao(if (texto == s.en) s.pt else "${s.en}: ${s.pt}")
    }
}

/** Os quatro botões da agenda; o que combina com a correção vem aceso. */
@Composable
private fun Notas(modelo: ModeloDeTreino, s: Salvo, sugerida: Resposta?) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
    for (r in Resposta.entries) {
        val acesa = r == (sugerida ?: Resposta.BOM)
        Surface({ modelo.responder(r) }, Modifier.weight(1f), shape = MaterialTheme.shapes.medium, color = if (acesa) Cores.Portugues else Cores.Elevada, contentColor = if (acesa) Cores.Fundo else Cores.Texto) {
            Column(Modifier.heightIn(min = 60.dp).padding(horizontal = 2.dp, vertical = 8.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                Text(r.nome, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                Text(quandoVolta(s, r), color = if (acesa) Cores.Fundo else Cores.Apagado, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
    }
}

// --- Depois do treino ---

@Composable
private fun Fim(modelo: ModeloDeTreino, resumo: Resumo, modifier: Modifier) {
    BackHandler { modelo.sair() }
    val pecas = LocalPecas.current
    val hoje = remember { modelo.hoje(pecas.banco.salvos.value) }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
        Icone(R.drawable.ic_certo, null, cor = Cores.Certo, tamanho = 44.dp)
        Text("Treino feito", style = MaterialTheme.typography.headlineMedium)
        Text(
            when {
                resumo.feitos == 0 -> "Você já conhecia todas estas."
                !modelo.vale -> if (resumo.feitos == 1) "Você leu 1 frase." else "Você leu ${resumo.feitos} frases."
                else -> "Você lembrou ${resumo.acertos} de ${resumo.feitos}."
            },
            style = MaterialTheme.typography.bodyLarge,
        )
        if (modelo.vale && hoje.seguidos > 1) Explicacao("${hoje.seguidos} dias seguidos de treino.")
        Spacer(Modifier.height(8.dp))
        BotaoCheio("Concluir", modelo::sair, Modifier.fillMaxWidth())
        if (hoje.paraRever + hoje.novas > 0) BotaoVazado("Treinar mais", { modelo.comecar() }, Modifier.fillMaxWidth())
        else if (!modelo.vale) BotaoVazado("Ler mais frases", modelo::comecarFala, Modifier.fillMaxWidth())
    }
}
