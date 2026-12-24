/* ------------------------------------------------------------------
 * Ponte com a API da Anthropic.
 *
 * A chave NUNCA vem para o navegador: o site chama /api/claude, que é
 * uma função sem servidor rodando na Netlify, e é lá que a chave vive.
 * Sem a função publicada, os recursos de IA se desligam sozinhos em vez
 * de quebrar a tela. A função exige a mesma senha do resto do site.
 * ------------------------------------------------------------------ */
import { tokenAtual, sair } from "./nuvem.js";

export async function chamarClaude(prompt, maxTokens) {
  const token = tokenAtual();
  /* modo privado não guarda o token: pedir assim daria 401, e o sair() ali
     embaixo recarregaria a página, perdendo o que só existe na memória */
  if (!token) throw new Error("sem-token");
  const r = await fetch("/api/claude", {
    method: "POST",
    headers: { "Content-Type": "application/json", "x-chave": token },
    body: JSON.stringify({ prompt, max_tokens: maxTokens || 1000 }),
  });
  if (r.status === 404) throw new Error("sem-proxy");
  if (r.status === 401) sair(); /* senha mudou: volta para a tela de senha */
  if (!r.ok) throw new Error("resposta " + r.status);
  const d = await r.json();
  return (d.texto || "").trim();
}

export function extrairJSON(texto) {
  const limpo = texto.replace(/```json/gi, "").replace(/```/g, "").trim();
  const ini = limpo.indexOf("["), fim = limpo.lastIndexOf("]");
  return JSON.parse(ini >= 0 && fim > ini ? limpo.slice(ini, fim + 1) : limpo);
}
