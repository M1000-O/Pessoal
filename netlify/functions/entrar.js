/* Verifica a senha do site. Nunca guarda sessão nenhuma — devolve um
   token derivado da própria senha, sempre igual pra mesma senha, que
   o navegador guarda e reenvia em toda leitura/gravação de dados. */
import { tokenDaSenha, json } from "./_shared.js";

export default async (req) => {
  if (req.method !== "POST") return json({ erro: "método não permitido" }, 405);

  const senhaServidor = process.env.PAINEL_SENHA;
  if (!senhaServidor) return json({ erro: "senha não configurada no servidor" }, 500);

  let corpo;
  try {
    corpo = await req.json();
  } catch {
    return json({ erro: "corpo inválido" }, 400);
  }

  const senha = String(corpo.senha || "");
  if (senha !== senhaServidor) {
    // pequeno atraso para dificultar tentativa por força bruta
    await new Promise((r) => setTimeout(r, 400));
    return json({ ok: false }, 401);
  }

  return json({ ok: true, token: tokenDaSenha(senha) });
};
