package com.inglesnatela.app.telas

import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inglesnatela.app.R
import com.inglesnatela.app.dados.CopiaDeSeguranca
import com.inglesnatela.app.dados.CopiaInvalida
import com.inglesnatela.app.dados.ModoDoBotao
import com.inglesnatela.app.flutuante.AtalhoNoPainelRapido
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.pronuncia.Sotaque
import com.inglesnatela.app.voz.EstadoDaVoz
import java.io.IOException
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val DESCRICAO_DO_NIVEL = mapOf(
    "A1" to "Estou começando", "A2" to "Entendo frases simples", "B1" to "Me viro nas conversas do dia a dia",
    "B2" to "Leio e converso com facilidade", "C1" to "Entendo quase tudo", "C2" to "Domino a língua",
)

@Composable
fun TelaAjustes(aoAvisar: (String) -> Unit, modifier: Modifier = Modifier) {
    var fontes by rememberSaveable { mutableStateOf(false) }
    BackHandler(fontes) { fontes = false }
    if (fontes) return TelaFontes({ fontes = false }, modifier)
    val pecas = LocalPecas.current
    val ajustes by pecas.preferencias.ajustes.collectAsStateWithLifecycle()
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
        TituloDaTela("Ajustes")
        // Fica no alto para o botão não fugir do dedo quando o texto da tela muda de tamanho.
        TamanhoDaLetra()
        BotaoFlutuante()

        TituloDaParte("Voz")
        EscolherSotaque()
        Velocidade()

        TituloDaParte("Treino")
        Text("Seu nível", style = MaterialTheme.typography.bodyLarge)
        EscolherNivel()
        Text("Palavras novas por dia", Modifier.padding(top = 14.dp), style = MaterialTheme.typography.bodyLarge)
        Opcoes(listOf(0, 3, 5, 10, 15), ajustes.novasPorDia, { if (it == 0) "Nenhuma" else "$it" }) { n -> pecas.preferencias.mudar { it.copy(novasPorDia = n) } }

        TituloDaParte("Cópia de segurança")
        Copia(aoAvisar)

        TituloDaParte("Privacidade")
        Explicacao(
            "O app não tem permissão de internet: nada do que ele lê na tela sai do celular. Ele só lê quando você toca no botão, e nunca lê senhas.\n\n" +
                "A exceção é o microfone. Quem reconhece a fala é o próprio Android, que pode usar a internet para isso.",
        )
        HorizontalDivider(Modifier.padding(top = 18.dp), color = Cores.Linha)
        Linha("Fontes e licenças", { fontes = true }, detalhe = "De onde vêm o dicionário e o tradutor")
    }
}

/** Diminui ou aumenta a letra do app inteiro, sem mexer na do celular. */
@Composable
private fun TamanhoDaLetra() {
    val pecas = LocalPecas.current
    val ajustes by pecas.preferencias.ajustes.collectAsStateWithLifecycle()
    Tamanho("letra", ajustes.letra, 60..140, R.drawable.ic_letra_menor, R.drawable.ic_letra_maior, Modifier.padding(bottom = 10.dp)) { mudar -> pecas.preferencias.mudar { it.copy(letra = mudar(it.letra)) } }
}

/** Um tamanho em porcentagem, com um botão para diminuir e outro para aumentar. */
@Composable
private fun Tamanho(deQue: String, tamanho: Float, limites: IntRange, menor: Int, maior: Int, modifier: Modifier = Modifier, passo: Int = 5, fundo: Color = Cores.Elevada, aoMudar: ((Float) -> Float) -> Unit) {
    val porcento = (tamanho * 100).roundToInt()
    fun mudar(quanto: Int) = aoMudar { ((it * 100).roundToInt() + quanto).coerceIn(limites) / 100f }
    val oOuA = if (deQue.endsWith("a")) "a" else "o"
    // Quando a letra está enorme, os botões descem para a linha de baixo em vez de espremer o nome.
    FlowRow(modifier.fillMaxWidth(), Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        Text("Tamanho d$oOuA $deQue", style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            BotaoDesenho(menor, "Diminuir $oOuA $deQue", { mudar(-passo) }, fundo = fundo, ativo = porcento > limites.first)
            Text("$porcento%", Modifier.widthIn(min = 64.dp).padding(horizontal = 4.dp), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            BotaoDesenho(maior, "Aumentar $oOuA $deQue", { mudar(passo) }, fundo = fundo, ativo = porcento < limites.last)
        }
    }
}

/** Se o botão está ligado, como ligar e o que um toque faz. */
@Composable
fun BotaoFlutuante() {
    val pecas = LocalPecas.current
    val contexto = LocalContext.current
    val ajustes by pecas.preferencias.ajustes.collectAsStateWithLifecycle()
    val ligado = botaoLigadoAgora()
    Caixa(cor = Cores.Elevada) {
        FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Text("Botão flutuante", style = MaterialTheme.typography.titleLarge)
            Etiqueta(if (ligado) "ligado" else "desligado", if (ligado) Cores.Certo else Cores.Som)
        }
        if (!ligado) {
            Explicacao("Traduz a tela de qualquer app com um toque. Para funcionar, ele precisa ser ligado na Acessibilidade do Android.", Modifier.padding(top = 4.dp, bottom = 12.dp))
            ComoLigar()
        } else {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("Mostrar o botão na tela", style = MaterialTheme.typography.bodyLarge)
                Switch(ajustes.botaoVisivel, { v -> pecas.preferencias.mudar { it.copy(botaoVisivel = v) } }, Modifier.semantics { contentDescription = "Mostrar o botão na tela" })
            }
            // O botão de verdade está na tela agora e muda junto.
            Tamanho("botão", ajustes.botao, 80..140, R.drawable.ic_menos, R.drawable.ic_mais, Modifier.padding(top = 8.dp), passo = 10, fundo = Cores.Superficie) { mudar -> pecas.preferencias.mudar { it.copy(botao = mudar(it.botao)) } }
            Text("Um toque no botão", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge)
            Opcoes(ModoDoBotao.entries, ajustes.modo, { if (it == ModoDoBotao.TELA_INTEIRA) "Traduz a tela toda" else "Deixa tocar em uma palavra" }) { m -> pecas.preferencias.mudar { it.copy(modo = m) } }
            Explicacao("Segure o botão para escrever em inglês. Arraste para mudar de lugar.", Modifier.padding(top = 6.dp))
            FlowRow(Modifier.fillMaxWidth().padding(top = 12.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                if (Build.VERSION.SDK_INT >= 33) BotaoVazado("Pôr um atalho no painel rápido", { AtalhoNoPainelRapido.oferecer(contexto) })
                BotaoVazado("Desligar na Acessibilidade", { abrirAcessibilidade(contexto) })
            }
        }
    }
}

