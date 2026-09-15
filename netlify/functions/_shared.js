/* ------------------------------------------------------------------
 * Compartilhado pelas funções do servidor. Nunca importado pelo
 * navegador — vive só aqui, dentro de netlify/functions.
 * ------------------------------------------------------------------ */
import crypto from "node:crypto";

/** Token derivado da senha: sempre o mesmo para a mesma senha, nunca
 *  guarda a senha em texto — nem em memória do lado do cliente. */
export function tokenDaSenha(senha) {
  return crypto.createHash("sha256").update(String(senha || "") + ":painel-pessoal").digest("hex");
}

/** Confere o cabeçalho x-chave da requisição contra a senha do servidor. */
export function autorizado(req) {
  const senha = process.env.PAINEL_SENHA;
  if (!senha) return false; // sem senha configurada, ninguém entra — nunca abre sozinho
  const chave = req.headers.get ? req.headers.get("x-chave") : req.headers["x-chave"];
  return chave && chave === tokenDaSenha(senha);
}

export function json(corpo, status) {
  return new Response(JSON.stringify(corpo), {
    status: status || 200,
    headers: { "content-type": "application/json" },
  });
}
