import React, { useState, useEffect } from "react";
import { GraduationCap, Wallet, ListTodo, PanelLeftClose, PanelLeftOpen, LogOut, Cloud } from "lucide-react";
import { sair } from "./lib/nuvem.js";
import Logo from "./Logo.jsx";

/* ------------------------------------------------------------------
 * Casca — a moldura das três seções. Sidebar escura em vidro, de
 * altura total (recolhível, só ícone quando fechada), com indicador
 * ativo animado e uma cor de destaque que muda conforme a seção
 * (âmbar em Estudos, azul em Tarefas, dourado em Finanças). O
 * conteúdo é a única parte que rola e entra com uma leve transição a
 * cada troca de seção. Cada seção mantém o próprio visual interno.
 * ------------------------------------------------------------------ */

const SECOES = [
  { id: "estudo", rotulo: "Estudos", Icone: GraduationCap, acento: "#F5B342", tint: "rgba(245,179,66,0.14)" },
  { id: "tarefas", rotulo: "Tarefas", Icone: ListTodo, acento: "#5B9CFA", tint: "rgba(91,156,250,0.14)" },
  { id: "financas", rotulo: "Finanças", Icone: Wallet, acento: "#E9B45C", tint: "rgba(233,180,92,0.14)" },
];

const CSS = `
.casca {
  --bg: #0B0F17; --surf: #10161F; --surf-2: #182130; --linha: rgba(255,255,255,0.08);
  --tinta: #E8EEF7; --mudo: #93A1B5; --faint: #5C6B80;
  font-family: 'Inter', system-ui, -apple-system, sans-serif;
  background: var(--bg); color: var(--tinta);
  height: 100vh; display: flex; overflow: hidden;
}
.casca * { box-sizing: border-box; }

.casca-lateral {
  width: 232px; flex: 0 0 232px; position: relative; z-index: 2;
  background: linear-gradient(180deg, rgba(255,255,255,0.03), rgba(255,255,255,0)) , var(--surf);
  border-right: 1px solid var(--linha);
  display: flex; flex-direction: column;
  transition: width .28s cubic-bezier(.16,1,.3,1), flex-basis .28s cubic-bezier(.16,1,.3,1);
}
.casca-lateral[data-fechada="1"] { width: 74px; flex-basis: 74px; }

.casca-marca { height: 62px; flex: 0 0 62px; display: flex; align-items: center; gap: 11px; padding: 0 18px;
  border-bottom: 1px solid var(--linha); font-weight: 600; font-size: 15px; white-space: nowrap; overflow: hidden;
  font-family: 'Space Grotesk', sans-serif; letter-spacing: -.01em; }
.casca-marca-ic { width: 34px; height: 34px; border-radius: 10px; flex: 0 0 34px;
  background: radial-gradient(120% 120% at 50% 0%, rgba(31,182,182,0.14), rgba(255,255,255,0.02));
  border: 1px solid rgba(31,182,182,0.28);
  display: grid; place-items: center;
  box-shadow: 0 6px 18px -8px rgba(31,182,182,.5), inset 0 1px 0 rgba(255,255,255,.06); }
.casca-marca-txt small { display: block; font-family: 'Inter'; font-weight: 400; font-size: 10.5px; color: var(--faint); letter-spacing: .06em; text-transform: uppercase; margin-top: 2px; }

.casca-itens { flex: 1; padding: 16px 12px; display: flex; flex-direction: column; gap: 4px; overflow-y: auto; }
.casca-item { position: relative; display: flex; align-items: center; gap: 13px; padding: 11px 13px; border-radius: 11px;
  border: 0; background: none; color: var(--mudo); font: inherit; font-size: 14px; font-weight: 500;
  cursor: pointer; white-space: nowrap; overflow: hidden; text-align: left; width: 100%;
  transition: color .2s ease, background .2s ease; }
.casca-item::before { content: ""; position: absolute; left: 0; top: 50%; width: 3px; height: 0; border-radius: 0 3px 3px 0;
  background: var(--acento); transform: translateY(-50%); transition: height .28s cubic-bezier(.16,1,.3,1); }
.casca-item:hover { background: rgba(255,255,255,0.04); color: var(--tinta); }
.casca-item[data-on="1"] { background: var(--tint); color: var(--tinta); font-weight: 600; }
.casca-item[data-on="1"]::before { height: 22px; }
.casca-item[data-on="1"] svg { color: var(--acento); transform: scale(1.06); }
.casca-item svg { flex: 0 0 auto; transition: transform .2s ease, color .2s ease; }
.casca-lateral[data-fechada="1"] .casca-item { justify-content: center; padding: 11px; }
.casca-lateral[data-fechada="1"] .casca-rot,
.casca-lateral[data-fechada="1"] .casca-marca-txt,
.casca-lateral[data-fechada="1"] .casca-rodape-txt { display: none; }

.casca-alterna { flex: 0 0 40px; height: 40px; margin: 8px 12px 0; border-radius: 10px; border: 1px solid var(--linha);
  background: var(--surf-2); color: var(--mudo); display: flex; align-items: center; justify-content: center; cursor: pointer;
  transition: color .18s, border-color .18s, background .18s; }
.casca-alterna:hover { color: var(--tinta); border-color: color-mix(in srgb, var(--acento) 50%, var(--linha)); background: var(--tint); }

.casca-rodape { border-top: 1px solid var(--linha); padding: 12px; display: flex; flex-direction: column; gap: 3px; }
.casca-status { display: flex; align-items: center; gap: 9px; padding: 8px 11px; font-size: 11.5px; color: var(--faint); }
.casca-status svg { flex: 0 0 auto; color: var(--acento); }
.casca-ponto { width: 6px; height: 6px; border-radius: 50%; background: var(--acento); flex: 0 0 6px;
  box-shadow: 0 0 0 0 var(--acento); animation: casca-pulso 2.6s ease-out infinite; }
@keyframes casca-pulso { 0%{ box-shadow: 0 0 0 0 color-mix(in srgb, var(--acento) 55%, transparent);} 70%,100%{ box-shadow: 0 0 0 7px transparent;} }
.casca-rodape-item { display: flex; align-items: center; gap: 11px; padding: 10px 11px; border-radius: 10px;
  border: 0; background: none; color: var(--mudo); font: inherit; font-size: 13px; cursor: pointer;
  white-space: nowrap; overflow: hidden; width: 100%; text-align: left; transition: color .18s, background .18s; }
.casca-rodape-item:hover { background: rgba(240,120,92,0.1); color: #F0785C; }

.casca-corpo { flex: 1; min-width: 0; display: flex; flex-direction: column; height: 100vh; background: var(--bg); }
.casca-conteudo { flex: 1; min-height: 0; overflow-y: auto; }
.casca-troca { min-height: 100%; animation: casca-entra .42s cubic-bezier(.16,1,.3,1) both; }
@keyframes casca-entra { from { opacity: 0; transform: translateY(10px); } }

@media (max-width: 780px) {
  .casca { flex-direction: column; }
  .casca-lateral { width: 100% !important; flex-basis: auto !important; height: auto; border-right: 0;
    border-top: 1px solid var(--linha); order: 2; z-index: 40;
    background: rgba(11,15,23,0.9); backdrop-filter: blur(14px); -webkit-backdrop-filter: blur(14px); }
  .casca-corpo { order: 1; height: auto; flex: 1; min-height: 0; }
  .casca-marca, .casca-rodape, .casca-alterna { display: none; }
  .casca-itens { flex-direction: row; justify-content: space-around; padding: 7px 8px calc(7px + env(safe-area-inset-bottom)); gap: 2px; }
  .casca-item { flex-direction: column; gap: 5px; font-size: 10.5px; padding: 7px 4px; flex: 1; }
  .casca-item::before { left: 50%; top: 0; width: 0; height: 3px; border-radius: 0 0 3px 3px; transform: translateX(-50%); transition: width .28s cubic-bezier(.16,1,.3,1); }
  .casca-item[data-on="1"]::before { height: 3px; width: 26px; }
  .casca-rot { display: inline !important; }
}
@media (prefers-reduced-motion: reduce) {
  .casca *, .casca *::before { animation: none !important; transition-duration: .01ms !important; }
}
`;

