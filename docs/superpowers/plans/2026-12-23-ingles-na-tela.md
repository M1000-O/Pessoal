# Inglês na Tela: plano de construção

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** App Android que traduz a tela entre inglês e português sem internet, lê em voz alta e transforma o que foi traduzido em treino.

**Architecture:** Um módulo Android em Kotlin. As regras de texto, tradução, pronúncia e treino ficam em `nucleo/`, sem nada de Android, e rodam em testes comuns. O tradutor é o motor do Firefox compilado em C++ com uma ponte própria; o dicionário é um arquivo compacto lido direto de dentro do app, gerado por scripts em Python.

**Tech Stack:** Kotlin, Jetpack Compose, C++ (NDK r28c), bergamot-translator, ML Kit Text Recognition embutido, Python 3.

**Spec:** `docs/superpowers/specs/2026-12-23-ingles-na-tela-design.md`

## Global Constraints

- Pacote `com.inglesnatela.app`, nome na tela "Inglês na Tela", pasta `app-ingles/`.
- Android 9 (API 28) no mínimo, só `arm64-v8a` na versão final.
- O app não pede a permissão `INTERNET`, nem por meio de bibliotecas.
- Campo de senha nunca é lido.
- Nada pago, nenhuma conta, nenhuma coleta.
- Nomes, comentários e textos em português do Brasil.
- Chave de assinatura fora do repositório. Modelos e dicionário gerado também: os scripts os recriam.
- Cores: `#0B0F17`, `#10161F`, `#182130`, `#E8EEF7`, `#93A1B5`, `#1FB6B6`, `#5B9CFA`, `#F5B342`. Letras: Space Grotesk e Inter.

## Review Focus

1. Tela em espanhol ou outra língua: o texto fica como está, não vira "inglês" nem "português" (Tarefa 3).
2. Emoji, link, @menção, #hashtag, número e código no meio da frase: saem iguais na tradução (Tarefa 4).
3. Artigo muito longo ou tela com centenas de textos: traduz em partes, de cima para baixo, sem travar (Tarefa 4).
4. A tela rola ou muda enquanto a tradução está sendo feita: nada fica desenhado no lugar errado (Tarefa 10).
5. Aparelho sem voz em inglês ou microfone negado: o app explica o que fazer em vez de ficar mudo (Tarefa 8).

---

### Tarefa 1: Projeto e motor de tradução

**Files:**
- Create: `app-ingles/settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`
- Create: `app-ingles/nativo/ponte.cpp`, `nativo/CMakeLists.txt`, `nativo/compilar.sh`, `nativo/baixar-modelos.sh`
- Create: `app/src/main/java/com/inglesnatela/app/motor/MotorFirefox.kt`, `nucleo/Lingua.kt`, `nucleo/traducao/Motor.kt`
- Test: `app/src/test/java/com/inglesnatela/app/motor/MotorFirefoxTest.kt`

**Interfaces — Produces:**
- `enum class Lingua { EN, PT, OUTRA }` com `val oposta: Lingua`
- `interface Motor { fun traduzir(textos: List<String>, de: Lingua): List<String> }`
- `class MotorFirefox(abrir: (nome: String) -> ByteBuffer, fios: Int) : Motor, Closeable`

- [ ] Teste: `MotorFirefoxTest` traduz `"The truck broke down on the highway."` e espera `"O caminhão quebrou na rodovia."`; traduz uma lista de 40 frases e espera 40 saídas na mesma ordem; texto com emoji `"Good morning 😀"` volta com `😀`; texto vazio volta vazio.
- [ ] Rodar e ver falhar (biblioteca ausente).
- [ ] Escrever `ponte.cpp`: modelos lidos da memória, textos em UTF-8 por `byte[][]`, erro do motor vira exceção em Java, `fios` cópias do modelo dividem os lotes.
- [ ] `compilar.sh` gera `libingles.so` para `arm64-v8a`, `x86_64` (emulador) e Linux (testes).
- [ ] Rodar os testes e gerar um APK vazio. Commit.

### Tarefa 2: Arquivo compacto do dicionário

**Files:**
- Create: `app-ingles/dados/tabelas.py`, `app/src/main/java/com/inglesnatela/app/nucleo/tabelas/ArquivoDeTabelas.kt`
- Test: `app-ingles/dados/testes/test_tabelas.py`, `app/src/test/.../nucleo/tabelas/ArquivoDeTabelasTest.kt`

