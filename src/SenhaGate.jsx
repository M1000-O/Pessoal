import React, { useState } from "react";
import { Lock, Loader2, Eye, EyeOff, ArrowRight } from "lucide-react";
import Logo from "./Logo.jsx";
import Casca from "./Casca.jsx";
import Estudo from "./paginas/Estudo.jsx";
import Tarefas from "./paginas/Tarefas.jsx";
import Financas from "./paginas/Financas.jsx";
import { estaAutenticado, entrarComSenha } from "./lib/nuvem.js";

/* ------------------------------------------------------------------
 * Porta de entrada: uma senha só, guardada só no servidor. Sem conta,
 * sem e-mail, sem link — digita a senha uma vez por aparelho e o
 * navegador lembra (localStorage) até você limpar os dados do site.
 * ------------------------------------------------------------------ */

const ESTILO = `
.pg {
  --bg: #0B0F17; --surf: #131A26; --linha: rgba(255,255,255,0.09);
  --tinta: #E8EEF7; --mudo: #93A1B5; --teal: #22C7C7; --amar: #F5B342; --verd: #57C98C;
  --coral: #F0785C;
  position: fixed; inset: 0; overflow: hidden;
  display: flex; align-items: center; justify-content: center; padding: 24px;
  background: var(--bg); color: var(--tinta);
  font-family: 'Inter', system-ui, -apple-system, sans-serif;
}
.pg * { box-sizing: border-box; }

/* aurora de fundo */
.pg-aurora { position: absolute; inset: -20%; pointer-events: none; filter: blur(70px); opacity: .55; }
.pg-blob { position: absolute; border-radius: 50%; mix-blend-mode: screen; }
.pg-b1 { width: 46vmax; height: 46vmax; left: -6vmax; top: -10vmax; background: radial-gradient(circle, rgba(34,199,199,.45), transparent 62%); animation: pg-flu1 20s ease-in-out infinite; }
.pg-b2 { width: 40vmax; height: 40vmax; right: -8vmax; top: 10vmax; background: radial-gradient(circle, rgba(245,179,66,.34), transparent 62%); animation: pg-flu2 24s ease-in-out infinite; }
.pg-b3 { width: 38vmax; height: 38vmax; left: 20vmax; bottom: -14vmax; background: radial-gradient(circle, rgba(87,201,140,.30), transparent 62%); animation: pg-flu3 27s ease-in-out infinite; }
@keyframes pg-flu1 { 0%,100%{transform:translate(0,0) scale(1)} 50%{transform:translate(6vmax,4vmax) scale(1.12)} }
@keyframes pg-flu2 { 0%,100%{transform:translate(0,0) scale(1)} 50%{transform:translate(-5vmax,6vmax) scale(1.1)} }
@keyframes pg-flu3 { 0%,100%{transform:translate(0,0) scale(1)} 50%{transform:translate(4vmax,-5vmax) scale(1.14)} }
/* grade sutil */
.pg-grade { position: absolute; inset: 0; pointer-events: none; opacity: .4;
  background-image: linear-gradient(rgba(255,255,255,.03) 1px, transparent 1px),
                    linear-gradient(90deg, rgba(255,255,255,.03) 1px, transparent 1px);
  background-size: 46px 46px;
  mask-image: radial-gradient(70% 60% at 50% 42%, #000, transparent 100%);
  -webkit-mask-image: radial-gradient(70% 60% at 50% 42%, #000, transparent 100%);
}

.pg-caixa {
  position: relative; z-index: 2; width: 100%; max-width: 372px;
  background: linear-gradient(180deg, rgba(255,255,255,0.05), rgba(255,255,255,0.02));
  border: 1px solid var(--linha); border-radius: 22px;
  padding: 30px 28px 28px;
  box-shadow: 0 30px 70px -30px rgba(0,0,0,0.8), inset 0 1px 0 rgba(255,255,255,0.06);
  backdrop-filter: blur(14px); -webkit-backdrop-filter: blur(14px);
  animation: pg-sobe .6s cubic-bezier(.16,1,.3,1) both;
}
@keyframes pg-sobe { from { opacity: 0; transform: translateY(18px) scale(.98); } }
.pg-caixa > * { animation: pg-fade .5s cubic-bezier(.16,1,.3,1) both; }
.pg-caixa > *:nth-child(1) { animation-delay: .06s; }
.pg-caixa > *:nth-child(2) { animation-delay: .13s; }
.pg-caixa > *:nth-child(3) { animation-delay: .2s; }
.pg-caixa > *:nth-child(4) { animation-delay: .27s; }
.pg-caixa > *:nth-child(5) { animation-delay: .34s; }
@keyframes pg-fade { from { opacity: 0; transform: translateY(8px); } }

.pg-marca { display: flex; align-items: center; gap: 13px; margin-bottom: 26px; }
.pg-marca-ic {
  width: 52px; height: 52px; border-radius: 15px; flex: 0 0 52px;
  background: radial-gradient(120% 120% at 50% 0%, rgba(34,199,199,0.18), rgba(255,255,255,0.02));
  border: 1px solid rgba(34,199,199,0.32);
  display: grid; place-items: center;
  box-shadow: 0 10px 26px -10px rgba(34,199,199,.55), inset 0 1px 0 rgba(255,255,255,.08);
  position: relative; overflow: hidden;
}
.pg-marca-ic svg { filter: drop-shadow(0 0 6px rgba(34,199,199,0.5)); animation: pg-pulsa 4s ease-in-out infinite; }
@keyframes pg-pulsa { 0%,100%{ filter: drop-shadow(0 0 5px rgba(34,199,199,0.35)); } 50%{ filter: drop-shadow(0 0 11px rgba(34,199,199,0.75)); } }
.pg-marca-txt { font-family: 'Space Grotesk', sans-serif; font-weight: 600; font-size: 16px; letter-spacing: -.01em; }
.pg-marca-txt small { display: block; font-family: 'Inter', sans-serif; font-weight: 400; font-size: 11px; color: var(--mudo); letter-spacing: .02em; margin-top: 1px; }

.pg-t { font-family: 'Space Grotesk', sans-serif; font-size: 21px; line-height: 1.25; font-weight: 600; margin: 0 0 4px; letter-spacing: -.01em; }
.pg-d { font-size: 13px; color: var(--mudo); margin: 0 0 22px; line-height: 1.5; }

.pg-campo { position: relative; display: flex; align-items: center; }
.pg-campo-ic { position: absolute; left: 14px; color: var(--mudo); pointer-events: none; display: flex; }
.pg-input {
  width: 100%; background: rgba(0,0,0,.28); border: 1px solid var(--linha); border-radius: 12px;
  padding: 14px 44px 14px 42px; color: var(--tinta); font: inherit; font-size: 15px;
  letter-spacing: .06em; outline: none; transition: border-color .2s, box-shadow .2s, background .2s;
}
.pg-input::placeholder { color: #5C6B80; letter-spacing: normal; }
.pg-input:focus { border-color: var(--teal); background: rgba(34,199,199,.07); box-shadow: 0 0 0 4px rgba(34,199,199,.16); }
.pg-olho { position: absolute; right: 8px; background: none; border: 0; color: var(--mudo); cursor: pointer;
  padding: 8px; border-radius: 8px; display: flex; transition: color .16s, background .16s; }
.pg-olho:hover { color: var(--tinta); background: rgba(255,255,255,.06); }

.pg-btn {
  width: 100%; margin-top: 14px; padding: 14px; border-radius: 12px; border: 0;
  background: linear-gradient(135deg, #2AD3D3, #159C9C); color: #04201F;
  font: inherit; font-size: 14.5px; font-weight: 700; cursor: pointer;
  display: flex; align-items: center; justify-content: center; gap: 9px;
  box-shadow: 0 12px 26px -12px rgba(34,199,199,.8); transition: transform .14s, box-shadow .2s, filter .2s;
}
.pg-btn:hover:not(:disabled) { transform: translateY(-1px); filter: brightness(1.06); box-shadow: 0 16px 32px -12px rgba(34,199,199,.9); }
.pg-btn:active:not(:disabled) { transform: translateY(0) scale(.99); }
.pg-btn:disabled { opacity: .55; cursor: not-allowed; }
.pg-btn .seta { transition: transform .18s; }
.pg-btn:hover:not(:disabled) .seta { transform: translateX(3px); }

.pg-erro {
  margin-top: 14px; font-size: 12.5px; color: #FF9E86; line-height: 1.5;
  background: rgba(240,120,92,.1); border: 1px solid rgba(240,120,92,.28);
  padding: 10px 12px; border-radius: 10px; animation: pg-treme .4s ease;
}
@keyframes pg-treme { 10%,90%{transform:translateX(-1px)} 20%,80%{transform:translateX(2px)} 30%,50%,70%{transform:translateX(-4px)} 40%,60%{transform:translateX(4px)} }

.pg-rodape { margin-top: 22px; text-align: center; font-size: 11px; color: #5C6B80; letter-spacing: .02em; }
.pg-gira { animation: pg-rot 1s linear infinite; }
@keyframes pg-rot { to { transform: rotate(360deg); } }

@media (prefers-reduced-motion: reduce) {
  .pg *, .pg *::before, .pg *::after { animation-duration: .01ms !important; animation-iteration-count: 1 !important; transition-duration: .01ms !important; }
}
`;