export default function Casca({ secaoAtiva, aoTrocarSecao, children }) {
  const [fechada, setFechada] = useState(() => {
    try { return localStorage.getItem("painel:sidebar") === "1"; } catch { return false; }
  });
  useEffect(() => {
    try { localStorage.setItem("painel:sidebar", fechada ? "1" : "0"); } catch { /* modo privado */ }
  }, [fechada]);

  const secao = SECOES.find((s) => s.id === secaoAtiva) || SECOES[0];

  return (
    <div className="casca" style={{ "--acento": secao.acento, "--tint": secao.tint }}>
      <style>{CSS}</style>

      <aside className="casca-lateral" data-fechada={fechada ? "1" : "0"}>
        <div className="casca-marca">
          <span className="casca-marca-ic"><Logo size={22} /></span>
          <span className="casca-marca-txt">Painel<small>Pessoal</small></span>
        </div>

        <nav className="casca-itens">
          {SECOES.map(({ id, rotulo, Icone }) => (
            <button
              key={id}
              className="casca-item"
              data-on={secaoAtiva === id ? "1" : "0"}
              onClick={() => aoTrocarSecao(id)}
              title={rotulo}
              aria-current={secaoAtiva === id}
            >
              <Icone size={19} strokeWidth={1.9} />
              <span className="casca-rot">{rotulo}</span>
            </button>
          ))}
        </nav>

        <button className="casca-alterna" onClick={() => setFechada((v) => !v)} aria-label={fechada ? "Expandir menu" : "Recolher menu"}>
          {fechada ? <PanelLeftOpen size={16} /> : <PanelLeftClose size={16} />}
        </button>

        <div className="casca-rodape">
          <div className="casca-status">
            <Cloud size={14} />
            <span className="casca-rodape-txt">Sincronizado por senha</span>
            <span className="casca-ponto" style={{ marginLeft: "auto" }} />
          </div>
          <button className="casca-rodape-item" onClick={() => sair()}>
            <LogOut size={15} />
            <span className="casca-rodape-txt">Sair</span>
          </button>
        </div>
      </aside>

      <div className="casca-corpo">
        <div className="casca-conteudo">
          <div className="casca-troca" key={secaoAtiva}>{children}</div>
        </div>
      </div>
    </div>
  );
}