**Interfaces — Produces:**
- Python: `gravar(caminho: str, tabelas: dict[str, Iterable[tuple[str, bytes]]])`, chaves em ordem crescente
- Kotlin: `class ArquivoDeTabelas(dados: ByteBuffer) { fun tabela(nome: String): Tabela }`
- `class Tabela { val tamanho: Int; fun buscar(chave: String): ByteArray?; fun aPartirDe(prefixo: String, limite: Int): List<Pair<String, ByteArray>> }`

Blocos de 64 KB comprimidos com deflate e um índice com a primeira chave de cada bloco. Lido por mapeamento de memória, sem descompactar no aparelho.

- [ ] Testes: 50 mil chaves gravadas em Python e todas achadas em Kotlin; chave ausente devolve `null`; primeira e última chave do arquivo; prefixo que atravessa dois blocos; arquivo cortado dá erro claro ao abrir.
- [ ] Implementar os dois lados, rodar, commit.

### Tarefa 3: Texto e idioma

**Files:**
- Create: `nucleo/texto/Tokens.kt`, `nucleo/texto/Chave.kt`, `nucleo/idioma/DetectorDeIdioma.kt`
- Test: um arquivo de teste para cada um

**Interfaces — Produces:**
- `data class Token(val texto: String, val inicio: Int, val fim: Int, val tipo: TipoDeToken)`; `enum class TipoDeToken { PALAVRA, NUMERO, LINK, MENCAO, EMOJI, OUTRO }`
- `fun tokenizar(texto: String): List<Token>`; `fun chave(texto: String): String` (minúsculas, sem acento, aspas e espaços unificados)
- `class DetectorDeIdioma(pesos: Map<String, PesosDeLingua>) { fun detectar(texto: String): Lingua }`

- [ ] Testes: `"don't"` e `"mother-in-law"` são uma palavra; link e @menção não são quebrados; `"Settings"`→EN, `"Configurações"`→PT, `"Voce vai hoje?"`→PT, `"No me digas"`→OUTRA, `"12:45"`→OUTRA, `"Netflix"`→OUTRA; 200 frases de cada língua do NTREX com pelo menos 99% de acerto.
- [ ] Implementar, rodar, commit.

### Tarefa 4: Camadas da tradução

**Files:**
- Create: `nucleo/traducao/Abreviacoes.kt`, `Glossario.kt`, `Expressoes.kt`, `Brasileiro.kt`, `Tradutor.kt`
- Create: `app-ingles/dados/curadoria/{abreviacoes_en,abreviacoes_pt,botoes,expressoes_en,expressoes_pt,brasileiro}.tsv`
- Test: um arquivo por classe e `TradutorTest.kt` com o motor de verdade

**Interfaces — Consumes:** `Motor`, `Lingua`, `tokenizar`, `chave`, `DetectorDeIdioma`.

**Interfaces — Produces:**
- `data class Traducao(val original: String, val traduzido: String, val de: Lingua, val para: Lingua, val origem: Origem, val expressoes: List<ExpressaoAchada>, val outras: List<String>)`
- `enum class Origem { MOTOR, FRASE_PRONTA, GLOSSARIO, DICIONARIO, IGUAL }`
- `interface FrasesProntas { fun procurar(texto: String, de: Lingua): List<String> }`
- `class Tradutor(...) { fun traduzir(textos: List<String>, de: Lingua): List<Traducao>; fun emPartes(textos: List<String>, de: Lingua, parte: Int, aoFicarPronta: (Int, Traducao) -> Unit) }`

- [ ] Testes do tradutor: `"It's raining cats and dogs."` contém "chovendo" e não contém "gatos"; `"Like"`→"Curtir"; `"idk what ur talking about lol"` não contém "idk"; `"Can you give me a hand with this?"` não contém "dar-me"; `"vc vai vir hj?"`→ contém "today"; `"Você pode me quebrar um galho?"` contém "favor" ou "help"; link, @menção e emoji saem iguais; 300 textos chegam em partes, na ordem.
- [ ] Testes do `Brasileiro`: `"Está a chover"`→`"Está chovendo"`, `"Pode dar-me uma mão?"`→`"Pode me dar uma mão?"`, `"Como estás?"`→`"Como você está?"`, `"o ecrã do telemóvel"`→`"a tela do celular"`; texto já brasileiro não muda.
- [ ] Implementar, rodar, medir de novo no NTREX (não pode piorar), commit.

### Tarefa 5: Pronúncia

**Files:**
- Create: `nucleo/pronuncia/SomBrasileiro.kt`, `DicasDeSom.kt`, `Comparador.kt`
- Test: um arquivo para cada

