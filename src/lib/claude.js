/* ------------------------------------------------------------------
 * Ponte com a API da Anthropic.
 *
 * A chave NUNCA vem para o navegador: o site chama /api/claude, que é
 * uma função sem servidor rodando na Netlify, e é lá que a chave vive.
 * Sem a função publicada, os recursos de IA se desligam sozinhos em vez
 * de quebrar a tela.
 * ------------------------------------------------------------------ */

export async function chamarClaude(prompt, maxTokens) {
  const r = await fetch("/api/claude", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ prompt, max_tokens: maxTokens || 1000 }),
  });
  if (r.status === 404) throw new Error("sem-proxy");
  if (!r.ok) throw new Error("resposta " + r.status);
  const d = await r.json();
  return (d.texto || "").trim();
}

export function extrairJSON(texto) {
  const limpo = texto.replace(/```json/gi, "").replace(/```/g, "").trim();
  const ini = limpo.indexOf("["), fim = limpo.lastIndexOf("]");
  return JSON.parse(ini >= 0 && fim > ini ? limpo.slice(ini, fim + 1) : limpo);
}
