# Inglês na Tela: desenho do app

Data: 2026-12-23. Nome de trabalho: **Inglês na Tela** (`com.inglesnatela.app`).

## Para quê

App de celular Android para treinar inglês com o que já aparece na tela. Ele
traduz por cima de qualquer app, nos dois sentidos, lê em voz alta para ensinar
a pronúncia e transforma o que foi traduzido em treino.

O que o dono pediu:

- "conhecimento total de inglês" e "uma sobreposição que traduza tudo que eu
  quero", de inglês para português e de português para inglês;
- foco em treinar inglês, com fala: o app lê em inglês para ensinar a pronúncia;
- traduzir **apenas uma palavra** com um toque nela;
- foco no inglês, que é o que ele mais vai usar: ler e entender inglês vem antes
  de escrever em inglês;
- foco em Android;
- só recursos gratuitos;
- o máximo de bases gratuitas de vocabulário, tudo compactado dentro do app,
  com a maior precisão possível;
- diminuir a letra do app dentro dele;
- "a sobreposição deve ser pequena": nada de cartão ou botão grande por cima dos
  outros apps.

## Metas

1. Traduzir a tela de qualquer app com um toque, inclusive texto em imagem.
2. Traduzir só uma palavra com um toque nela, em qualquer app e dentro do app.
3. Funcionar sem internet: dicionário, tradutor e frases vão dentro do app.
4. Ouvir qualquer palavra ou frase, normal e devagar, com sotaque americano ou
   britânico, e praticar a fala com conferência palavra por palavra.
5. Treinar todo dia com o que foi salvo e com palavras novas do nível escolhido.
6. Tradução em português do Brasil, com expressões e gírias pelo sentido.

## Fora do escopo

- Inteligência artificial paga, conta, servidor, anúncio ou coleta de dados.
- iPhone.
- Ligação com o painel que já existe neste repositório.
- Publicação na Play Store.

## O que seria um fracasso

- Mostrar uma tradução errada com cara de certa. Quando houver mais de um
  sentido, o app mostra os outros; quando não souber, diz que não sabe.
- Ler a tela sem o dono tocar no botão.
- Perder as palavras salvas ao atualizar.

## Limites conhecidos

- Android 9 ou mais novo, processador de 64 bits. Texto em imagem exige
  Android 11 ou mais novo.
- O botão usa a permissão de acessibilidade. Apps que bloqueiam captura de tela
  (bancos, por exemplo) só têm lido o texto comum, nunca as imagens.
- A voz e o reconhecimento de fala são os do próprio Android. O pacote de voz em
  inglês pode precisar ser baixado uma vez.
- Desde 30/09/2026 o Android no Brasil restringe apps de desenvolvedor não
  verificado. A instalação exige a liberação no aparelho (24 horas) ou cabo.

## Caminhos avaliados

**Tradutor**

| Opção | A favor | Contra |
|---|---|---|
| Modelos do Firefox (Mozilla), dentro do app | Cabem no app (cerca de 51 MB); funcionam sem internet desde a instalação; dá para medir e corrigir a saída | Exige compilar o motor para Android; conversa informal às vezes sai em português de Portugal |
| ML Kit (Google) | Pronto para usar | Baixa o pacote de português depois; não dá para medir aqui nem embutir |
| Serviço gratuito na internet | Frases longas melhores | Manda o texto da tela para fora; tem limite diário; para sem internet |

Escolhido: **modelos do Firefox**, com camadas próprias em volta (abaixo).

**Leitura da tela**

| Opção | A favor | Contra |
|---|---|---|
| Acessibilidade + captura do próprio serviço | Um toque; pega o texto exato e a posição | Permissão forte |
| Gravação de tela | Não usa acessibilidade | O Android pede autorização a cada uso; só enxerga imagem |

Escolhido: **acessibilidade**, como mostrado ao dono.

**Voz**

A do Android foi escolhida em vez de uma voz embutida: é natural, gratuita e não
aumenta o app. A escolha pode ser revista se o aparelho não tiver boa voz.

## Como a tradução fica precisa

O texto passa por camadas, nesta ordem:

1. **Limpeza:** abreviações de internet viram palavras ("idk", "vc", "blz").
2. **Frase conhecida:** frase inteira que já existe traduzida por gente é usada
   como está.
3. **Texto curto de botão:** glossário próprio ("Like" é "Curtir").
4. **Expressões:** a expressão é trocada pelo sentido antes de traduzir
   ("raining cats and dogs" é "chover muito") e fica explicada no cartão.
5. **Tradutor** do Firefox.
6. **Ajuste brasileiro:** "Está a chover" vira "Está chovendo", "ecrã" vira
   "tela".