**Interfaces — Produces:**
- `fun somBrasileiro(ipa: String): String`; `fun dicasDeSom(palavra: String, ipa: String): List<Dica>`
- `data class PalavraFalada(val texto: String, val certa: Boolean, val ouvida: String?)`
- `fun compararFala(alvo: String, hipoteses: List<String>): List<PalavraFalada>`

- [ ] Testes: `ˈlʊkɪŋ`→`lúkin`, `ˈfɔɹwɚd`→`fóruârd`, `θɪŋk` traz a dica do "th"; comparar `"I'm going to the store"` com `"i am going to the store"` dá tudo certo; com `"i am going to store"` só "the" sai errada; números falados valem ("2" = "two").
- [ ] Implementar, rodar, commit.

### Tarefa 6: Bases e montagem do dicionário

**Files:**
- Create: `app-ingles/dados/baixar.sh`, `montar.py`, `fontes/{wiktionary,wordnet,openwordnet,wikdict,freedict,tatoeba,pronuncia,niveis,frequencia}.py`, `FONTES.md`
- Test: `app-ingles/dados/testes/` com amostras pequenas de cada fonte

**Interfaces — Produces:** `dicionario.bin` com as tabelas `en`, `pt` (verbetes em JSON), `frases` (id → `en\tpt`), `memoria_en`, `memoria_pt` (frase → ids), `freq_en`, `freq_pt`, `freq_outras`.

Verbete: `{"p":palavra,"us":ipa,"uk":ipa,"n":nível,"t":[[classe,tradução,votos]],"s":[[classe,definição,[traduções],[marcas]]],"f":[[tipo,forma]],"y":[sinônimos],"x":[expressões],"e":[ids de frases],"de":[[lema,tipo]]}`; campo vazio não é gravado.

- [ ] Testes: tradução que aparece em mais bases vem primeiro; tradução marcada como de Portugal vem depois; `went` aponta para `go`; nenhum verbete vazio; toda frase citada existe.
- [ ] Conferir 100 palavras comuns com a tradução esperada (`dados/testes/gabarito.tsv`) e exigir 95 acertos na primeira posição.
- [ ] Implementar, montar, commit dos scripts.

### Tarefa 7: Dicionário no app e palavra por palavra

**Files:**
- Create: `nucleo/dicionario/{Verbete,Dicionario,PalavraPorPalavra}.kt`
- Test: um arquivo para cada, com um dicionário pequeno de amostra

**Interfaces — Produces:**
- `class Dicionario(arquivo: ArquivoDeTabelas) : FrasesProntas { fun verbete(palavra: String, lingua: Lingua): List<Verbete>; fun sugerir(inicio: String, limite: Int): List<Sugestao>; fun exemplos(v: Verbete): List<Exemplo>; fun ipa(palavra: String, sotaque: Sotaque): String? }`
- `fun palavraPorPalavra(texto: String, traducao: String, dicionario: Dicionario): List<Pedaco>`
- `fun palavraNoContexto(frase: String, posicao: Int, traducao: String, dicionario: Dicionario): PalavraTocada?`, com `data class PalavraTocada(val palavra: String, val verbetes: List<Verbete>, val significado: String?, val expressao: Verbete?)`

- [ ] Testes: `"went"` devolve o verbete `go`; `"turned it down"` acha `turn down`; `"right"` mostra "direita" primeiro quando a tradução diz "Vire à direita"; busca com acento errado (`"voce"`) acha `você`; tocar em "down" de `"She turned down the offer"` devolve a expressão `turn down`; tocar em "saw" de `"I saw him yesterday"` mostra "ver", não "serra".
- [ ] Implementar, rodar, commit.

### Tarefa 8: Treino, dados do dono e voz

**Files:**
- Create: `nucleo/treino/{Agenda,Sessao,Correcao}.kt`, `dados/{Banco,Preferencias,CopiaDeSeguranca}.kt`, `voz/{Leitor,Ouvinte}.kt`
- Test: um arquivo para cada

**Interfaces — Produces:**
- `data class Salvo(id, en, pt, origem, criadoEm, ef, intervalo, repeticoes, proximo)`; `fun agendar(s: Salvo, nota: Int, agora: Long): Salvo` (mesma conta de `src/paginas/Estudo.jsx`)
- `enum class TipoDeExercicio { ENTENDER, OUVIR, TRADUZIR, FALAR }`; `fun montarSessao(devidos: List<Salvo>, novos: List<Salvo>, temMicrofone: Boolean): List<Exercicio>`
- `fun corrigir(resposta: String, esperado: String): Correcao` (`CERTO`, `QUASE`, `ERRADO`)
- `class Leitor { val estado: StateFlow<EstadoDaVoz>; fun falar(texto: String, lingua: Lingua, devagar: Boolean) }`, com `EstadoDaVoz { PRONTA, FALTA_VOZ, SEM_MOTOR }`
- `class Ouvinte { fun ouvir(lingua: Lingua): Flow<EventoDeFala> }`

