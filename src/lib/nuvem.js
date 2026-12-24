/* ------------------------------------------------------------------
 * Camada de armazenamento — compartilhada pelas três seções do painel.
 *
 * Não existe mais conta de usuário: o site inteiro é protegido por
 * UMA senha, guardada só no servidor (variável PAINEL_SENHA na
 * Netlify). O navegador nunca fala direto com o Supabase — tudo passa
 * por duas funções (/api/entrar e /api/dados), que são as únicas que
 * conhecem a chave de verdade do banco.
 *
 * O local é a fonte imediata: nada trava esperando a rede. O remoto
 * entra por fusão sempre que a senha e a rede permitem.
 * ------------------------------------------------------------------ */

const CHAVE_TOKEN = "painel:token";

export function estaAutenticado() {
  try { return !!localStorage.getItem(CHAVE_TOKEN); } catch { return false; }
}

export async function entrarComSenha(senha) {
  const r = await fetch("/api/entrar", {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ senha }),
  });
  if (r.status === 404) throw new Error("sem-proxy");
  const d = await r.json();
  if (!d.ok) return false;
  try { localStorage.setItem(CHAVE_TOKEN, d.token); } catch { /* modo privado: entra só nesta aba */ }
  return true;
}

export function sair() {
  try { localStorage.removeItem(CHAVE_TOKEN); } catch { /* nada a fazer */ }
  window.location.reload();
}

export function tokenAtual() {
  try { return localStorage.getItem(CHAVE_TOKEN); } catch { return null; }
}

/* Situação real da última conversa com o servidor, por seção — para
   cada app não anunciar "sincronizado" quando os dados nunca saíram
   do aparelho. */
const ultimoDestino = { estudo: "pendente", tarefas: "pendente", financas: "pendente" };
export function destinoAtual(chaveApp) { return ultimoDestino[chaveApp] || "local"; }

/* ---------------- local ---------------- */

function lerLocal(chave) {
  try {
    const bruto = localStorage.getItem(chave);
    return bruto ? JSON.parse(bruto) : null;
  } catch {
    return null;
  }
}

function gravarLocal(chave, obj) {
  try {
    localStorage.setItem(chave, JSON.stringify(obj));
    return true;
  } catch {
    return false; /* cota estourada ou modo privado: seguimos só com a memória */
  }
}

/* ---------------- remoto (via função da Netlify) ---------------- */

async function chamarDados(app, acao, dados) {
  const token = tokenAtual();
  if (!token) return { semNuvem: true };
  const r = await fetch("/api/dados", {
    method: "POST",
    headers: { "content-type": "application/json", "x-chave": token },
    body: JSON.stringify({ app, acao, dados }),
  });
  if (r.status === 404) return { semNuvem: true }; /* função não publicada ainda */
  if (r.status === 401) { sair(); return { semNuvem: true }; } /* senha mudou ou expirou */
  if (!r.ok) throw new Error("falha na nuvem");
  return await r.json();
}

/* ---------------- interface usada pelas seções ---------------- */

/** Devolve a fusão do que existe localmente com o que existe na nuvem, só para a fatia `chaveApp`. */
export async function ler(chaveLocal, chaveApp, mesclar) {
  const local = lerLocal(chaveLocal);
  try {
    const r = await chamarDados(chaveApp, "ler");
    if (r.semNuvem) { ultimoDestino[chaveApp] = "local"; return local; }
    ultimoDestino[chaveApp] = "nuvem";
    if (!r.remoto) return local;
    if (!local) return r.remoto;
    return mesclar(local, r.remoto);
  } catch {
    ultimoDestino[chaveApp] = "pendente";
    return local; /* offline: o local basta para trabalhar */
  }
}

/** Grava a fatia `chaveApp`. O local nunca falha silenciosamente: o trabalho fica salvo mesmo sem rede. */
export async function gravar(chaveLocal, chaveApp, estado, mesclar, assinatura) {
  const local = gravarLocal(chaveLocal, estado);
  try {
    const r = await chamarDados(chaveApp, "gravar", estado);
    if (r.semNuvem) { ultimoDestino[chaveApp] = "local"; return { local, destino: "local" }; }
    ultimoDestino[chaveApp] = "nuvem";
    return { local, destino: "nuvem", juntos: r.remoto };
  } catch {
    ultimoDestino[chaveApp] = "pendente";
    return { local, destino: "pendente" };
  }
}