Palavra solta não passa pelo tradutor: vem do dicionário, com os sentidos em
ordem de uso. O cartão da frase traz a parte "Palavra por palavra", que substitui
sem custo o botão "Explicar" do primeiro desenho.

## Bases dentro do app

| Base | Uso | Licença |
|---|---|---|
| Wikcionário em inglês e em português | Sentidos, traduções, expressões, gírias, exemplos, pronúncia | CC BY-SA |
| Open English WordNet | Definições e sinônimos | CC BY 4.0 |
| OpenWordnet-PT | Traduções por sentido | CC BY 4.0 |
| WikDict e FreeDict | Traduções, para conferir umas com as outras | CC BY-SA / GPL |
| Tatoeba | Frases com tradução humana | CC BY 2.0 |
| CMUdict e ipa-dict | Pronúncia americana e britânica | BSD / MIT |
| CEFR-J e Octanove | Nível A1 a C2 de cada palavra | citação / CC BY-SA |
| wordfreq | Quais palavras são mais usadas | CC BY-SA |
| Listas próprias | Expressões, gírias, botões e português do Brasil | deste repositório |

Cada tradução guarda quantas bases concordam com ela, e essa concordância
define a ordem em que aparece. As fontes e licenças ficam em uma tela do app.

## Telas

- **Traduzir:** caixa de texto, microfone, resultado com ouvir, ouvir devagar,
  repetir, palavra por palavra, copiar e salvar.
- **Dicionário:** busca nas duas línguas; nível, pronúncia, sentidos, exemplos,
  formas e expressões.
- **Treinar:** treino do dia, palavras novas por nível, treino de fala e lista de
  salvos.
- **Ajustes:** tamanho da letra, botão flutuante e o tamanho dele, sotaque,
  velocidade, nível, privacidade, cópia de segurança e fontes.
- **Botão flutuante:** um toque lê a tela no último modo usado; segurar abre
  "Escrever em inglês"; arrastar muda de lugar. Dois ícones na coluna do botão
  trocam o modo:
  - **Tela inteira:** a tradução aparece por cima; tocar em um trecho abre o cartão.
  - **Palavra:** a tela original continua visível e cada palavra pode ser tocada. O
    cartão mostra só aquela palavra: significado, pronúncia, ouvir e salvar. O
    primeiro significado é o que combina com a frase onde ela está; se a palavra faz
    parte de uma expressão, a expressão aparece junto.
- **Sobreposição pequena:** o botão tem 40 dp (80% a 140% em Ajustes). O cartão abre
  colado no texto tocado, só com o inglês, a pronúncia, o português e uma linha de
  ícones; o resto fica em "mais". Ele não cobre o texto tocado nem o botão e nunca
  passa de metade da tela. O painel de escrever é uma linha que cresce com o texto.
- **Palavra tocável dentro do app:** nas frases, exemplos e resultados, tocar em uma
  palavra abre o mesmo cartão.
- **Outros atalhos:** "Traduzir" no menu de texto selecionado, compartilhar texto
  com o app e botão no painel rápido.

A aparência segue o painel: fundo `#0B0F17`, superfícies `#10161F` e `#182130`,
verde-água `#1FB6B6`, azul `#5B9CFA`, âmbar `#F5B342`, Space Grotesk e Inter.

## Regras

- **Direção:** se a tela tem inglês, só o inglês é traduzido. Se está toda em
  português, vai para o inglês. Um botão inverte. Outras línguas ficam como estão.
- **Senhas:** campo de senha nunca é lido.
- **Privacidade:** o app não tem permissão de internet. O texto não sai dele; a
  exceção é o microfone, porque o reconhecimento de fala do Android pode usar a
  internet do próprio sistema.
- **Treino:** mesma conta de repetição do painel (SM-2, nota de 0 a 5).
- **Cópia de segurança:** exportar e importar os salvos em um arquivo.

## Construção

- Pasta `app-ingles/`, em Kotlin com Jetpack Compose, um módulo só. Nomes e
  comentários em português, como no resto do repositório.
- Motor de tradução: bergamot-translator compilado para ARM64, com ponte própria.
- Dicionário: arquivo único gerado por scripts em `app-ingles/dados/`.
- Regras de texto, tradução, pronúncia e treino em código sem Android, com testes.
- A chave de assinatura não vai para o repositório, que é público.
- Teste do botão flutuante em emulador, se ele rodar aqui; a prova final é no
  celular do dono.

## Decisões de quem constrói

Nome e identificador do app, bibliotecas, tamanho máximo do dicionário e a ordem
de construção.
