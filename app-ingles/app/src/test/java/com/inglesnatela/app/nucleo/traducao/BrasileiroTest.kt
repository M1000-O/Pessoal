package com.inglesnatela.app.nucleo.traducao

import org.junit.Assert.assertEquals
import org.junit.Test

class BrasileiroTest {
    private val brasileiro = Brasileiro(ListasDeTeste::ler)

    /** Cada caso: inglês, o que o motor escreve, o que o app mostra. */
    private fun conferir(vararg casos: Triple<String, String, String>) {
        val erros = casos.mapNotNull { (en, motor, esperado) ->
            brasileiro.ajustar(motor, en).takeIf { it != esperado }?.let { "\n  $en\n    saiu:     $it\n    esperado: $esperado" }
        }
        assertEquals("", erros.joinToString(""))
    }

    @Test fun `estar a fazer vira estar fazendo`() = conferir(
        Triple("It's raining.", "Está a chover.", "Está chovendo."),
        Triple("The girls were looking at me.", "As raparigas estavam a olhar para mim.", "As garotas estavam olhando para mim."),
        Triple("It's killing me.", "Está a matar-me.", "Está me matando."),
        Triple("He is always asking.", "Ele está sempre a pedir.", "Ele está sempre pedindo."),
        Triple("He was about to criticize.", "Ele estava prestes a criticar.", "Ele estava prestes a criticar."),
        Triple("I'm aware of it.", "Estou a par disso.", "Estou a par disso."),
        Triple("The girl stood looking.", "A menina ficou a olhar.", "A menina ficou olhando."),
        Triple("The pan is bubbling.", "A panela está a borbulhar.", "A panela está borbulhando."),
    )

    @Test fun `fazendo longe do verbo estar`() = conferir(
        Triple("That's why I'm all over the place fighting.", "É por isso que estou em todo o lugar a lutar.", "É por isso que estou em todo o lugar lutando."),
        Triple("I saw him running.", "Vi-o a correr.", "Eu o vi correndo."),
        Triple("There are people waiting outside.", "Há pessoas a esperar lá fora.", "Há pessoas esperando lá fora."),
        Triple("He spent hours looking at the sea.", "Passou horas a olhar para o mar.", "Passou horas olhando para o mar."),
        Triple("He started laughing.", "Ele começou a rir.", "Ele começou a rir."),
        Triple("I'm learning to drive.", "Estou aprendendo a dirigir.", "Estou aprendendo a dirigir."),
        Triple("I'm thinking about the right to vote.", "Estou pensando no direito a votar.", "Estou pensando no direito a votar."),
        Triple("I have nothing to lose.", "Não tenho nada a perder.", "Não tenho nada a perder."),
        Triple("He is hoping to persuade people to visit.", "Ele espera persuadir as pessoas a visitar.", "Ele espera persuadir as pessoas a visitar."),
        Triple("The growing sanctions are meant to keep the pressure.", "As sanções crescentes são destinadas a manter a pressão.", "As sanções crescentes são destinadas a manter a pressão."),
        Triple("He is the first European to win, following Bjerregaard.", "Ele é o primeiro europeu a ganhar, depois de Bjerregaard.", "Ele é o primeiro europeu a ganhar, depois de Bjerregaard."),
        Triple("We are looking for ways of helping children to grow.", "Estamos vendo formas de ajudar as crianças a crescer.", "Estamos vendo formas de ajudar as crianças a crescer."),
        Triple("Nothing is going to change.", "Nada disso está disposto a mudar.", "Nada disso está disposto a mudar."),
    )