- [ ] Testes: a agenda dá os mesmos números do painel para as notas 5, 4, 3 e 1; `"I am"` vale `"I'm"`; erro de uma letra é `QUASE`; exportar e importar devolve os mesmos salvos sem duplicar; sem microfone não há exercício de fala; sem voz em inglês o estado é `FALTA_VOZ`.
- [ ] Implementar, rodar, commit.

### Tarefa 9: Telas do app

**Files:**
- Create: `Aplicativo.kt`, `telas/{Principal,Tema,TelaTraduzir,TelaDicionario,TelaTreinar,TelaAjustes,TelaBoasVindas,CartaoDeFrase}.kt`
- Test: `telas/TelasTest.kt` (Robolectric, com imagem de cada tela)

**Interfaces — Produces:** `@Composable fun CartaoDeFrase(estado: EstadoDoCartao, acoes: AcoesDoCartao)`, usado também pelo botão flutuante.

- [ ] Testes: traduzir uma frase mostra o resultado e o botão salvar passa a "Salvo"; buscar `went` abre `go`; fazer um treino de 3 itens chega à tela final; imagens de todas as telas em celular pequeno, letra grande e deitado, conferidas a olho.
- [ ] Implementar, rodar, commit.

### Tarefa 10: Botão flutuante

**Files:**
- Create: `flutuante/{ServicoDeTela,LeituraDaTela,JuntarTextos,Bolha,CamadaDeTraducao,CartaoFlutuante}.kt`, `res/xml/servico_de_tela.xml`
- Test: `flutuante/JuntarTextosTest.kt`, `flutuante/CamadaDeTraducaoTest.kt`

**Interfaces — Produces:**
- `data class TextoNaTela(val texto: String, val area: Area, val origem: OrigemDoTexto)`
- `fun juntarTextos(nos: List<TextoNaTela>, imagem: List<TextoNaTela>?): List<TextoNaTela>`
- `data class PalavraNaTela(val texto: String, val area: Area, val frase: String, val posicao: Int)`; `fun palavrasDaTela(textos: List<TextoNaTela>, imagem: List<TextoNaTela>?): List<PalavraNaTela>`; `fun palavraEm(x: Int, y: Int, palavras: List<PalavraNaTela>): PalavraNaTela?` (aceita toque até 12 dp fora da palavra)
- `enum class ModoDoBotao { TELA_INTEIRA, PALAVRA }`, guardado nas preferências
- `fun escolherDirecao(textos: List<TextoNaTela>, detector: DetectorDeIdioma, inverter: Boolean): Lingua`

- [ ] Testes: texto do app confirmado pela imagem aparece uma vez só; texto escondido atrás de outra janela não aparece; texto só da imagem entra; tela mista traduz só o inglês; senha fica fora; tela que mudou descarta o resultado; texto comprido cabe na caixa; toque entre duas palavras escolhe a mais próxima; toque longe de qualquer palavra não abre nada; o modo escolhido continua valendo no próximo toque.
- [ ] Implementar, rodar, commit.

### Tarefa 11: Escrever em inglês e atalhos

**Files:**
- Create: `flutuante/PainelEscrever.kt`, `flutuante/AtalhoNoPainelRapido.kt`
- Modify: `AndroidManifest.xml` (texto selecionado, compartilhar, painel rápido)
- Test: `flutuante/PainelEscreverTest.kt`

- [ ] Testes: texto recebido por seleção já chega traduzido; "Copiar" põe o inglês na área de transferência; português entra e inglês sai sem escolher direção.
- [ ] Implementar, rodar, commit.

### Tarefa 12: Prova final e entrega

- [ ] Rodar no emulador, se ele funcionar aqui: ligar o botão, traduzir a tela de Ajustes em inglês, abrir o cartão, segurar o botão, rolar a tela.
- [ ] Medir tempo de tradução, memória e tamanho do app.
- [ ] Conferir que o APK não pede `INTERNET`.
- [ ] Revisão do código por um revisor novo; corrigir o que for confirmado.
- [ ] Gerar a versão assinada, `README.md` com instalação e reconstrução, enviar o arquivo ao dono.
