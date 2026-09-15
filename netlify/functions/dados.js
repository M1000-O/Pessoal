/* ------------------------------------------------------------------
 * Lê e grava a fatia de dados de uma seção (estudo/tarefas/financas).
 * Só quem manda o token certo (derivado da senha do site) passa daqui.
 * A chave service_role do Supabase nunca sai do servidor.
 * ------------------------------------------------------------------ */
import { createClient } from "@supabase/supabase-js";
import { autorizado, json } from "./_shared.js";
import { mesclarEstudo, assinaturaEstudo } from "../../src/lib/fusaoEstudo.js";
import { mesclarFinancas, assinaturaFinancas } from "../../src/lib/fusaoFinancas.js";
import { mesclarTarefas, assinaturaTarefas } from "../../src/lib/fusaoTarefas.js";

const REGRAS = {
  estudo: { mesclar: mesclarEstudo, assinatura: assinaturaEstudo },
  tarefas: { mesclar: mesclarTarefas, assinatura: assinaturaTarefas },
  financas: { mesclar: mesclarFinancas, assinatura: assinaturaFinancas },
};

const ID_LINHA = "painel"; // uma senha só = uma linha só, sem conta de usuário

function clienteSupabase() {
  const url = process.env.SUPABASE_URL;
  const chave = process.env.SUPABASE_SERVICE_ROLE_KEY;
  if (!url || !chave) return null;
  return createClient(url, chave);
}

export default async (req) => {
  if (req.method !== "POST") return json({ erro: "método não permitido" }, 405);
  if (!autorizado(req)) return json({ erro: "senha incorreta ou ausente" }, 401);

  let corpo;
  try {
    corpo = await req.json();
  } catch {
    return json({ erro: "corpo inválido" }, 400);
  }

  const app = corpo.app;
  const regra = REGRAS[app];
  if (!regra) return json({ erro: "seção desconhecida" }, 400);

  const sb = clienteSupabase();
  if (!sb) return json({ erro: "nuvem não configurada" }, 500);

  const { data: linha, error: erroLeitura } = await sb
    .from("painel_dados")
    .select("dados")
    .eq("id", ID_LINHA)
    .maybeSingle();
  if (erroLeitura) return json({ erro: "falha ao ler" }, 502);

  const remoto = (linha?.dados || {})[app] || null;

  if (corpo.acao === "ler") {
    return json({ remoto });
  }

  if (corpo.acao === "gravar") {
    const enviado = corpo.dados || {};
    const final = remoto ? regra.mesclar(enviado, remoto) : enviado;
    if (!remoto || regra.assinatura(final) !== regra.assinatura(remoto)) {
      const dadosCompletos = { ...(linha?.dados || {}), [app]: final };
      const { error: erroEscrita } = await sb
        .from("painel_dados")
        .upsert({ id: ID_LINHA, dados: dadosCompletos, atualizado_em: new Date().toISOString() });
      if (erroEscrita) return json({ erro: "falha ao gravar" }, 502);
    }
    return json({ remoto: final });
  }

  return json({ erro: "ação desconhecida" }, 400);
};