    @Test fun `pronome fica entre os dois verbos`() = conferir(
        Triple("You can't persuade me.", "Não me podes convencer.", "Você não pode me convencer."),
        Triple("He was so funny he was killing me!", "Ele era tão engraçado que me estava a matar!", "Ele era tão engraçado que estava me matando!"),
        Triple("He is going to help me.", "Ele vai-me ajudar.", "Ele vai me ajudar."),
        Triple("I can't do it.", "Não o posso fazer.", "Não posso fazê-lo."),
        Triple("He had told me.", "Ele me tinha dito.", "Ele tinha me dito."),
        Triple("They are going to get married.", "Eles se vão casar.", "Eles vão se casar."),
        Triple("You can see the sea from here.", "Pode-se ver o mar daqui.", "Pode-se ver o mar daqui."),
        Triple("We will have to plane it.", "Teremos que aplainá-la.", "Teremos que aplainá-la."),
    )

    @Test fun `pronome vai para antes do verbo`() = conferir(
        Triple("Can you give me a hand with this?", "Pode dar-me uma mão com isto?", "Pode me dar uma mão com isto?"),
        Triple("He gave me a gift.", "Ele deu-me um presente.", "Ele me deu um presente."),
        Triple("I gave him the book.", "Dei-lhe o livro.", "Eu lhe dei o livro."),
        Triple("They gave me a ride.", "Deram-me uma boleia.", "Eles me deram uma carona."),
        Triple("I was given a book.", "Deram-me um livro.", "Me deram um livro."),
        Triple("I tried to call you all night.", "Tentei ligar-te a noite toda.", "Tentei te ligar a noite toda."),
        Triple("The train was late.", "O comboio atrasou-se.", "O trem se atrasou."),
        Triple("He can become a doctor.", "Ele pode tornar-se médico.", "Ele pode se tornar médico."),
        Triple("I reported her.", "Denunciei-a.", "Eu a denunciei."),
        Triple("We sat down.", "Sentámo-nos.", "Nós nos sentamos."),
        Triple("I will give you a chance.", "Dar-te-ei uma oportunidade.", "Eu te darei uma oportunidade."),
        Triple("They are repairing it.", "Estão a repará-lo.", "Estão consertando-o."),
    )

    @Test fun `pronome que o brasileiro tambem usa depois fica onde esta`() = conferir(
        Triple("Remember me.", "Lembre-se de mim.", "Lembre-se de mim."),
        Triple("House for sale.", "Vende-se esta casa.", "Vende-se esta casa."),
        Triple("I want to see him tomorrow.", "Quero vê-lo amanhã.", "Quero vê-lo amanhã."),
        Triple("He was told: go home.", "Foi-lhe dito: vá para casa.", "Foi-lhe dito: vá para casa."),
        Triple("They want to attract her.", "Querem atraí-la.", "Querem atraí-la."),
        Triple("The umbrella is wet.", "O guarda-chuva está molhado.", "O guarda-chuva está molhado."),
        Triple("It fell, becoming famous.", "Caiu, tornando-se famoso.", "Caiu, tornando-se famoso."),
    )

    @Test fun `tu vira voce`() = conferir(
        Triple("How are you?", "Como estás?", "Como você está?"),
        Triple("Don't worry.", "Não te preocupes.", "Não se preocupe."),
        Triple("What's your name?", "Como te chamas?", "Como você se chama?"),
        Triple("Remember her answer?", "Lembra-te da resposta dela?", "Você se lembra da resposta dela?"),
        Triple("Do you remember that he loved you?", "Lembras-te que ele te amava?", "Você se lembra que ele te amava?"),
        Triple("You don't look your age!", "Não pareces a tua idade!", "Você não parece a sua idade!"),
        Triple("You should've told me earlier.", "Devias ter-me contado antes.", "Você devia ter me contado antes."),
        Triple("If you want, you can come.", "Se quiseres, podes vir.", "Se você quiser, pode vir."),
        Triple("I hope you like what I did.", "Espero que gostes do que fiz.", "Espero que você goste do que fiz."),
        Triple("I had a dream about you last night.", "Tive um sonho contigo ontem à noite.", "Tive um sonho com você ontem à noite."),
        Triple("This is for you.", "Isto é para ti.", "Isto é para você."),
        Triple("Can you sit down?", "Podes sentar-te?", "Você pode se sentar?"),
        Triple("How old are you?", "Quantos anos tens?", "Quantos anos você tem?"),
        Triple("Who are you?", "Quem és?", "Quem é você?"),
        Triple("What do you do?", "Que fazes?", "O que você faz?"),
        Triple("Don't drag me into your family affairs!", "Não me envolvas nos teus assuntos de família!", "Não me envolva nos seus assuntos de família!"),
        Triple("I bought your notes.", "Comprei as tuas notas.", "Comprei as suas notas."),
        Triple("You like french fries.", "Gostas de batatas fritas.", "Você gosta de batatas fritas."),
        Triple("It's better for you to go.", "É melhor ires.", "É melhor você ir."),
    )