/** Relê se o botão está ligado toda vez que a pessoa volta das configurações. */
@Composable
fun botaoLigadoAgora(): Boolean {
    val contexto = LocalContext.current
    var ligado by remember { mutableStateOf(botaoLigado(contexto)) }
    LifecycleResumeEffect(contexto) {
        ligado = botaoLigado(contexto)
        onPauseOrDispose { }
    }
    return ligado
}

/** Os passos para ligar o botão. Apps instalados por arquivo precisam de uma liberação a mais no Android 13 em diante. */
@Composable
fun ComoLigar() {
    val contexto = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Passo(1, "Abra a Acessibilidade, toque em “Inglês na Tela” e ligue.")
        BotaoCheio("Abrir a Acessibilidade", { abrirAcessibilidade(contexto) }, Modifier.fillMaxWidth())
        Passo(2, "Apareceu “Configuração restrita”? Abra as informações do app, toque nos três pontinhos lá em cima e em “Permitir configurações restritas”. Depois volte ao passo 1.")
        BotaoVazado("Abrir as informações do app", { abrirInformacoesDoApp(contexto) }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Passo(numero: Int, texto: String) = Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Text("$numero.", color = Cores.Portugues, style = MaterialTheme.typography.titleMedium)
    Text(texto, style = MaterialTheme.typography.bodyMedium)
}

@Composable
fun EscolherSotaque() {
    val pecas = LocalPecas.current
    val ajustes by pecas.preferencias.ajustes.collectAsStateWithLifecycle()
    val voz by pecas.leitor.estado.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        // A pessoa pode ter acabado de instalar a voz.
        pecas.leitor.verificar()
        onPauseOrDispose { }
    }
    Text("Sotaque", style = MaterialTheme.typography.bodyLarge)
    Opcoes(Sotaque.entries, ajustes.sotaque, { if (it == Sotaque.AMERICANO) "Americano" else "Britânico" }) { s ->
        pecas.preferencias.mudar { it.copy(sotaque = s) }
        pecas.leitor.falar(EXEMPLO_DE_VOZ, Lingua.EN)
    }
    if (voz == EstadoDaVoz.FALTA_VOZ || voz == EstadoDaVoz.SEM_MOTOR) FaltaVoz(voz)
}

@Composable
private fun Velocidade() {
    val pecas = LocalPecas.current
    val ajustes by pecas.preferencias.ajustes.collectAsStateWithLifecycle()
    val barra = remember(ajustes.velocidade) { SliderState(ajustes.velocidade, trackRange = 0.6f..1.3f) }
    Text("Velocidade da voz: ${(barra.value * 100).roundToInt()}%", Modifier.padding(top = 14.dp), style = MaterialTheme.typography.bodyLarge)
    Slider(
        barra, { barra.value = (it * 20).roundToInt() / 20f }, Modifier.semantics { contentDescription = "Velocidade da voz" },
        onValueChangeFinished = { pecas.preferencias.mudar { it.copy(velocidade = barra.value) }; pecas.leitor.falar(EXEMPLO_DE_VOZ, Lingua.EN) },
    )
}

private const val EXEMPLO_DE_VOZ = "This is how I will read to you."

@Composable
fun EscolherNivel() {
    val pecas = LocalPecas.current
    val ajustes by pecas.preferencias.ajustes.collectAsStateWithLifecycle()
    Opcoes(DESCRICAO_DO_NIVEL.keys.toList(), ajustes.nivel, { it }) { n -> pecas.preferencias.mudar { it.copy(nivel = n) } }
    Explicacao(DESCRICAO_DO_NIVEL.getValue(ajustes.nivel))
}

