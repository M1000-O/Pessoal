# Painel Pessoal — Estudos, Tarefas e Finanças

Um site só, com barra lateral: Estudos (cronômetro), Tarefas (listas) e
Finanças (gastos). Protegido por **uma senha só**, sem conta, sem e-mail,
sem link mágico — você escolhe a senha, ela fica guardada só no servidor,
e é isso.

## Como funciona por baixo

O navegador nunca fala direto com o banco de dados. Duas funções do
servidor (Netlify) ficam no meio:

- **`/api/entrar`** — recebe a senha, compara com `PAINEL_SENHA` (uma
  variável de ambiente, nunca aparece no código nem no navegador). Se
  bater, devolve um token derivado da senha.
- **`/api/dados`** — recebe esse token em todo pedido de leitura/escrita,
  confere de novo, e só então lê ou grava no Supabase usando a chave
  `service_role` (a chave "de verdade", que nunca é exposta ao navegador).

Isso é mais simples E mais seguro que o modelo anterior (Supabase Auth
com link por e-mail): nada de limite de e-mails, nada de "Redirect URL",
nada de tela de confirmação. A senha é tudo.

O banco continua guardando as três seções na mesma linha, cada uma na
sua fatia — sessões de estudo, tarefas, lançamentos financeiros, todos
com identificador e carimbo de tempo, fundidos por `src/lib/fusao.js` e
os três módulos específicos (`fusaoEstudo.js`, `fusaoTarefas.js`,
`fusaoFinancas.js`), do mesmo jeito de antes.

## Publicar — três contas, uma vez só

### 1. Supabase (banco de dados)

1. Crie uma conta em [supabase.com](https://supabase.com) e um projeto
   novo (se pedir organização, crie uma pessoal — organizações de time
   às vezes bloqueiam a criação de projeto)
2. **SQL Editor → New query** — cole o conteúdo de `supabase/schema.sql`
   e rode
3. **Project Settings → API → API Keys** — você vai precisar de dois
   valores aqui:
   - **Project URL**
   - Na aba de chaves **secretas** (não a publishable/anon!), a chave
     **`service_role`** — ela dá acesso total ao banco, por isso só
     entra numa variável do servidor, nunca no navegador

### 2. GitHub (guarda o código)

Suba a pasta inteira para um repositório (pode ser público — o código
não tem nenhum segredo dentro; os segredos ficam só nas variáveis de
ambiente da Netlify). Se for arrastar os arquivos pela interface do
GitHub, entre na pasta extraída do zip **primeiro** e selecione o
conteúdo dela — não arraste a pasta em si, senão tudo fica uma pasta
abaixo do esperado e o build quebra.

### 3. Netlify (publica o site)

1. **Add new project → Import an existing project → GitHub** → escolha
   o repositório
2. Antes de clicar em Deploy, adicione as variáveis de ambiente:

| Nome | Valor |
|---|---|
| `PAINEL_SENHA` | a senha que só você vai saber |
| `SUPABASE_URL` | o Project URL do Supabase |
| `SUPABASE_SERVICE_ROLE_KEY` | a chave `service_role` (secreta) |
| `ANTHROPIC_API_KEY` | opcional — só para os recursos de IA na aba Estudos |

3. **Deploy**. Depois de publicado, confira em **Project configuration
   → Visitor access** se não há nenhuma restrição de "membros do time"
   ligada — isso bloquearia a entrada de qualquer visitante, inclusive
   você, antes mesmo de chegar na tela de senha.

Pronto. Sem passo de redirect URL, sem confirmar e-mail, sem limite de
envios. Abra o site, digite a senha, ela fica lembrada nesse aparelho.

## Trocar a senha

Só mudar o valor de `PAINEL_SENHA` no Netlify e rodar **Trigger deploy**
de novo. Quem já tinha entrado antes vai precisar digitar a nova senha
na próxima vez (o token antigo para de bater com o novo).

## Rodar local

```bash
npm install
cp .env.example .env      # preencha as três variáveis do servidor
npx netlify dev            # roda o site E as funções juntos
```

Repare: `npm run dev` sozinho não sobe as funções (`/api/entrar`,
`/api/dados`), então a tela de senha nunca vai autenticar. Use
`netlify dev` para testar localmente com tudo funcionando.

## Mapa dos arquivos

| Arquivo | O que faz |
|---|---|
| `src/SenhaGate.jsx` | a tela de senha e o portão de entrada |
| `src/Casca.jsx` | barra lateral + cabeçalho — a moldura das três seções |
| `src/paginas/Estudo.jsx`, `Tarefas.jsx`, `Financas.jsx` | as três seções |
| `src/lib/nuvem.js` | fala com `/api/entrar` e `/api/dados`; nunca com o Supabase direto |
| `src/lib/fusao*.js` | regras de fusão (união por id, carimbo, lápide) — uma por seção |
| `netlify/functions/entrar.js` | confere a senha, devolve o token |
| `netlify/functions/dados.js` | lê/grava no Supabase com a chave service_role |
| `netlify/functions/claude.js` | proxy da IA (opcional) |
| `supabase/schema.sql` | uma tabela, sem política de acesso nenhuma — só a função entra |
