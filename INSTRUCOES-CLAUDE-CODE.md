# Instruções para o Claude Code

Este projeto já está funcional e testado (build limpo, fluxo de senha
testado com simulação de servidor, zero erros de console). O que segue
é contexto para continuar o trabalho com segurança.

## O que é

Site com três seções (Estudos, Tarefas, Finanças), protegido por uma
senha única do site (não por conta de usuário). Stack: Vite + React,
Netlify Functions (servidor), Supabase (banco de dados, acessado só
pelo servidor via chave `service_role`).

## O que já foi feito e testado

- `npm install && npm run build` roda limpo (bundle ~330KB gzip ~94KB)
- Testei renderizando o bundle final num DOM simulado (jsdom):
  - Tela de senha aparece corretamente
  - Sem a função `/api/entrar` publicada, mostra aviso claro em vez de
    travar (simula uma resposta 404)
  - Simulando a função respondendo certo, o fluxo completo funciona:
    senha correta → token salvo em localStorage → painel abre com as
    três seções na sidebar
- Não tenho como testar as funções do Netlify de verdade neste
  ambiente (preciso de `netlify dev` rodando com as variáveis reais) —
  isso vale a pena confirmar localmente antes de publicar

## Pontos de atenção para revisar

1. **`netlify/functions/dados.js` importa de `../../src/lib/fusao*.js`**
   (caminho relativo saindo da pasta de funções). Isso deveria
   funcionar com o bundler padrão da Netlify (esbuild, resolve imports
   relativos automaticamente), mas vale rodar `netlify dev` e testar
   uma leitura/gravação de verdade antes de confiar. Se o bundler
   reclamar do import cruzando pastas, a solução é duplicar esses três
   arquivos de fusão para dentro de `netlify/functions/` — são módulos
   pequenos e sem dependência de navegador, então copiar é seguro.

2. **A senha trafega em texto simples** no corpo do POST para
   `/api/entrar` — isso é seguro porque HTTPS já criptografa a conexão
   inteira (é assim que qualquer login funciona), mas vale confirmar
   que o site sempre roda em HTTPS (Netlify faz isso por padrão).

3. **Sem limite de tentativas de senha** além do atraso de 400ms por
   tentativa errada em `entrar.js`. Para uso pessoal isso provavelmente
   basta, mas se quiser mais proteção contra força bruta, dá para
   adicionar um contador de tentativas por IP (ex.: usando o Netlify
   Blobs ou um contador simples em memória com reset por tempo).

4. **O token nunca expira.** Uma vez que o navegador guarda o token
   (após senha correta), ele vale para sempre, até a senha ser trocada
   no servidor ou o usuário limpar os dados do site. Se quiser expiração
   por tempo, dá para incluir um timestamp assinado no token e checar
   validade em `_shared.js`.

5. **Teste de ponta a ponta real**: eu simulei as respostas do servidor
   com JavaScript falso — nunca rodou contra um Supabase de verdade.
   Antes de considerar pronto, vale rodar `netlify dev` localmente com
   as três variáveis (`PAINEL_SENHA`, `SUPABASE_URL`,
   `SUPABASE_SERVICE_ROLE_KEY`) reais e confirmar: entrar com a senha
   certa, criar uma tarefa, recarregar a página e ver se ela persiste.

## O que NÃO mexer sem necessidade

- `src/lib/fusao.js` e os três `fusaoX.js` — a lógica de União por id +
  carimbo + lápide já foi pensada para nunca perder dado em conflito
  entre aparelhos. Qualquer mudança aqui merece teste manual de
  "dois aparelhos editando ao mesmo tempo".
- `supabase/schema.sql` — de propósito, a tabela tem RLS ligado e ZERO
  políticas. Isso é intencional: só a chave `service_role` (que ignora
  RLS) consegue tocar nos dados, então nem colocar uma política "aberta"
  por engano é possível. Não adicione políticas a menos que mude
  também o modelo de autenticação.