@Composable
fun <T> Opcoes(todas: List<T>, escolhida: T, nome: (T) -> String, aoEscolher: (T) -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    for (o in todas) FilterChip(
        o == escolhida, { aoEscolher(o) }, { Text(nome(o), style = MaterialTheme.typography.labelLarge) },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer, selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer),
    )
}

@Composable
private fun Copia(aoAvisar: (String) -> Unit) {
    val pecas = LocalPecas.current
    val contexto = LocalContext.current
    val escopo = rememberCoroutineScope()
    /** Lê ou grava o arquivo fora da tela e conta o que aconteceu. */
    fun fazer(arquivo: Uri?, trabalho: (Uri) -> String) {
        if (arquivo != null) escopo.launch {
            aoAvisar(withContext(Dispatchers.IO) {
                try { trabalho(arquivo) } catch (e: CopiaInvalida) { e.message!! } catch (_: IOException) { "Não consegui abrir este arquivo." } catch (_: SecurityException) { "O Android não deixou abrir este arquivo." }
            })
        }
    }
    val guardar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { arquivo ->
        fazer(arquivo) { uri ->
            contexto.contentResolver.openOutputStream(uri, "wt").use { (it ?: throw IOException()).write(CopiaDeSeguranca.fazer(pecas.banco).toByteArray()) }
            "Cópia guardada"
        }
    }
    val trazer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { arquivo ->
        fazer(arquivo) { uri ->
            val texto = contexto.contentResolver.openInputStream(uri).use { (it ?: throw IOException()).readBytes().decodeToString() }
            when (val novas = CopiaDeSeguranca.trazer(texto, pecas.banco)) { 0 -> "Nada de novo nesta cópia"; 1 -> "1 item trazido"; else -> "$novas itens trazidos" }
        }
    }
    Linha("Guardar uma cópia", { guardar.launch("ingles-na-tela-${LocalDate.now()}.json") }, detalhe = "Um arquivo com os salvos e o treino", desenho = R.drawable.ic_guardar)
    Linha("Trazer uma cópia", { trazer.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }, detalhe = "Junta com o que já está no app", desenho = R.drawable.ic_trazer)
}

private class Fonte(val nome: String, val uso: String, val licenca: String, val endereco: String)

private val FONTES = listOf(
    Fonte("Firefox Translations (Mozilla)", "Tradutor", "MPL 2.0", "https://github.com/mozilla/translations"),
    Fonte("Bergamot Translator e Marian", "Motor do tradutor", "MPL 2.0 e MIT", "https://github.com/browsermt/bergamot-translator"),
    Fonte("Wikcionário", "Traduções, sentidos e pronúncia", "CC BY-SA 4.0", "https://en.wiktionary.org"),
    Fonte("Open English WordNet", "Definições e sinônimos", "CC BY 4.0", "https://github.com/globalwordnet/english-wordnet"),
    Fonte("OpenWordnet-PT", "Traduções por sentido", "CC BY 4.0", "https://github.com/own-pt/openWordnet-PT"),
    Fonte("FreeDict", "Traduções", "GPL", "https://freedict.org"),
    Fonte("Tatoeba", "Frases de exemplo", "CC BY 2.0 FR", "https://tatoeba.org"),
    Fonte("CMU Pronouncing Dictionary", "Pronúncia americana", "BSD", "https://github.com/cmusphinx/cmudict"),
    Fonte("ipa-dict", "Pronúncia americana e britânica", "MIT", "https://github.com/open-dict-data/ipa-dict"),
    Fonte("CEFR-J e Octanove Vocabulary Profile", "Nível de cada palavra", "Uso livre com citação e CC BY-SA 4.0", "https://github.com/openlanguageprofiles/olp-en-cefrj"),
    Fonte("wordfreq", "Quais palavras são mais usadas", "Apache 2.0 e CC BY-SA 4.0", "https://github.com/rspeer/wordfreq"),
    Fonte("Lucide", "Desenhos dos botões", "ISC", "https://lucide.dev"),
    Fonte("Space Grotesk e Inter", "Letras", "SIL Open Font License 1.1", "https://fonts.google.com"),
)

@Composable
private fun TelaFontes(aoVoltar: () -> Unit, modifier: Modifier) {
    val contexto = LocalContext.current
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            BotaoDesenho(R.drawable.ic_voltar, "Voltar", aoVoltar)
            Text("Fontes e licenças", Modifier.padding(start = 6.dp), style = MaterialTheme.typography.titleLarge)
        }
        Explicacao("O dicionário e o tradutor foram montados com bases livres. Obrigado a quem as mantém.", Modifier.padding(vertical = 8.dp))
        for (f in FONTES) Linha(f.nome, { abrir(contexto, android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(f.endereco))) }, detalhe = "${f.uso}. ${f.licenca}", fim = { Icone(R.drawable.ic_abrir_fora, null, cor = Cores.Apagado) })
    }
}