    @Test fun `jeito brasileiro de juntar dois verbos`() = conferir(
        Triple("We need to solve this.", "Precisamos de resolver isto.", "Precisamos resolver isto."),
        Triple("I have to study.", "Tenho de estudar.", "Tenho que estudar."),
        Triple("You need to calm down.", "Tens de te acalmar.", "Você tem que se acalmar."),
        Triple("It turned out to be a useless search.", "Acabou por ser uma busca inútil.", "Acabou sendo uma busca inútil."),
        Triple("I can't eat anymore.", "Já não posso comer.", "Não posso mais comer."),
        Triple("I no longer work there.", "Já não trabalho lá.", "Não trabalho mais lá."),
        Triple("I don't feel like going out.", "Não me apetece sair.", "Não estou com vontade de sair."),
        Triple("We need help.", "Precisamos de ajuda.", "Precisamos de ajuda."),
        Triple("Don't stop valuing her.", "Não deixes de a valorizar.", "Não deixe de valorizá-la."),
        Triple("I came here to do it.", "Vim cá para o fazer.", "Vim cá para fazê-lo."),
        Triple("What's for dinner?", "O que há para o jantar?", "O que há para o jantar?"),
        Triple("Do you mind opening the window?", "Importa-se de abrir a janela?", "Você se importa de abrir a janela?"),
        Triple("Never mind, I found it.", "Não importa, encontrei-o.", "Não importa, eu o encontrei."),
        Triple("Stop putting it off.", "Pára de adiá-lo.", "Pare de adiá-lo."),
        Triple("I'm laughing a lot.", "Estou a rir-me muito.", "Estou rindo muito."),
        Triple("Don't take it.", "Não a tomes.", "Não a tome."),
    )

    @Test fun `nome que parece verbo ou outra palavra fica`() = conferir(
        Triple("Visitors help move pieces of the scenery to your seat.", "Os visitantes ajudam a mover peças do cenário até o seu lugar.", "Os visitantes ajudam a mover peças do cenário até o seu lugar."),
        Triple("Have you memorized your lines yet?", "Você já memorizou suas falas?", "Você já memorizou suas falas?"),
        Triple("He realized that he got hurt.", "Ele percebeu que se machucou.", "Ele percebeu que se machucou."),
        Triple("I don't get it.", "Não percebo.", "Não entendo."),
        Triple("The cell phone footage", "A filmagem do telefone celular", "A filmagem do telefone celular"),
        Triple("The Metropolitan Police said officers were there.", "A Polícia Metropolitana disse que policiais estavam lá.", "A Polícia Metropolitana disse que policiais estavam lá."),
        Triple("He takes it seriously.", "Ele leva isso a sério.", "Ele leva isso a sério."),
        Triple("The Metro News subway report", "O relatório do Metro News sobre o metro", "O relatório do Metro News sobre o metrô"),
    )

