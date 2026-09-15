-- Painel Pessoal — uma senha só, uma linha só. Sem conta de usuário,
-- sem Supabase Auth: quem acessa essa tabela é só a função da Netlify,
-- usando a chave service_role (que ignora RLS por natureza).
--
-- RLS fica LIGADO e sem nenhuma política — ou seja, nem o anon nem
-- qualquer usuário autenticado consegue ler ou escrever aqui, nunca,
-- de jeito nenhum, direto do navegador. Só o service_role, só pela
-- função do servidor, só com a senha certa.

create table if not exists public.painel_dados (
  id            text primary key,
  dados         jsonb not null default '{}'::jsonb,
  atualizado_em timestamptz not null default now()
);

alter table public.painel_dados enable row level security;
-- Nenhuma policy é criada de propósito: RLS ligado + zero policies = acesso zero via anon/authenticated.