export default function SenhaGate() {
  const [autenticado, setAutenticado] = useState(() => estaAutenticado());
  const [secaoAtiva, setSecaoAtiva] = useState(() => {
    try { return localStorage.getItem("painel:secao") || "estudo"; } catch { return "estudo"; }
  });
  const [senha, setSenha] = useState("");
  const [ver, setVer] = useState(false);
  const [enviando, setEnviando] = useState(false);
  const [erro, setErro] = useState("");

  const trocarSecao = (id) => {
    setSecaoAtiva(id);
    try { localStorage.setItem("painel:secao", id); } catch { /* modo privado */ }
  };

  const entrar = async () => {
    if (!senha || enviando) return;
    setEnviando(true);
    setErro("");
    try {
      const ok = await entrarComSenha(senha);
      if (ok) setAutenticado(true);
      else setErro("Senha incorreta. Tente de novo.");
    } catch (e) {
      setErro(e?.message === "sem-proxy"
        ? "O servidor de senha ainda não foi publicado. Sem ele, não dá para entrar."
        : "Não deu para verificar agora. Tente de novo em instantes.");
    } finally {
      setEnviando(false);
      setSenha("");
    }
  };

  if (autenticado) {
    return (
      <Casca secaoAtiva={secaoAtiva} aoTrocarSecao={trocarSecao}>
        {secaoAtiva === "estudo" ? <Estudo /> : secaoAtiva === "tarefas" ? <Tarefas /> : <Financas />}
      </Casca>
    );
  }

  return (
    <div className="pg">
      <style>{ESTILO}</style>
      <div className="pg-aurora">
        <span className="pg-blob pg-b1" /><span className="pg-blob pg-b2" /><span className="pg-blob pg-b3" />
      </div>
      <div className="pg-grade" />

      <div className="pg-caixa">
        <div className="pg-marca">
          <span className="pg-marca-ic"><Logo size={30} /></span>
          <span className="pg-marca-txt">Painel Pessoal<small>estudos · tarefas · finanças</small></span>
        </div>

        <h1 className="pg-t">Bem-vindo de volta</h1>
        <p className="pg-d">Digite a senha do painel para entrar. Ela fica lembrada só neste aparelho.</p>

        <div className="pg-campo">
          <span className="pg-campo-ic"><Lock size={16} /></span>
          <input
            className="pg-input" type={ver ? "text" : "password"} autoFocus autoComplete="current-password"
            placeholder="Senha" value={senha}
            onChange={(e) => setSenha(e.target.value)}
            onKeyDown={(e) => { if (e.key === "Enter") entrar(); }}
          />
          <button type="button" className="pg-olho" onClick={() => setVer((v) => !v)}
            aria-label={ver ? "Ocultar senha" : "Mostrar senha"} tabIndex={-1}>
            {ver ? <EyeOff size={16} /> : <Eye size={16} />}
          </button>
        </div>

        <button className="pg-btn" onClick={entrar} disabled={enviando || !senha}>
          {enviando ? <Loader2 size={16} className="pg-gira" /> : <Lock size={16} />}
          {enviando ? "verificando…" : "Entrar"}
          {!enviando && <ArrowRight size={16} className="seta" />}
        </button>

        {erro && <div className="pg-erro">{erro}</div>}

        <div className="pg-rodape">protegido por senha · sincronizado na nuvem</div>
      </div>
    </div>
  );
}
