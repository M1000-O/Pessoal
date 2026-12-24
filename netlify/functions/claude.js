/* Proxy da API da Anthropic. A chave fica na variável de ambiente
   ANTHROPIC_API_KEY, configurada no painel da Netlify — nunca no código.
   Só quem manda o token certo (derivado da senha do site) passa daqui:
   sem isso, qualquer um com o endereço gastaria os créditos da chave. */
import { autorizado, json } from "./_shared.js";

export default async (req) => {
  if (req.method !== "POST") return new Response("método não permitido", { status: 405 });
  if (!autorizado(req)) return json({ erro: "senha incorreta ou ausente" }, 401);

  const chave = process.env.ANTHROPIC_API_KEY;
  if (!chave) return new Response(JSON.stringify({ erro: "chave ausente" }), { status: 500 });

  let corpo;
  try {
    corpo = await req.json();
  } catch {
    return new Response(JSON.stringify({ erro: "json inválido" }), { status: 400 });
  }

  const prompt = String(corpo.prompt || "").slice(0, 6000);
  if (!prompt) return new Response(JSON.stringify({ erro: "prompt vazio" }), { status: 400 });

  const maxTokens = Math.min(Number(corpo.max_tokens) || 1000, 2000);

  try {
    const r = await fetch("https://api.anthropic.com/v1/messages", {
      method: "POST",
      headers: {
        "content-type": "application/json",
        "x-api-key": chave,
        "anthropic-version": "2023-06-01",
      },
      body: JSON.stringify({
        model: "claude-sonnet-4-6",
        max_tokens: maxTokens,
        messages: [{ role: "user", content: prompt }],
      }),
    });

    if (!r.ok) {
      const detalhe = await r.text();
      return new Response(JSON.stringify({ erro: "anthropic", status: r.status, detalhe: detalhe.slice(0, 400) }), {
        status: 502,
        headers: { "content-type": "application/json" },
      });
    }

    const d = await r.json();
    const texto = (d.content || []).filter((b) => b.type === "text").map((b) => b.text).join("\n");
    return new Response(JSON.stringify({ texto }), { headers: { "content-type": "application/json" } });
  } catch (e) {
    return new Response(JSON.stringify({ erro: "falha na chamada" }), { status: 502 });
  }
};
