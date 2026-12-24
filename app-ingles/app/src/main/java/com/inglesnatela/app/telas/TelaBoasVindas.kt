package com.inglesnatela.app.telas

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Três passos na primeira vez: para que serve, o seu inglês e o botão flutuante. */
@Composable
fun TelaBoasVindas(aoConcluir: () -> Unit, modifier: Modifier = Modifier) {
    var passo by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(passo > 0) { passo-- }
    val ligado = botaoLigadoAgora()
    Column(modifier.fillMaxSize()) {
        key(passo) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 28.dp), Arrangement.spacedBy(14.dp)) {
                when (passo) {
                    0 -> ParaQueServe()
                    1 -> SeuIngles()
                    else -> LigarBotao(ligado)
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            when {
                passo < 2 -> BotaoCheio("Continuar", { passo++ }, Modifier.fillMaxWidth())
                ligado -> BotaoCheio("Começar a usar", aoConcluir, Modifier.fillMaxWidth())
                // O botão principal deste passo é o de abrir a Acessibilidade, ali em cima.
                else -> TextButton(aoConcluir, Modifier.heightIn(min = 48.dp)) { Text("Ligar o botão depois") }
            }
        }
    }
}

@Composable
private fun ParaQueServe() {
    Text("Entenda o inglês que aparece na sua tela", style = MaterialTheme.typography.headlineMedium)
    // O próprio cartão do app, com uma frase de verdade.
    Caixa(cor = Cores.Elevada) {
        Text("inglês", color = Cores.Ingles, style = MaterialTheme.typography.labelMedium)
        Text("I'm looking forward to it.", style = Letras.Ingles)
        LinhaDoSom("I'm looking forward to it.")
        Text("português", Modifier.padding(top = 12.dp), color = Cores.Portugues, style = MaterialTheme.typography.labelMedium)
        Text("Estou ansioso por isso.", style = Letras.Portugues)
    }
    Explicacao("Toque no botão flutuante e o app traduz a tela de qualquer aplicativo. Toque em uma palavra para ver o que ela quer dizer e ouvir como se fala. O que você salvar vira treino.")
    Explicacao("Tudo funciona sem internet e nada sai do seu celular.")
}

@Composable
private fun SeuIngles() {
    Text("Como está o seu inglês?", style = MaterialTheme.typography.headlineMedium)
    Explicacao("O treino traz palavras novas deste nível. Dá para mudar depois.")
    EscolherNivel()
    EscolherSotaque()
}

@Composable
private fun LigarBotao(ligado: Boolean) {
    Text("Ligue o botão flutuante", style = MaterialTheme.typography.headlineMedium)
    if (ligado) {
        Text("Pronto, o botão está ligado.", color = Cores.Certo, style = MaterialTheme.typography.titleMedium)
        Explicacao("Um toque traduz a tela. Segure para escrever em inglês. Arraste para mudar de lugar.")
    } else {
        Explicacao("Ele usa a Acessibilidade do Android para ler o texto da tela, e só lê quando você toca nele.")
        ComoLigar()
    }
}