    @Test fun `ordem no jeito de voce`() = conferir(
        Triple("Go away!", "Vai-te embora!", "Vá embora!"),
        Triple("Show me your pictures, please.", "Mostra-me as tuas fotos, por favor.", "Me mostre as suas fotos, por favor."),
        Triple("Remember this.", "Lembra-te disto.", "Lembre-se disto."),
        Triple("Tell me the truth.", "Diz-me a verdade.", "Me diga a verdade."),
        Triple("If you need help, call me.", "Se precisares de ajuda, liga-me.", "Se você precisar de ajuda, me ligue."),
        Triple("Do you have anything to declare?", "Tem algo a declarar?", "Tem algo a declarar?"),
        Triple("Are you kidding me?", "Estás a brincar comigo?", "Você está brincando comigo?"),
        Triple("do you want it", "quer isso", "quer isso"),
        Triple("She shows the pictures.", "Mostra as fotos.", "Mostra as fotos."),
        Triple("Help is on the way.", "Ajuda está a caminho.", "Ajuda está a caminho."),
    )

    @Test fun `palavra do Brasil com artigo e adjetivo certos`() = conferir(
        Triple("the phone screen", "o ecrã do telemóvel", "a tela do celular"),
        Triple("The screen is broken.", "O ecrã está partido.", "A tela está quebrada."),
        Triple("My new address", "A minha nova morada", "O meu novo endereço"),
        Triple("Can you help me organize my files?", "Pode ajudar-me a organizar os meus ficheiros?", "Pode me ajudar a organizar os meus arquivos?"),
        Triple("His suit is blue.", "O fato dele é azul.", "O terno dele é azul."),
        Triple("The fact is that nobody knows.", "O fato é que ninguém sabe.", "O fato é que ninguém sabe."),
        Triple("I caught the bus.", "Apanhei o autocarro.", "Peguei o ônibus."),
        Triple("I caught it.", "Apanhei-o.", "Eu o peguei."),
        Triple("Save the file", "Guardar o ficheiro", "Salvar o arquivo"),
        Triple("Save your money", "Guarde o seu dinheiro", "Guarde o seu dinheiro"),
        Triple("SHARE THE SCREEN", "PARTILHAR O ECRÃ", "COMPARTILHAR A TELA"),
        Triple("This is the best day ever", "Este é o melhor dia de sempre", "Este é o melhor dia de todos os tempos"),
        Triple("AIDS research", "investigação sobre a SIDA", "pesquisa sobre a AIDS"),
        Triple("My mom's dog", "O cão da minha mãe", "O cachorro da minha mãe"),
    )

    @Test fun `grafia do Brasil`() = conferir(
        Triple("Antonio bought an energy-saving fridge.", "António comprou um frigorífico económico.", "Antônio comprou uma geladeira econômica."),
        Triple("The meeting is in June.", "A reunião é em Junho.", "A reunião é em junho."),
        Triple("I live in Rio de Janeiro.", "Moro no Rio de Janeiro.", "Moro no Rio de Janeiro."),
        Triple("We remodeled the kitchen.", "Remodelámos a cozinha.", "Remodelamos a cozinha."),
        Triple("It's not that hard.", "Não é assim tão difícil.", "Não é tão difícil assim."),
        Triple("Why don't you come?", "Porque não vens?", "Por que você não vem?"),
        Triple("I stayed because I wanted to.", "Fiquei porque queria.", "Fiquei porque queria."),
    )

    @Test fun `texto ja brasileiro nao muda`() {
        val frases = listOf(
            "Você pode me ajudar com isso?", "Ele está trabalhando em casa hoje.", "Nas quartas de final, as equipes jogam em casa.", "As contas estão na mesa.",
            "Eles compraram duas camisetas novas.", "O segundo andar está fechado.", "Clique aqui para salvar.", "Depois de três meses, voltamos.", "Seus pais são altos.",
            "Vou te contar uma coisa.", "Ela se chama Ana.", "As mulheres e os homens dali.", "Segunda-feira é feriado.", "Os lugares mais bonitos do mundo.",
        )
        conferir(*frases.map { Triple("You know the facts about your cities and the best places.", it, it) }.toTypedArray())
    }
}
