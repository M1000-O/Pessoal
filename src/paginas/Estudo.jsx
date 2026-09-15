import React, { useState, useEffect, useRef, useMemo, useCallback } from "react";
import { ler as lerArmazenado, gravar as gravarArmazenado, destinoAtual } from "../lib/nuvem.js";
import { mesclarEstudo, assinaturaEstudo, xpDe, DIA_MS } from "../lib/fusaoEstudo.js";
import { chamarClaude, extrairJSON } from "../lib/claude.js";
import {
  Play, Pause, RotateCcw, SkipForward, Maximize2, X, Plus, Trash2, Check,
  Settings, BarChart3, Award, ListTodo, History, Timer as TimerIcon,
  Download, Upload, Volume2, VolumeX, Flame, Target, BookOpen, Pencil,
  Layers, Sparkles, RefreshCw, Loader2
} from "lucide-react";

/* ------------------------------------------------------------------ *
 *  TEMPO QUADRO — controle de estudos
 *  Painel de foco inspirado em quadro-verde de sala de aula.
 * ------------------------------------------------------------------ */

const CSS = `
.tq * { box-sizing: border-box; }
.tq {
  --quadro: #0B0F17;
  --quadro-2: #131A26;
  --painel: rgba(255,255,255,0.035);
  --linha: rgba(255,255,255,0.09);
  --giz: #E8EEF7;
  --giz-2: rgba(232,238,247,0.64);
  --giz-3: rgba(232,238,247,0.36);
  --ocre: #F5B342;
  --coral: #F0785C;
  --menta: #57C98C;
  --raio: 11px;
  --ease: cubic-bezier(.16,1,.3,1);
  --display: 'Space Grotesk', system-ui, sans-serif;
  --corpo: 'Inter', system-ui, -apple-system, sans-serif;
  --mono: 'JetBrains Mono', ui-monospace, 'SF Mono', Menlo, monospace;

  font-family: var(--corpo);
  color: var(--giz);
  background: var(--quadro);
  min-height: 100vh;
  position: relative;
  -webkit-font-smoothing: antialiased;
}
.tq[data-tema="papel"] {
  --quadro: #EDE5D4;
  --quadro-2: #E3D9C4;
  --painel: rgba(35,32,27,0.04);
  --linha: rgba(35,32,27,0.18);
  --giz: #23201B;
  --giz-2: rgba(35,32,27,0.66);
  --giz-3: rgba(35,32,27,0.36);
  --ocre: #A96A16;
  --coral: #C2472C;
  --menta: #2E7D5B;
}

.tq::before {
  content: "";
  position: fixed; inset: 0; pointer-events: none; z-index: 0;
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='240' height='240'%3E%3Cfilter id='n'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='0.85' numOctaves='3'/%3E%3C/filter%3E%3Crect width='240' height='240' filter='url(%23n)' opacity='0.5'/%3E%3C/svg%3E");
  opacity: .07; mix-blend-mode: overlay;
}
.tq::after {
  content: "";
  position: fixed; inset: 0; pointer-events: none; z-index: 0;
  background: radial-gradient(90% 60% at 50% -8%, rgba(245,179,66,.09), transparent 62%),
              radial-gradient(70% 50% at 100% 8%, rgba(87,201,140,.05), transparent 60%),
              radial-gradient(90% 70% at 50% 112%, rgba(0,0,0,.35), transparent 60%);
}
.tq[data-tema="papel"]::after {
  background: radial-gradient(120% 90% at 50% 0%, rgba(255,255,255,.5), transparent 60%),
              radial-gradient(90% 70% at 50% 110%, rgba(120,90,40,.12), transparent 60%);
}

.tq-shell { position: relative; z-index: 1; display: flex; min-height: 100vh; }

/* ---------- barra lateral ---------- */
.tq-rail {
  width: 84px; flex: 0 0 84px; border-right: 1px solid var(--linha);
  padding: 22px 0 18px; display: flex; flex-direction: column; align-items: center; gap: 4px;
  position: sticky; top: 0; height: 100vh;
}
.tq-marca {
  font-family: var(--display); font-size: 11px; letter-spacing: .18em;
  writing-mode: vertical-rl; transform: rotate(180deg);
  color: var(--giz-3); margin-top: auto; padding-bottom: 6px;
}
.tq-logo {
  width: 40px; height: 40px; border: 1px solid var(--linha); border-radius: 50%;
  display: grid; place-items: center; margin-bottom: 18px; color: var(--ocre);
}
.tq-nav-btn {
  width: 60px; padding: 10px 0 8px; background: none; border: 0; cursor: pointer;
  color: var(--giz-3); display: flex; flex-direction: column; align-items: center; gap: 5px;
  font-family: var(--corpo); font-size: 9.5px; letter-spacing: .09em; text-transform: uppercase;
  border-radius: var(--raio); transition: color .18s ease, background .18s ease;
}
.tq-nav-btn:hover { color: var(--giz-2); background: var(--painel); }
.tq-nav-btn[data-on="1"] { color: var(--giz); background: var(--painel); }
.tq-nav-btn[data-on="1"] svg { color: var(--ocre); }

/* ---------- área principal ---------- */
.tq-main { flex: 1; min-width: 0; padding: 34px 40px 90px; max-width: 1180px; }
.tq-topo { display: flex; align-items: flex-end; justify-content: space-between; gap: 20px; margin-bottom: 30px; flex-wrap: wrap; }
.tq-titulo { font-family: var(--display); font-size: 30px; line-height: 1; letter-spacing: -.01em; }
.tq-sub { color: var(--giz-3); font-size: 12.5px; margin-top: 8px; letter-spacing: .02em; }
.tq-eyebrow {
  font-family: var(--mono); font-size: 10px; letter-spacing: .22em; text-transform: uppercase;
  color: var(--ocre); margin-bottom: 10px;
}

/* ---------- blocos ---------- */
.tq-card {
  border: 1px solid var(--linha); border-radius: var(--raio);
  background: var(--painel); padding: 18px 20px;
}
.tq-card-h {
  font-family: var(--mono); font-size: 10px; letter-spacing: .18em; text-transform: uppercase;
  color: var(--giz-3); margin-bottom: 14px; display: flex; align-items: center; justify-content: space-between; gap: 10px;
}
.tq-grid { display: grid; gap: 16px; }
.tq-g2 { grid-template-columns: repeat(2, minmax(0,1fr)); }
.tq-g3 { grid-template-columns: repeat(3, minmax(0,1fr)); }
.tq-g4 { grid-template-columns: repeat(4, minmax(0,1fr)); }

.tq-num { font-family: var(--mono); font-weight: 700; font-size: 26px; font-variant-numeric: tabular-nums; letter-spacing: -.02em; }
.tq-num-lbl { font-size: 10.5px; letter-spacing: .13em; text-transform: uppercase; color: var(--giz-3); margin-top: 6px; }

/* ---------- foco ---------- */
.tq-foco { display: grid; grid-template-columns: minmax(0,1fr) 320px; gap: 30px; align-items: start; }
.tq-palco { display: flex; flex-direction: column; align-items: center; gap: 22px; padding-top: 6px; }
.tq-mostrador { position: relative; width: 100%; max-width: 380px; aspect-ratio: 1; }
.tq-mostrador svg { width: 100%; height: 100%; display: block; }
.tq-centro {
  position: absolute; inset: 0; display: flex; flex-direction: column;
  align-items: center; justify-content: center; gap: 6px; pointer-events: none;
}
.tq-digitos {
  font-family: var(--mono); font-weight: 300; font-size: clamp(46px, 9vw, 72px);
  font-variant-numeric: tabular-nums; letter-spacing: -.045em; line-height: 1;
}
.tq-fase {
  font-family: var(--mono); font-size: 10.5px; letter-spacing: .3em; text-transform: uppercase; color: var(--giz-3);
}
.tq-materia-atual { font-size: 12.5px; color: var(--giz-2); letter-spacing: .04em; }

.tq-ctrl { display: flex; align-items: center; gap: 12px; }
.tq-btn {
  font-family: var(--corpo); font-size: 12px; letter-spacing: .1em; text-transform: uppercase;
  border: 1px solid var(--linha); background: transparent; color: var(--giz-2);
  padding: 11px 16px; border-radius: var(--raio); cursor: pointer; display: inline-flex;
  align-items: center; gap: 8px; transition: all .16s ease;
}
.tq-btn:hover { color: var(--giz); border-color: var(--giz-3); background: var(--painel); }
.tq-btn:disabled { opacity: .35; cursor: not-allowed; }
.tq-btn-icone { padding: 11px; }
.tq-btn-forte {
  background: var(--ocre); border-color: var(--ocre); color: #0B0F17; font-weight: 600;
  padding: 14px 30px; font-size: 13px;
}
.tq-btn-forte:hover { background: var(--ocre); color: #0B0F17; filter: brightness(1.08); border-color: var(--ocre); }
.tq[data-tema="papel"] .tq-btn-forte { color: #FBF7EC; }
.tq-btn-perigo:hover { color: var(--coral); border-color: var(--coral); }
.tq-btn-mini { padding: 7px 11px; font-size: 10.5px; }

.tq-modos { display: inline-flex; border: 1px solid var(--linha); border-radius: var(--raio); overflow: hidden; }
.tq-modos button {
  background: none; border: 0; color: var(--giz-3); cursor: pointer; padding: 8px 15px;
  font-family: var(--mono); font-size: 10px; letter-spacing: .16em; text-transform: uppercase;
}
.tq-modos button[data-on="1"] { background: var(--painel); color: var(--giz); }

/* ---------- risquinhos ---------- */
.tq-risco { display: flex; flex-wrap: wrap; gap: 14px; align-items: flex-end; min-height: 34px; }
.tq-risco-vazio { font-size: 12px; color: var(--giz-3); font-style: italic; }

/* ---------- listas ---------- */
.tq-linha-item {
  display: flex; align-items: center; gap: 12px; padding: 11px 0;
  border-bottom: 1px dashed var(--linha);
}
.tq-linha-item:last-child { border-bottom: 0; }
.tq-pino { width: 9px; height: 9px; border-radius: 50%; flex: 0 0 9px; }
.tq-item-nome { flex: 1; min-width: 0; font-size: 13.5px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.tq-item-meta { font-family: var(--mono); font-size: 11px; color: var(--giz-3); font-variant-numeric: tabular-nums; }
.tq-feito .tq-item-nome { color: var(--giz-3); text-decoration: line-through; }

.tq-check {
  width: 18px; height: 18px; border: 1px solid var(--giz-3); border-radius: 3px;
  display: grid; place-items: center; cursor: pointer; background: none; color: var(--menta); flex: 0 0 18px;
}
.tq-x { background: none; border: 0; color: var(--giz-3); cursor: pointer; padding: 4px; display: grid; place-items: center; }
.tq-x:hover { color: var(--coral); }

/* ---------- campos ---------- */
.tq-campo {
  width: 100%; background: transparent; border: 1px solid var(--linha); border-radius: var(--raio);
  padding: 10px 12px; color: var(--giz); font-family: var(--corpo); font-size: 13px; outline: none;
}
.tq-campo:focus-visible { border-color: var(--ocre); }
.tq-campo::placeholder { color: var(--giz-3); }
select.tq-campo { cursor: pointer; }
select.tq-campo option { background: #131A26; color: #E8EEF7; }
.tq[data-tema="papel"] select.tq-campo option { background: #EDE5D4; color: #23201B; }
.tq-rotulo { display: block; font-family: var(--mono); font-size: 9.5px; letter-spacing: .16em; text-transform: uppercase; color: var(--giz-3); margin-bottom: 7px; }
.tq-linha-campo { display: flex; gap: 10px; align-items: center; }

.tq-stepper { display: flex; align-items: center; border: 1px solid var(--linha); border-radius: var(--raio); overflow: hidden; }
.tq-stepper button { background: none; border: 0; color: var(--giz-2); width: 34px; height: 38px; cursor: pointer; font-size: 16px; font-family: var(--mono); }
.tq-stepper button:hover { background: var(--painel); color: var(--giz); }
.tq-stepper span { min-width: 72px; text-align: center; font-family: var(--mono); font-size: 15px; font-variant-numeric: tabular-nums; }

.tq-switch { display: flex; align-items: center; justify-content: space-between; gap: 14px; padding: 11px 0; border-bottom: 1px dashed var(--linha); }
.tq-switch:last-child { border-bottom: 0; }
.tq-switch-txt { font-size: 13px; }
.tq-switch-sub { font-size: 11px; color: var(--giz-3); margin-top: 3px; }
.tq-toggle { width: 44px; height: 24px; border-radius: 12px; border: 1px solid var(--linha); background: transparent; cursor: pointer; position: relative; flex: 0 0 44px; transition: background .18s ease; }
.tq-toggle i { position: absolute; top: 2px; left: 2px; width: 18px; height: 18px; border-radius: 50%; background: var(--giz-3); transition: all .18s ease; }
.tq-toggle[data-on="1"] { background: var(--ocre); border-color: var(--ocre); }
.tq-toggle[data-on="1"] i { left: 22px; background: #0B0F17; }

/* ---------- barras / mapas ---------- */
.tq-barras { display: flex; align-items: flex-end; gap: 6px; height: 150px; }
.tq-barra-col { flex: 1; display: flex; flex-direction: column; align-items: center; gap: 8px; height: 100%; justify-content: flex-end; }
.tq-barra {
  width: 100%; background: var(--giz-3); border-radius: 2px 2px 0 0; min-height: 2px;
  transition: height .4s cubic-bezier(.2,.8,.2,1);
}
.tq-barra[data-hoje="1"] { background: var(--ocre); }
.tq-barra-lbl { font-family: var(--mono); font-size: 9px; color: var(--giz-3); }

.tq-mapa { display: flex; gap: 3px; overflow-x: auto; padding-bottom: 4px; }
.tq-mapa-col { display: flex; flex-direction: column; gap: 3px; }
.tq-cel { width: 13px; height: 13px; border-radius: 2px; background: rgba(242,239,228,.07); }
.tq[data-tema="papel"] .tq-cel { background: rgba(35,32,27,.07); }

.tq-legenda { display: flex; align-items: center; gap: 7px; font-family: var(--mono); font-size: 9.5px; color: var(--giz-3); margin-top: 12px; }

/* ---------- conquistas ---------- */
.tq-medalha { border: 1px solid var(--linha); border-radius: var(--raio); padding: 16px; display: flex; gap: 13px; align-items: flex-start; opacity: .42; }
.tq-medalha[data-on="1"] { opacity: 1; border-color: var(--giz-3); background: var(--painel); }
.tq-medalha-ic { width: 34px; height: 34px; border-radius: 50%; border: 1px solid var(--linha); display: grid; place-items: center; font-size: 15px; flex: 0 0 34px; }
.tq-medalha[data-on="1"] .tq-medalha-ic { border-color: var(--ocre); color: var(--ocre); }
.tq-medalha-t { font-size: 13px; font-weight: 600; }
.tq-medalha-d { font-size: 11.5px; color: var(--giz-3); margin-top: 4px; line-height: 1.45; }

/* ---------- progresso ---------- */
.tq-trilho { height: 5px; background: var(--painel); border-radius: 3px; overflow: hidden; border: 1px solid var(--linha); }
.tq-preench { height: 100%; background: var(--ocre); transition: width .5s cubic-bezier(.2,.8,.2,1); }

/* ---------- avisos ---------- */
.tq-avisos { position: fixed; bottom: 22px; right: 22px; z-index: 90; display: flex; flex-direction: column; gap: 9px; align-items: flex-end; }
.tq-aviso {
  background: var(--quadro-2); border: 1px solid var(--ocre); color: var(--giz);
  padding: 12px 16px; border-radius: var(--raio); font-size: 12.5px; max-width: 300px;
  box-shadow: 0 12px 30px rgba(0,0,0,.35); animation: tq-entra .28s ease;
}
.tq[data-tema="papel"] .tq-aviso { box-shadow: 0 12px 30px rgba(80,60,20,.18); }
@keyframes tq-entra { from { opacity: 0; transform: translateY(8px); } to { opacity: 1; transform: none; } }

/* ---------- modo foco ---------- */
.tq-imersao {
  position: fixed; inset: 0; z-index: 80; background: var(--quadro);
  display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 30px;
}
.tq-imersao .tq-mostrador { max-width: min(62vh, 460px); }

.tq-nav-ic { position: relative; display: grid; place-items: center; }
.tq-selo {
  position: absolute; top: -7px; right: -11px; background: var(--coral); color: #0B0F17;
  font-family: var(--mono); font-size: 8.5px; font-weight: 700; font-style: normal;
  padding: 1px 4px; border-radius: 8px; line-height: 1.4;
}
.tq[data-tema="papel"] .tq-selo { color: #FBF7EC; }
.tq-cartao {
  border: 1px solid var(--linha); border-radius: var(--raio); padding: 30px 24px; min-height: 210px;
  display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 16px; text-align: center;
  background: var(--painel);
}
.tq-cartao-frente { font-size: 19px; line-height: 1.45; max-width: 46ch; }
.tq-cartao-verso { font-size: 14.5px; color: var(--giz-2); line-height: 1.6; max-width: 54ch; border-top: 1px dashed var(--linha); padding-top: 18px; }
.tq-notas { display: flex; gap: 8px; flex-wrap: wrap; justify-content: center; }
.tq-coach { font-size: 13.5px; line-height: 1.65; color: var(--giz-2); white-space: pre-wrap; }
.tq-girar { animation: tq-gira 1s linear infinite; }
@keyframes tq-gira { to { transform: rotate(360deg); } }
.tq-vazio { text-align: center; padding: 40px 20px; color: var(--giz-3); font-size: 13px; }
.tq-vazio strong { display: block; color: var(--giz-2); font-size: 14px; margin-bottom: 6px; font-weight: 600; }

.tq-rodape { margin-top: 44px; padding-top: 18px; border-top: 1px solid var(--linha); font-family: var(--mono); font-size: 10px; letter-spacing: .14em; color: var(--giz-3); text-transform: uppercase; display: flex; justify-content: space-between; gap: 16px; flex-wrap: wrap; }

.tq button:focus-visible, .tq [tabindex]:focus-visible, .tq input:focus-visible, .tq select:focus-visible {
  outline: 2px solid var(--ocre); outline-offset: 2px;
}

.tq input[type="range"] { accent-color: var(--ocre); width: 108px; }
.tq-tecla { font-family: var(--mono); font-size: 10px; border: 1px solid var(--linha); border-radius: 3px; padding: 2px 5px; color: var(--giz-3); }

@media (max-width: 1000px) {
  .tq-foco { grid-template-columns: minmax(0,1fr); }
  .tq-g4 { grid-template-columns: repeat(2, minmax(0,1fr)); }
  .tq-g3 { grid-template-columns: repeat(2, minmax(0,1fr)); }
}
@media (max-width: 720px) {
  .tq-shell { flex-direction: column; }
  .tq-rail {
    width: 100%; flex: none; height: auto; position: fixed; bottom: 0; left: 0; right: 0; top: auto;
    flex-direction: row; justify-content: space-around; padding: 8px 4px calc(8px + env(safe-area-inset-bottom));
    border-right: 0; border-top: 1px solid var(--linha); background: var(--quadro); z-index: 70;
  }
  .tq-logo, .tq-marca { display: none; }
  .tq-nav-btn { width: auto; flex: 1; font-size: 8.5px; }
  .tq-main { padding: 24px 18px 100px; }
  .tq-titulo { font-size: 24px; }
  .tq-g2, .tq-g3, .tq-g4 { grid-template-columns: minmax(0,1fr); }
  .tq-avisos { bottom: 82px; left: 18px; right: 18px; align-items: stretch; }
  .tq-aviso { max-width: none; }
}
/* ---------- movimento ---------- */
@keyframes tq-in { from { opacity: 0; transform: translateY(12px); } }
@keyframes tq-fade { from { opacity: 0; } }
.tq-topo { animation: tq-in .5s var(--ease) both; }
.tq-card { animation: tq-in .5s var(--ease) .05s both; transition: border-color .22s ease, background .22s ease; }
.tq-card:hover { border-color: rgba(255,255,255,0.14); background: rgba(255,255,255,0.05); }
.tq-foco { animation: tq-fade .6s ease both; }
.tq-palco { background: radial-gradient(42% 34% at 50% 27%, rgba(245,179,66,.10), transparent 62%); }
.tq-btn { transition: color .16s, border-color .16s, background .16s, transform .12s, box-shadow .2s; }
.tq-btn:active:not(:disabled) { transform: scale(.97); }
.tq-btn-forte { box-shadow: 0 10px 26px -12px rgba(245,179,66,.85); }
.tq-btn-forte:hover:not(:disabled) { transform: translateY(-1px); box-shadow: 0 14px 30px -12px rgba(245,179,66,.95); }
.tq-nav-btn { position: relative; }
.tq-nav-btn::before { content:""; position:absolute; left:0; top:50%; width:3px; height:0; border-radius:0 3px 3px 0;
  background: var(--ocre); transform: translateY(-50%); transition: height .26s var(--ease); }
.tq-nav-btn[data-on="1"]::before { height: 20px; }
.tq-check { transition: border-color .16s, color .16s, transform .14s; }
.tq-check:hover { border-color: var(--menta); transform: scale(1.1); }
.tq-check:active { transform: scale(.85); }
.tq-medalha { transition: transform .2s var(--ease), border-color .2s, background .2s, opacity .3s; }
.tq-medalha[data-on="1"]:hover { transform: translateY(-2px); }
.tq-modos button { transition: color .16s, background .16s; }
.tq-campo { transition: border-color .18s, box-shadow .18s; }
.tq-campo:focus-visible { box-shadow: 0 0 0 3px rgba(245,179,66,.16); }
.tq-linha-item { transition: background .14s ease; }
.tq-linha-item:hover { background: rgba(255,255,255,0.02); }
.tq-x { transition: color .14s, transform .12s; }
.tq-x:active { transform: scale(.85); }
@media (max-width: 720px) { .tq-nav-btn::before { display: none; } }

@media (prefers-reduced-motion: reduce) {
  .tq *, .tq *::before, .tq *::after { animation-duration: .01ms !important; animation-iteration-count: 1 !important; transition-duration: .01ms !important; }
}
`;

/* ============================ utilidades ============================ */

const CHAVE = "painel:estudo";
const APP = "estudo";
const DIAS_CURTOS = ["sun", "mon", "tue", "wed", "thu", "fri", "sat"];

const uid = () => Math.random().toString(36).slice(2, 10) + Date.now().toString(36).slice(-4);

function chaveDia(d) {
  const x = new Date(d);
  return `${x.getFullYear()}-${String(x.getMonth() + 1).padStart(2, "0")}-${String(x.getDate()).padStart(2, "0")}`;
}
function hojeChave() { return chaveDia(new Date()); }

function relogio(ms) {
  const t = Math.max(0, Math.round(ms / 1000));
  const h = Math.floor(t / 3600), m = Math.floor((t % 3600) / 60), s = t % 60;
  const mm = String(m).padStart(2, "0"), ss = String(s).padStart(2, "0");
  return h > 0 ? `${h}:${mm}:${ss}` : `${mm}:${ss}`;
}
function horasMin(min) {
  const m = Math.max(0, Math.round(min));
  if (m < 60) return `${m}min`;
  const h = Math.floor(m / 60), r = m % 60;
  return r === 0 ? `${h}h` : `${h}h${String(r).padStart(2, "0")}`;
}
function dataCurta(iso) {
  const d = new Date(iso);
  return `${String(d.getDate()).padStart(2, "0")}/${String(d.getMonth() + 1).padStart(2, "0")} ${String(d.getHours()).padStart(2, "0")}:${String(d.getMinutes()).padStart(2, "0")}`;
}

const PALETA = ["#E8B54B", "#E2694F", "#7FC8A9", "#8FB3E0", "#C79BE0", "#E0A8C0", "#9AD1D4", "#D6C48A"];

const ESTADO_INICIAL = {
  versao: 2,
  criadoEm: new Date().toISOString(),
  ajustesEm: 0,
  ajustes: {
    foco: 25, curta: 5, longa: 15, ciclosAteLonga: 4,
    iniciarPausas: true, iniciarFoco: false,
    som: true, tique: false, volume: 0.35,
    tema: "quadro", metaDiaria: 120, metaSemanal: 600,
    modoLivre: "flowtime", manterTela: true,
  },
  materias: [
    { id: "m1", nome: "Programming", cor: "#E8B54B", mudadoEm: 0 },
    { id: "m2", nome: "English", cor: "#7FC8A9", mudadoEm: 0 },
    { id: "m3", nome: "Logistics", cor: "#8FB3E0", mudadoEm: 0 },
  ],
  tarefas: [],
  sessoes: [],
  cartoes: [],
  conquistas: [],
  timerAtivo: null,
  removidos: { sessoes: [], tarefas: [], materias: [], cartoes: [] },
};

/* ---------------- sincronização entre aparelhos ----------------
 * Regra: nunca gravar por cima. Toda gravação lê o que está no
 * armazenamento, funde com o que existe aqui e devolve a união.
 * Itens têm id e carimbo (mudadoEm); exclusões viram lápides em
 * "removidos" para que um item apagado num aparelho não ressuscite
 * quando o outro sincronizar.
 * ------------------------------------------------------------- */

/* ---------------- repetição espaçada (SM-2) ----------------
 * O Anki trocou o SM-2 pelo FSRS, que modela estabilidade e
 * dificuldade de cada carta — mas o FSRS só se personaliza depois de
 * ~1000 revisões; abaixo disso ele cai nos parâmetros padrão e rende
 * o mesmo que o SM-2. Para um baralho pessoal pequeno, SM-2 basta.
 * ---------------------------------------------------------- */
function agendar(cartao, nota) {
  let ef = cartao.ef || 2.5;
  let intervalo = cartao.intervalo || 0;
  let repeticoes = cartao.repeticoes || 0;
  if (nota < 3) { repeticoes = 0; intervalo = 1; }
  else {
    repeticoes += 1;
    if (repeticoes === 1) intervalo = 1;
    else if (repeticoes === 2) intervalo = 6;
    else intervalo = Math.max(1, Math.round(intervalo * ef));
    ef = Math.max(1.3, ef + (0.1 - (5 - nota) * (0.08 + (5 - nota) * 0.02)));
  }
  const agora = Date.now();
  return { ...cartao, ef, intervalo, repeticoes, revisadoEm: agora, proximo: agora + intervalo * DIA_MS, mudadoEm: agora };
}

/* pausa proporcional do Flowtime: ~1/5 do tempo focado, por faixas */
function pausaFlowtime(min) {
  if (min <= 25) return 5;
  if (min <= 50) return 8;
  if (min <= 90) return 10;
  return 15;
}

/* ---------------- manter a tela acesa ---------------- */
function useTelaAcesa(ativo) {
  const trava = useRef(null);
  const [situacao, setSituacao] = useState("indisponivel");
  useEffect(() => {
    let cancelado = false;
    const soltar = () => {
      if (trava.current) { trava.current.release().catch(() => {}); trava.current = null; }
    };
    const pedir = async () => {
      if (typeof navigator === "undefined" || !("wakeLock" in navigator)) { setSituacao("indisponivel"); return; }
      if (trava.current) return;
      try {
        const t = await navigator.wakeLock.request("screen");
        if (cancelado) { t.release().catch(() => {}); return; }
        trava.current = t;
        setSituacao("ativa");
        t.addEventListener("release", () => { trava.current = null; setSituacao("solta"); });
      } catch { setSituacao("negada"); }
    };
    if (ativo) pedir(); else { soltar(); setSituacao((v) => (v === "ativa" ? "solta" : v)); }
    const aoVoltar = () => { if (ativo && document.visibilityState === "visible") pedir(); };
    document.addEventListener("visibilitychange", aoVoltar);
    return () => { cancelado = true; document.removeEventListener("visibilitychange", aoVoltar); soltar(); };
  }, [ativo]);
  return situacao;
}

/* nível: cada faixa custa 18% a mais que a anterior */
function nivelDe(xp) {
  let nivel = 1, falta = 200, resto = Math.max(0, xp);
  while (resto >= falta) { resto -= falta; nivel += 1; falta = Math.round(falta * 1.18); }
  return { nivel, resto, falta };
}

const CONQUISTAS = [
  { id: "c1", icone: "①", titulo: "First mark", desc: "Finish your first focus session.", ok: (e) => e.totalSessoes >= 1 },
  { id: "c2", icone: "V", titulo: "Five on the board", desc: "Finish 5 focus sessions.", ok: (e) => e.totalSessoes >= 5 },
  { id: "c3", icone: "L", titulo: "Fifty deep", desc: "Finish 50 focus sessions.", ok: (e) => e.totalSessoes >= 50 },
  { id: "c4", icone: "C", titulo: "One hundred", desc: "Finish 100 focus sessions.", ok: (e) => e.totalSessoes >= 100 },
  { id: "c5", icone: "⏱", titulo: "A clean hour", desc: "Log 60 minutes of study.", ok: (e) => e.totalMin >= 60 },
  { id: "c6", icone: "X", titulo: "Ten hours", desc: "Log 10 hours of study.", ok: (e) => e.totalMin >= 600 },
  { id: "c7", icone: "M", titulo: "Hundred hours", desc: "Log 100 hours of study.", ok: (e) => e.totalMin >= 6000 },
  { id: "c8", icone: "△", titulo: "Three in a row", desc: "Study 3 days without breaking the streak.", ok: (e) => e.melhorSeq >= 3 },
  { id: "c9", icone: "▲", titulo: "Full week", desc: "Study 7 days in a row.", ok: (e) => e.melhorSeq >= 7 },
  { id: "c10", icone: "◆", titulo: "Thirty days", desc: "Study 30 days in a row.", ok: (e) => e.melhorSeq >= 30 },
  { id: "c11", icone: "☀", titulo: "Before the shift", desc: "Log a session started before 7am.", ok: (e) => e.temMadrugador },
  { id: "c12", icone: "☾", titulo: "Night shift", desc: "Log a session started after 10pm.", ok: (e) => e.temCoruja },
  { id: "c13", icone: "▤", titulo: "Full day", desc: "Reach 4 hours of study in a single day.", ok: (e) => e.melhorDiaMin >= 240 },
  { id: "c14", icone: "⁙", titulo: "Whole timetable", desc: "Study 3 different subjects on the same day.", ok: (e) => e.maxMateriasDia >= 3 },
  { id: "c15", icone: "✓", titulo: "List cleared", desc: "Finish 25 tasks.", ok: (e) => e.tarefasFeitas >= 25 },
  { id: "c16", icone: "⌘", titulo: "Marathon", desc: "Close 8 focus cycles in a single day.", ok: (e) => e.maxSessoesDia >= 8 },
];

/* ============================ áudio ============================ */

function useSom(ajustes) {
  const ctxRef = useRef(null);
  const garantir = useCallback(() => {
    if (typeof window === "undefined") return null;
    const AC = window.AudioContext || window.webkitAudioContext;
    if (!AC) return null;
    if (!ctxRef.current) { try { ctxRef.current = new AC(); } catch { return null; } }
    if (ctxRef.current.state === "suspended") ctxRef.current.resume().catch(() => {});
    return ctxRef.current;
  }, []);

  const nota = useCallback((freq, inicio, dur, vol, tipo) => {
    const ctx = ctxRef.current; if (!ctx) return;
    const osc = ctx.createOscillator(), g = ctx.createGain();
    osc.type = tipo || "sine"; osc.frequency.value = freq;
    g.gain.setValueAtTime(0.0001, ctx.currentTime + inicio);
    g.gain.exponentialRampToValueAtTime(Math.max(0.0002, vol), ctx.currentTime + inicio + 0.02);
    g.gain.exponentialRampToValueAtTime(0.0001, ctx.currentTime + inicio + dur);
    osc.connect(g); g.connect(ctx.destination);
    osc.start(ctx.currentTime + inicio); osc.stop(ctx.currentTime + inicio + dur + 0.05);
  }, []);

  const tocar = useCallback((tipo) => {
    if (!ajustes.som) return;
    const ctx = garantir(); if (!ctx) return;
    const v = ajustes.volume;
    if (tipo === "fimFoco") { [523.25, 659.25, 783.99].forEach((f, i) => nota(f, i * 0.14, 0.5, v, "triangle")); }
    else if (tipo === "fimPausa") { [659.25, 440].forEach((f, i) => nota(f, i * 0.13, 0.4, v * 0.85, "sine")); }
    else if (tipo === "conquista") { [523.25, 659.25, 783.99, 1046.5].forEach((f, i) => nota(f, i * 0.09, 0.55, v * 0.8, "triangle")); }
    else if (tipo === "tique") { nota(1200, 0, 0.03, v * 0.12, "square"); }
    else if (tipo === "clique") { nota(880, 0, 0.05, v * 0.25, "sine"); }
  }, [ajustes.som, ajustes.volume, garantir, nota]);

  return { tocar, destravar: garantir };
}

/* ============================ desenho ============================ */

function Mostrador({ progresso, restante, fase, rotuloFase, materia, rodando, compacto }) {
  const R = 152, C = 2 * Math.PI * R;
  const p = Math.max(0, Math.min(1, progresso));
  const corFase = fase === "foco" ? "var(--ocre)" : fase === "longa" ? "var(--menta)" : "var(--coral)";
  const ticks = [];
  for (let i = 0; i < 60; i++) {
    const grande = i % 5 === 0;
    const ang = (i / 60) * Math.PI * 2 - Math.PI / 2;
    const r1 = 176, r2 = grande ? 164 : 170;
    ticks.push(
      <line
        key={i}
        x1={200 + Math.cos(ang) * r1} y1={200 + Math.sin(ang) * r1}
        x2={200 + Math.cos(ang) * r2} y2={200 + Math.sin(ang) * r2}
        stroke="currentColor" strokeWidth={grande ? 2 : 1}
        opacity={i / 60 <= p ? 0.75 : 0.16} strokeLinecap="round"
      />
    );
  }
  return (
    <div className="tq-mostrador">
      <svg viewBox="0 0 400 400" role="img" aria-label={rotuloFase}>
        <g style={{ color: "var(--giz)" }}>{ticks}</g>
        <circle cx="200" cy="200" r={R} fill="none" stroke="var(--linha)" strokeWidth="10" />
        <circle
          cx="200" cy="200" r={R} fill="none" stroke={corFase} strokeWidth="10" strokeLinecap="round"
          strokeDasharray={C} strokeDashoffset={C * (1 - p)}
          transform="rotate(-90 200 200)"
          style={{ transition: "stroke-dashoffset .3s linear, stroke .3s ease" }}
        />
        <circle cx="200" cy="200" r={R - 22} fill="none" stroke="var(--linha)" strokeWidth="1" strokeDasharray="2 7" opacity={rodando ? 0.9 : 0.4} />
      </svg>
      <div className="tq-centro">
        <div className="tq-fase" style={{ color: corFase }}>{rotuloFase}</div>
        <div className="tq-digitos">{relogio(restante)}</div>
        {!compacto && materia && <div className="tq-materia-atual">{materia}</div>}
      </div>
    </div>
  );
}

function Risquinhos({ total }) {
  if (!total) return <div className="tq-risco-vazio">No cycles closed today. The first mark comes from the first session.</div>;
  const grupos = [];
  for (let i = 0; i < Math.ceil(total / 5); i++) grupos.push(Math.min(5, total - i * 5));
  return (
    <div className="tq-risco" aria-label={`${total} cycles closed today`}>
      {grupos.map((n, gi) => (
        <svg key={gi} width="46" height="34" viewBox="0 0 46 34" aria-hidden="true">
          {Array.from({ length: Math.min(4, n) }).map((_, i) => {
            const x = 5 + i * 9, incl = ((gi * 7 + i * 13) % 5) - 2;
            return <line key={i} x1={x + incl * 0.4} y1="4" x2={x - incl * 0.4} y2="30" stroke="var(--giz)" strokeWidth="2.4" strokeLinecap="round" opacity="0.9" />;
          })}
          {n === 5 && <line x1="1" y1="27" x2="41" y2="6" stroke="var(--ocre)" strokeWidth="2.6" strokeLinecap="round" />}
        </svg>
      ))}
      <span className="tq-item-meta" style={{ paddingBottom: 4 }}>{total}</span>
    </div>
  );
}

function Barra({ valor, meta }) {
  const p = meta > 0 ? Math.min(100, (valor / meta) * 100) : 0;
  return <div className="tq-trilho"><div className="tq-preench" style={{ width: `${p}%` }} /></div>;
}

function Passo({ valor, aoMudar, min, max, sufixo }) {
  return (
    <div className="tq-stepper">
      <button type="button" onClick={() => aoMudar(Math.max(min, valor - 1))} aria-label="decrease">−</button>
      <span>{valor}{sufixo || ""}</span>
      <button type="button" onClick={() => aoMudar(Math.min(max, valor + 1))} aria-label="increase">+</button>
    </div>
  );
}

function Chave({ titulo, sub, on, aoMudar }) {
  return (
    <div className="tq-switch">
      <div>
        <div className="tq-switch-txt">{titulo}</div>
        {sub && <div className="tq-switch-sub">{sub}</div>}
      </div>
      <button type="button" className="tq-toggle" data-on={on ? "1" : "0"} onClick={() => aoMudar(!on)} role="switch" aria-checked={on} aria-label={titulo}>
        <i />
      </button>
    </div>
  );
}

/* ============================ aplicativo ============================ */

export default function Estudo() {
  const [estado, setEstado] = useState(ESTADO_INICIAL);
  const [carregando, setCarregando] = useState(true);
  const [aba, setAba] = useState("foco");
  const [avisos, setAvisos] = useState([]);
  const [imersao, setImersao] = useState(false);

  const [motor, setMotor] = useState({
    modo: "pomodoro", fase: "foco", rodando: false,
    inicioSegmento: null, acumulado: 0, ciclo: 1, inicioSessao: null, sessaoId: null,
  });
  const [materiaSel, setMateriaSel] = useState("m1");
  const [tarefaSel, setTarefaSel] = useState("");
  const [agora, setAgora] = useState(Date.now());

  const ajustes = estado.ajustes;
  const { tocar, destravar } = useSom(ajustes);
  const motorRef = useRef(motor); motorRef.current = motor;
  const fechandoRef = useRef(false);

  /* ---------- sincronização ---------- */
  const estadoRef = useRef(estado); estadoRef.current = estado;
  const sincronizando = useRef(false);
  const [sinc, setSinc] = useState({ situacao: "inicial", em: null, destino: "pendente" });

  const sincronizar = useCallback(async () => {
    if (sincronizando.current) return;
    sincronizando.current = true;
    setSinc((v) => ({ ...v, situacao: "andando" }));
    try {
      const remoto = await lerArmazenado(CHAVE, APP, mesclarEstudo);
      const base = estadoRef.current;
      const juntos = mesclarEstudo(base, remoto || {});
      if (assinaturaEstudo(juntos) !== assinaturaEstudo(base)) { estadoRef.current = juntos; setEstado(juntos); }
      const r = await gravarArmazenado(CHAVE, APP, juntos, mesclarEstudo, assinaturaEstudo);
      setSinc({ situacao: "ok", em: Date.now(), destino: r.destino || destinoAtual(APP) });
    } catch {
      setSinc((v) => ({ ...v, situacao: "erro" }));
    } finally {
      sincronizando.current = false;
    }
  }, []);

  /* primeira carga */
  useEffect(() => {
    let vivo = true;
    (async () => {
      await sincronizar();
      if (!vivo) return;
      const guardado = estadoRef.current;
      const m = guardado.materias;
      if (m && m[0]) setMateriaSel((atual) => (m.some((x) => x.id === atual) ? atual : m[0].id));

      const t = guardado.timerAtivo;
      if (t && Date.now() - (t.mudadoEm || 0) < 6 * 3600000) {
        const passado = t.acumulado + (t.rodando && t.inicioSegmento ? Date.now() - t.inicioSegmento : 0);
        const alvo = t.modo === "pomodoro" ? (guardado.ajustes.foco || 25) * 60000 : Infinity;
        if (t.materiaId && m.some((x) => x.id === t.materiaId)) setMateriaSel(t.materiaId);
        setTarefaSel(t.tarefaId || "");
        if (passado >= alvo) {
          const minutos = Math.round(alvo / 60000);
          setEstado((a) => a.sessoes.some((x) => x.id === t.sessaoId) ? { ...a, timerAtivo: null } : {
            ...a, timerAtivo: null,
            sessoes: [{
              id: t.sessaoId || uid(), inicio: new Date(t.inicioSessao || Date.now() - alvo).toISOString(),
              minutos, completa: true, modo: t.modo, materiaId: t.materiaId,
              tarefaId: t.tarefaId || null, nota: "", mudadoEm: Date.now(),
            }, ...a.sessoes],
          });
          setMotor((p) => ({ ...p, modo: t.modo, ciclo: (t.ciclo || 1) + 1, fase: "curta" }));
          avisar(`That focus block finished while you were away — ${horasMin(minutos)} logged.`);
        } else {
          setMotor((p) => ({
            ...p, modo: t.modo, fase: "foco", ciclo: t.ciclo || 1, rodando: !!t.rodando,
            inicioSegmento: t.rodando ? t.inicioSegmento : null, acumulado: t.acumulado,
            inicioSessao: t.inicioSessao, sessaoId: t.sessaoId,
          }));
          setAgora(Date.now());
          avisar(t.rodando ? "Picked your focus session back up where it was." : "Your paused focus session is still here.");
        }
      }
      setCarregando(false);
    })();
    return () => { vivo = false; };
  }, [sincronizar]);

  /* grava com atraso — sempre lendo antes de escrever */
  useEffect(() => {
    if (carregando) return;
    const id = setTimeout(() => { sincronizar(); }, 900);
    return () => clearTimeout(id);
  }, [estado, carregando, sincronizar]);

  /* volta do outro aparelho: reler ao ganhar foco e a cada 45s visível */
  useEffect(() => {
    if (carregando) return;
    const aoVoltar = () => {
      if (document.visibilityState !== "visible") return;
      setAgora(Date.now());
      sincronizar();
    };
    document.addEventListener("visibilitychange", aoVoltar);
    window.addEventListener("focus", aoVoltar);
    window.addEventListener("online", aoVoltar);
    const id = setInterval(aoVoltar, 45000);
    return () => {
      document.removeEventListener("visibilitychange", aoVoltar);
      window.removeEventListener("focus", aoVoltar);
      window.removeEventListener("online", aoVoltar);
      clearInterval(id);
    };
  }, [carregando, sincronizar]);

  const avisar = useCallback((texto) => {
    const id = uid();
    setAvisos((a) => [...a, { id, texto }]);
    setTimeout(() => setAvisos((a) => a.filter((x) => x.id !== id)), 4200);
  }, []);

  /* ---------- tempo ---------- */
  const alvoMs = motor.modo === "livre"
    ? (motor.fase === "curta" && motor.pausaLivre ? motor.pausaLivre * 60000 : 0)
    : (ajustes[motor.fase] || 25) * 60000;
  const decorrido = motor.acumulado + (motor.rodando && motor.inicioSegmento ? agora - motor.inicioSegmento : 0);
  const restante = alvoMs > 0 ? Math.max(0, alvoMs - decorrido) : decorrido;
  const progresso = alvoMs > 0 ? Math.min(1, decorrido / alvoMs) : (decorrido % 3600000) / 3600000;

  useEffect(() => {
    if (!motor.rodando) return;
    const id = setInterval(() => setAgora(Date.now()), 200);
    return () => clearInterval(id);
  }, [motor.rodando]);

  useEffect(() => {
    if (!motor.rodando || !ajustes.tique) return;
    const id = setInterval(() => tocar("tique"), 1000);
    return () => clearInterval(id);
  }, [motor.rodando, ajustes.tique, tocar]);

  const materiaNome = useMemo(
    () => (estado.materias.find((m) => m.id === materiaSel) || {}).nome || "Sem matéria",
    [estado.materias, materiaSel]
  );

  const registrarSessao = useCallback((minutos, completa) => {
    if (minutos < 1) return 0;
    const ganho = Math.round(minutos) + (completa ? 20 : 0);
    const sessao = {
      id: motorRef.current.sessaoId || uid(),
      inicio: new Date(motorRef.current.inicioSessao || Date.now() - minutos * 60000).toISOString(),
      minutos: Math.round(minutos),
      completa, modo: motorRef.current.modo,
      materiaId: materiaSel, tarefaId: tarefaSel || null, nota: "", mudadoEm: Date.now(),
    };
    setEstado((a) => ({
      ...a, sessoes: [sessao, ...a.sessoes].slice(0, 3000),
      tarefas: tarefaSel
        ? a.tarefas.map((t) => (t.id === tarefaSel ? { ...t, feitos: (t.feitos || 0) + (completa ? 1 : 0), mudadoEm: Date.now() } : t))
        : a.tarefas,
    }));
    return ganho;
  }, [materiaSel, tarefaSel]);

  const irPara = useCallback((fase, auto) => {
    setMotor((m) => ({
      ...m, fase, rodando: !!auto, acumulado: 0,
      inicioSegmento: auto ? Date.now() : null,
      inicioSessao: auto ? Date.now() : null,
      sessaoId: fase === "foco" && auto ? uid() : null,
    }));
    setAgora(Date.now());
  }, []);

  const fecharFase = useCallback(() => {
    const m = motorRef.current;
    if (m.fase === "foco") {
      const ganho = registrarSessao(ajustes.foco, true);
      tocar("fimFoco");
      const proxima = m.ciclo % ajustes.ciclosAteLonga === 0 ? "longa" : "curta";
      setMotor((p) => ({ ...p, ciclo: p.ciclo + 1 }));
      avisar(`Cycle closed — +${ganho} XP. Time for the ${proxima === "longa" ? "long break" : "short break"}.`);
      irPara(proxima, ajustes.iniciarPausas);
    } else {
      tocar("fimPausa");
      avisar("Break over. Back to the board.");
      irPara("foco", ajustes.iniciarFoco);
    }
  }, [ajustes, registrarSessao, tocar, avisar, irPara]);

  useEffect(() => {
    if (motor.modo === "livre") {
      if (motor.rodando && motor.fase === "curta" && alvoMs > 0 && restante <= 0) {
        if (fechandoRef.current) return;
        fechandoRef.current = true;
        tocar("fimPausa");
        avisar("Break over. Stopwatch back to zero.");
        setMotor((p) => ({ ...p, fase: "foco", rodando: false, acumulado: 0, inicioSegmento: null, inicioSessao: null, sessaoId: null, pausaLivre: null }));
        setTimeout(() => { fechandoRef.current = false; }, 800);
      }
      return;
    }
    if (!motor.rodando) return;
    if (restante <= 0 && alvoMs > 0) {
      if (fechandoRef.current) return;
      fechandoRef.current = true;
      fecharFase();
      setTimeout(() => { fechandoRef.current = false; }, 800);
    }
  }, [restante, alvoMs, motor.modo, motor.rodando, motor.fase, fecharFase, tocar, avisar]);

  /* ---------- comandos ---------- */
  const alternar = useCallback(() => {
    destravar();
    setMotor((m) => {
      if (m.rodando) return { ...m, rodando: false, acumulado: m.acumulado + (Date.now() - m.inicioSegmento), inicioSegmento: null };
      return {
        ...m, rodando: true, inicioSegmento: Date.now(),
        inicioSessao: m.inicioSessao || Date.now(),
        sessaoId: m.fase === "foco" ? (m.sessaoId || uid()) : m.sessaoId,
      };
    });
    setAgora(Date.now());
  }, [destravar]);

  const zerar = useCallback(() => {
    const m = motorRef.current;
    const passado = m.acumulado + (m.rodando && m.inicioSegmento ? Date.now() - m.inicioSegmento : 0);
    if (m.fase === "foco" && passado >= 60000) {
      const min = Math.floor(passado / 60000);
      registrarSessao(min, false);
      avisar(`Partial session logged: ${horasMin(min)}.`);
    }
    setMotor((p) => ({
      ...p, rodando: false, acumulado: 0, inicioSegmento: null, inicioSessao: null, sessaoId: null,
      fase: p.modo === "livre" ? "foco" : p.fase, pausaLivre: null,
    }));
    setAgora(Date.now());
  }, [registrarSessao, avisar]);

  const pular = useCallback(() => {
    const m = motorRef.current;
    if (m.modo === "livre") { zerar(); return; }
    if (m.fase === "foco") {
      const passado = m.acumulado + (m.rodando && m.inicioSegmento ? Date.now() - m.inicioSegmento : 0);
      const min = Math.floor(passado / 60000);
      if (min >= 1) { registrarSessao(min, false); avisar(`Focus ended early: ${horasMin(min)} logged.`); }
      const proxima = m.ciclo % ajustes.ciclosAteLonga === 0 ? "longa" : "curta";
      setMotor((p) => ({ ...p, ciclo: p.ciclo + 1 }));
      irPara(proxima, false);
    } else {
      irPara("foco", false);
    }
  }, [ajustes.ciclosAteLonga, registrarSessao, avisar, irPara, zerar]);

  const pararLivre = useCallback(() => {
    const m = motorRef.current;
    if (m.fase !== "foco") {
      setMotor((p) => ({ ...p, fase: "foco", rodando: false, acumulado: 0, inicioSegmento: null, inicioSessao: null, sessaoId: null, pausaLivre: null }));
      avisar("Break over.");
      return;
    }
    const passado = m.acumulado + (m.rodando && m.inicioSegmento ? Date.now() - m.inicioSegmento : 0);
    const min = Math.floor(passado / 60000);
    if (min >= 1) {
      const g = registrarSessao(min, true);
      tocar("fimFoco");
      if (ajustes.modoLivre === "flowtime") {
        const pausa = pausaFlowtime(min);
        avisar(`${horasMin(min)} logged — +${g} XP. Flowtime suggests a ${pausa} min break.`);
        setMotor((p) => ({ ...p, fase: "curta", rodando: true, acumulado: 0, inicioSegmento: Date.now(), inicioSessao: Date.now(), sessaoId: null, pausaLivre: pausa }));
        setAgora(Date.now());
        return;
      }
      avisar(`${horasMin(min)} logged — +${g} XP.`);
    } else avisar("Under 1 minute: nothing logged.");
    setMotor((p) => ({ ...p, fase: "foco", rodando: false, acumulado: 0, inicioSegmento: null, inicioSessao: null, sessaoId: null, pausaLivre: null }));
  }, [registrarSessao, tocar, avisar, ajustes.modoLivre]);

  /* ---------- atalhos ---------- */
  useEffect(() => {
    const alvo = (e) => {
      const t = e.target;
      return t && (t.tagName === "INPUT" || t.tagName === "TEXTAREA" || t.tagName === "SELECT" || t.isContentEditable);
    };
    const h = (e) => {
      if (alvo(e)) return;
      if (e.code === "Space") { e.preventDefault(); alternar(); }
      else if (e.key === "r" || e.key === "R") zerar();
      else if (e.key === "s" || e.key === "S") pular();
      else if (e.key === "f" || e.key === "F") setImersao((v) => !v);
      else if (e.key === "Escape") setImersao(false);
    };
    window.addEventListener("keydown", h);
    return () => window.removeEventListener("keydown", h);
  }, [alternar, zerar, pular]);

  /* espelha o foco em curso: recarregar a aba não apaga a sessão */
  useEffect(() => {
    if (carregando) return;
    const m = motor;
    const ativo = m.fase === "foco" && (m.rodando || m.acumulado > 0)
      ? {
          modo: m.modo, ciclo: m.ciclo, rodando: m.rodando,
          inicioSegmento: m.inicioSegmento, acumulado: m.acumulado,
          inicioSessao: m.inicioSessao, sessaoId: m.sessaoId,
          materiaId: materiaSel, tarefaId: tarefaSel || null, mudadoEm: Date.now(),
        }
      : null;
    setEstado((a) => {
      const antes = a.timerAtivo;
      const igual = (!antes && !ativo) || (!!antes && !!ativo
        && antes.rodando === ativo.rodando && antes.inicioSegmento === ativo.inicioSegmento
        && antes.acumulado === ativo.acumulado && antes.sessaoId === ativo.sessaoId
        && antes.materiaId === ativo.materiaId && antes.tarefaId === ativo.tarefaId
        && antes.ciclo === ativo.ciclo && antes.modo === ativo.modo);
      return igual ? a : { ...a, timerAtivo: ativo };
    });
  }, [motor, materiaSel, tarefaSel, carregando]);

  /* apagar a matéria escolhida realoca a seleção */
  useEffect(() => {
    if (carregando) return;
    const lista = estado.materias;
    if (!lista.length || lista.some((m) => m.id === materiaSel)) return;
    setMateriaSel(lista[0].id);
  }, [estado.materias, materiaSel, carregando]);

  /* tarefa concluída ou apagada sai do rodapé da sessão */
  useEffect(() => {
    if (!tarefaSel) return;
    const t = estado.tarefas.find((x) => x.id === tarefaSel);
    if (!t || t.feita) setTarefaSel("");
  }, [estado.tarefas, tarefaSel]);

  /* ---------- estatísticas ---------- */
  const est = useMemo(() => {
    const s = estado.sessoes;
    const porDia = new Map();
    const porMateria = new Map();
    const materiasDia = new Map();
    const sessoesDia = new Map();
    let totalMin = 0, temMadrugador = false, temCoruja = false;

    for (const x of s) {
      const d = new Date(x.inicio), k = chaveDia(d);
      porDia.set(k, (porDia.get(k) || 0) + x.minutos);
      porMateria.set(x.materiaId, (porMateria.get(x.materiaId) || 0) + x.minutos);
      if (!materiasDia.has(k)) materiasDia.set(k, new Set());
      materiasDia.get(k).add(x.materiaId);
      if (x.completa) sessoesDia.set(k, (sessoesDia.get(k) || 0) + 1);
      totalMin += x.minutos;
      const h = d.getHours();
      if (h < 7) temMadrugador = true;
      if (h >= 22) temCoruja = true;
    }

    const hk = hojeChave();
    const hojeMin = porDia.get(hk) || 0;
    const hojeCiclos = sessoesDia.get(hk) || 0;

    let semanaMin = 0;
    const ini = new Date(); ini.setHours(0, 0, 0, 0); ini.setDate(ini.getDate() - ini.getDay());
    for (const [k, v] of porDia) if (new Date(k + "T00:00:00").getTime() >= ini.getTime()) semanaMin += v;

    let seq = 0;
    const base = new Date(); base.setHours(0, 0, 0, 0);
    if (!porDia.get(chaveDia(base))) base.setTime(base.getTime() - DIA_MS);
    for (let i = 0; i < 400; i++) {
      const k = chaveDia(new Date(base.getTime() - i * DIA_MS));
      if (porDia.get(k)) seq++; else break;
    }
    const chaves = [...porDia.keys()].sort();
    let melhorSeq = 0, atual = 0, ant = null;
    for (const k of chaves) {
      const d = new Date(k + "T00:00:00").getTime();
      atual = ant !== null && d - ant === DIA_MS ? atual + 1 : 1;
      melhorSeq = Math.max(melhorSeq, atual); ant = d;
    }

    const dias14 = [];
    for (let i = 13; i >= 0; i--) {
      const d = new Date(Date.now() - i * DIA_MS);
      dias14.push({ k: chaveDia(d), min: porDia.get(chaveDia(d)) || 0, rot: DIAS_CURTOS[d.getDay()], hoje: chaveDia(d) === hk });
    }
    const mapa = [];
    const fim = new Date(); fim.setHours(0, 0, 0, 0);
    for (let sem = 19; sem >= 0; sem--) {
      const col = [];
      for (let dw = 0; dw < 7; dw++) {
        const d = new Date(fim.getTime() - (sem * 7 + (fim.getDay() - dw)) * DIA_MS);
        const k = chaveDia(d);
        col.push({ k, min: porDia.get(k) || 0, futuro: d.getTime() > fim.getTime() });
      }
      mapa.push(col);
    }
    const porSemanaDia = Array.from({ length: 7 }, () => ({ soma: 0, dias: 0 }));
    for (const [k, v] of porDia) {
      const dw = new Date(k + "T00:00:00").getDay();
      porSemanaDia[dw].soma += v; porSemanaDia[dw].dias += 1;
    }

    let melhorDiaMin = 0, melhorDiaK = null;
    for (const [k, v] of porDia) if (v > melhorDiaMin) { melhorDiaMin = v; melhorDiaK = k; }
    let maxMateriasDia = 0; for (const [, set] of materiasDia) maxMateriasDia = Math.max(maxMateriasDia, set.size);
    let maxSessoesDia = 0; for (const [, v] of sessoesDia) maxSessoesDia = Math.max(maxSessoesDia, v);

    return {
      totalMin, totalSessoes: s.filter((x) => x.completa).length, hojeMin, hojeCiclos, semanaMin,
      seq, melhorSeq, dias14, mapa, porSemanaDia, porMateria,
      melhorDiaMin, melhorDiaK, maxMateriasDia, maxSessoesDia,
      temMadrugador, temCoruja, diasAtivos: porDia.size,
      tarefasFeitas: estado.tarefas.filter((t) => t.feita).length,
      mediaSessao: s.length ? Math.round(totalMin / s.length) : 0,
    };
  }, [estado.sessoes, estado.tarefas]);

  /* ---------- conquistas ---------- */
  useEffect(() => {
    if (carregando) return;
    const novas = CONQUISTAS.filter((c) => !estado.conquistas.includes(c.id) && c.ok(est));
    if (!novas.length) return;
    setEstado((a) => ({ ...a, conquistas: [...a.conquistas, ...novas.map((c) => c.id)] }));
    tocar("conquista");
    avisar(`Badge earned: ${novas.map((c) => c.titulo).join(", ")} — +${novas.length * 50} XP.`);
  }, [est, estado.conquistas, carregando, tocar, avisar]);

  const xp = useMemo(() => xpDe(estado), [estado]);
  const nivel = nivelDe(xp);
  const telaAcesa = useTelaAcesa(motor.rodando && motor.fase === "foco" && ajustes.manterTela);
  const aRevisar = useMemo(() => (estado.cartoes || []).filter((c) => (c.proximo || 0) <= Date.now()).length, [estado.cartoes]);
  const rotuloFase = motor.modo === "livre" ? (motor.fase === "curta" ? "Flowtime break" : ajustes.modoLivre === "flowtime" ? "Flowtime" : "Free stopwatch") : motor.fase === "foco" ? "Focus" : motor.fase === "curta" ? "Short break" : "Long break";

  /* ---------- ações de dados ---------- */
  const carimbo = () => Date.now();
  const apagar = (chave, id) => setEstado((a) => ({
    ...a,
    [chave]: a[chave].filter((x) => x.id !== id),
    removidos: { ...a.removidos, [chave]: [...new Set([...(a.removidos?.[chave] || []), id])] },
  }));

  const addMateria = (nome) => setEstado((a) => ({
    ...a, materias: [...a.materias, { id: uid(), nome, cor: PALETA[a.materias.length % PALETA.length], mudadoEm: carimbo() }],
  }));
  const delMateria = (id) => apagar("materias", id);
  const addTarefa = (titulo, materiaId, estimativa) => setEstado((a) => ({
    ...a, tarefas: [{ id: uid(), titulo, materiaId, estimativa, feitos: 0, feita: false, criadaEm: new Date().toISOString(), mudadoEm: carimbo() }, ...a.tarefas],
  }));
  const toggleTarefa = (id) => setEstado((a) => ({ ...a, tarefas: a.tarefas.map((t) => (t.id === id ? { ...t, feita: !t.feita, mudadoEm: carimbo() } : t)) }));
  const delTarefa = (id) => apagar("tarefas", id);
  const delSessao = (id) => apagar("sessoes", id);
  const setNota = (id, nota) => setEstado((a) => ({ ...a, sessoes: a.sessoes.map((x) => (x.id === id ? { ...x, nota, mudadoEm: carimbo() } : x)) }));
  const setAjuste = (chave, valor) => setEstado((a) => ({ ...a, ajustes: { ...a.ajustes, [chave]: valor }, ajustesEm: carimbo() }));

  const addCartoes = (novos) => setEstado((a) => ({
    ...a,
    cartoes: [
      ...novos.map((c) => ({
        id: uid(), frente: c.frente, verso: c.verso, materiaId: c.materiaId,
        ef: 2.5, intervalo: 0, repeticoes: 0, proximo: Date.now(), criadoEm: new Date().toISOString(), mudadoEm: carimbo(),
      })),
      ...(a.cartoes || []),
    ],
  }));
  const revisarCartao = (id, nota) => setEstado((a) => ({
    ...a, cartoes: a.cartoes.map((c) => (c.id === id ? agendar(c, nota) : c)),
  }));
  const delCartao = (id) => apagar("cartoes", id);

  const exportar = () => {
    const blob = new Blob([JSON.stringify(estado, null, 2)], { type: "application/json" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url; a.download = `tempo-quadro-${hojeChave()}.json`; a.click();
    URL.revokeObjectURL(url); avisar("Backup downloaded.");
  };
  const exportarCSV = () => {
    const nome = (id) => (estado.materias.find((m) => m.id === id) || {}).nome || "";
    const linhas = [["start", "minutes", "subject", "status", "mode", "note"].join(";")];
    for (const x of estado.sessoes) {
      linhas.push([x.inicio, x.minutos, nome(x.materiaId), x.completa ? "full" : "partial", x.modo, (x.nota || "").replace(/;/g, ",")].join(";"));
    }
    const blob = new Blob(["\uFEFF" + linhas.join("\n")], { type: "text/csv;charset=utf-8" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url; a.download = `sessoes-${hojeChave()}.csv`; a.click();
    URL.revokeObjectURL(url); avisar("Session CSV downloaded.");
  };
  const importar = (arquivo) => {
    const fr = new FileReader();
    fr.onload = () => {
      try {
        const dados = JSON.parse(String(fr.result));
        if (!dados || !Array.isArray(dados.sessoes)) throw new Error("formato");
        setEstado((a) => ({ ...a, ...dados, ajustes: { ...a.ajustes, ...(dados.ajustes || {}) } }));
        avisar("Backup restored.");
      } catch { avisar("Invalid file. Use a backup generated here."); }
    };
    fr.readAsText(arquivo);
  };

  if (carregando) {
    return (
      <div className="tq" data-tema="quadro">
        <style>{CSS}</style>
        <div style={{ display: "grid", placeItems: "center", minHeight: "100vh", gap: 14 }}>
          <div className="tq-eyebrow">Tempo Quadro</div>
          <div style={{ fontFamily: "var(--mono)", color: "var(--giz-3)", fontSize: 12 }}>opening the notebook…</div>
        </div>
      </div>
    );
  }

  const abas = [
    { id: "foco", rot: "Focus", Ic: TimerIcon },
    { id: "plano", rot: "Plan", Ic: ListTodo },
    { id: "revisar", rot: "Review", Ic: Layers, aviso: aRevisar },
    { id: "sessoes", rot: "Sessions", Ic: History },
    { id: "numeros", rot: "Numbers", Ic: BarChart3 },
    { id: "medalhas", rot: "Badges", Ic: Award },
    { id: "ajustes", rot: "Settings", Ic: Settings },
  ];

  return (
    <div className="tq" data-tema="quadro">
      <style>{CSS}</style>

      <div className="tq-shell">
        <nav className="tq-rail" aria-label="Navigation">
          <div className="tq-logo"><TimerIcon size={19} /></div>
          {abas.map(({ id, rot, Ic, aviso }) => (
            <button key={id} className="tq-nav-btn" data-on={aba === id ? "1" : "0"} onClick={() => setAba(id)} aria-current={aba === id}>
              <span className="tq-nav-ic">
                <Ic size={17} />
                {aviso > 0 && <b className="tq-selo">{aviso > 99 ? "99+" : aviso}</b>}
              </span>
              <span>{rot}</span>
            </button>
          ))}
          <div className="tq-marca">TEMPO QUADRO</div>
        </nav>

        <main className="tq-main">
          {aba === "foco" && (
            <AbaFoco
              {...{ estado, est, motor, setMotor, ajustes, nivel, rotuloFase, progresso, restante,
                materiaSel, setMateriaSel, tarefaSel, setTarefaSel, materiaNome,
                alternar, zerar, pular, pararLivre, setImersao, decorrido, addTarefa, toggleTarefa }}
            />
          )}
          {aba === "plano" && (
            <AbaPlano {...{ estado, est, addMateria, delMateria, addTarefa, toggleTarefa, delTarefa }} />
          )}
          {aba === "revisar" && (
            <AbaRevisar {...{ estado, addCartoes, revisarCartao, delCartao, avisar }} />
          )}
          {aba === "sessoes" && (
            <AbaSessoes {...{ estado, delSessao, setNota }} />
          )}
          {aba === "numeros" && (
            <AbaNumeros {...{ estado, est, ajustes, xp, avisar }} />
          )}
          {aba === "medalhas" && (
            <AbaMedalhas {...{ estado, est, nivel, xp }} />
          )}
          {aba === "ajustes" && (
            <AbaAjustes {...{ ajustes, setAjuste, exportar, exportarCSV, importar, setEstado, avisar, estado, telaAcesa, sinc, sincronizar }} />
          )}

          <div className="tq-rodape">
            <span>Tempo Quadro · level {nivel.nivel} · {xp} XP · <SeloSinc sinc={sinc} /></span>
            <span>
              <span className="tq-tecla">space</span> start · <span className="tq-tecla">R</span> reset ·{" "}
              <span className="tq-tecla">S</span> skip · <span className="tq-tecla">F</span> immersion
            </span>
          </div>
        </main>
      </div>

      {imersao && (
        <div className="tq-imersao" role="dialog" aria-label="Immersion mode">
          <Mostrador progresso={progresso} restante={restante} fase={motor.fase} rotuloFase={rotuloFase} materia={materiaNome} rodando={motor.rodando} compacto />
          <div style={{ textAlign: "center" }}>
            <div className="tq-eyebrow" style={{ marginBottom: 4 }}>{materiaNome}</div>
            <div className="tq-item-meta">{horasMin(est.hojeMin)} today · {est.hojeCiclos} cycles</div>
          </div>
          <div className="tq-ctrl">
            <button className="tq-btn tq-btn-forte" onClick={alternar}>
              {motor.rodando ? <Pause size={16} /> : <Play size={16} />}{motor.rodando ? "Pause" : "Start"}
            </button>
            <button className="tq-btn tq-btn-icone" onClick={() => setImersao(false)} aria-label="Leave immersion"><X size={16} /></button>
          </div>
        </div>
      )}

      <div className="tq-avisos" aria-live="polite">
        {avisos.map((a) => <div key={a.id} className="tq-aviso">{a.texto}</div>)}
      </div>
    </div>
  );
}

/* ============================ aba: foco ============================ */

function AbaFoco(props) {
  const {
    estado, est, motor, setMotor, ajustes, nivel, rotuloFase, progresso, restante,
    materiaSel, setMateriaSel, tarefaSel, setTarefaSel, materiaNome,
    alternar, zerar, pular, pararLivre, setImersao, addTarefa, toggleTarefa,
  } = props;

  const [novaTarefa, setNovaTarefa] = useState("");
  const tarefasAbertas = estado.tarefas.filter((t) => !t.feita).slice(0, 6);

  const trocarModo = (modo) => setMotor((m) => ({
    ...m, modo, fase: "foco", rodando: false, acumulado: 0, inicioSegmento: null, inicioSessao: null, sessaoId: null, pausaLivre: null,
  }));

  return (
    <>
      <div className="tq-topo">
        <div>
          <div className="tq-eyebrow">Focus board</div>
          <h1 className="tq-titulo">{saudacao()} — time to mark the board.</h1>
          <p className="tq-sub">
            Cycle {motor.ciclo} of {ajustes.ciclosAteLonga} before the long break · level {nivel.nivel} · {nivel.falta - nivel.resto} XP to the next
          </p>
        </div>
        <div className="tq-modos" role="group" aria-label="Timer mode">
          <button data-on={motor.modo === "pomodoro" ? "1" : "0"} onClick={() => trocarModo("pomodoro")}>Pomodoro</button>
          <button data-on={motor.modo === "livre" ? "1" : "0"} onClick={() => trocarModo("livre")}>{ajustes.modoLivre === "flowtime" ? "Flowtime" : "Stopwatch"}</button>
        </div>
      </div>

      <div className="tq-foco">
        <div className="tq-palco">
          <Mostrador
            progresso={progresso} restante={restante}
            fase={motor.fase} rotuloFase={rotuloFase} materia={materiaNome} rodando={motor.rodando}
          />

          <div className="tq-ctrl">
            <button className="tq-btn tq-btn-icone" onClick={zerar} aria-label="Reset" title="Reset (R)"><RotateCcw size={16} /></button>
            <button className="tq-btn tq-btn-forte" onClick={alternar}>
              {motor.rodando ? <Pause size={17} /> : <Play size={17} />}
              {motor.rodando ? "Pause" : motor.acumulado > 0 ? "Resume" : "Start"}
            </button>
            {motor.modo === "livre" ? (
              <button className="tq-btn tq-btn-icone" onClick={pararLivre}
                aria-label={motor.fase === "foco" ? "Finish and log" : "End break"}
                title={motor.fase === "foco" ? "Finish and log" : "End break"}>
                {motor.fase === "foco" ? <Check size={16} /> : <SkipForward size={16} />}
              </button>
            ) : (
              <button className="tq-btn tq-btn-icone" onClick={pular} aria-label="Skip phase" title="Skip phase (S)"><SkipForward size={16} /></button>
            )}
            <button className="tq-btn tq-btn-icone" onClick={() => setImersao(true)} aria-label="Immersion mode" title="Immersion (F)"><Maximize2 size={16} /></button>
          </div>

          <div className="tq-card" style={{ width: "100%", maxWidth: 460 }}>
            <div className="tq-card-h"><span>Today's cycles</span><span>{horasMin(est.hojeMin)}</span></div>
            <Risquinhos total={est.hojeCiclos} />
          </div>
        </div>

        <div className="tq-grid" style={{ gap: 16 }}>
          <div className="tq-card">
            <div className="tq-card-h">On the desk</div>
            <label className="tq-rotulo" htmlFor="tq-mat">Subject</label>
            <select id="tq-mat" className="tq-campo" value={materiaSel} onChange={(e) => setMateriaSel(e.target.value)}>
              {estado.materias.map((m) => <option key={m.id} value={m.id}>{m.nome}</option>)}
            </select>
            <div style={{ height: 12 }} />
            <label className="tq-rotulo" htmlFor="tq-tar">Task (optional)</label>
            <select id="tq-tar" className="tq-campo" value={tarefaSel} onChange={(e) => setTarefaSel(e.target.value)}>
              <option value="">None</option>
              {estado.tarefas.filter((t) => !t.feita).map((t) => <option key={t.id} value={t.id}>{t.titulo}</option>)}
            </select>
          </div>

          <div className="tq-card">
            <div className="tq-card-h"><span>Daily goal</span><span>{horasMin(est.hojeMin)} / {horasMin(ajustes.metaDiaria)}</span></div>
            <Barra valor={est.hojeMin} meta={ajustes.metaDiaria} />
            <div style={{ height: 16 }} />
            <div className="tq-card-h" style={{ marginBottom: 8 }}><span>Weekly goal</span><span>{horasMin(est.semanaMin)} / {horasMin(ajustes.metaSemanal)}</span></div>
            <Barra valor={est.semanaMin} meta={ajustes.metaSemanal} />
          </div>

          <div className="tq-card">
            <div className="tq-card-h">Quick list</div>
            <div className="tq-linha-campo">
              <input
                className="tq-campo" placeholder="Write a task" value={novaTarefa}
                onChange={(e) => setNovaTarefa(e.target.value)}
                onKeyDown={(e) => { if (e.key === "Enter" && novaTarefa.trim()) { addTarefa(novaTarefa.trim(), materiaSel, 1); setNovaTarefa(""); } }}
              />
              <button className="tq-btn tq-btn-icone" onClick={() => { if (novaTarefa.trim()) { addTarefa(novaTarefa.trim(), materiaSel, 1); setNovaTarefa(""); } }} aria-label="Add task"><Plus size={15} /></button>
            </div>
            <div style={{ marginTop: 6 }}>
              {tarefasAbertas.length === 0 && <div className="tq-vazio" style={{ padding: "18px 0" }}>No open tasks. Write the first one above.</div>}
              {tarefasAbertas.map((t) => (
                <div className="tq-linha-item" key={t.id}>
                  <button className="tq-check" onClick={() => toggleTarefa(t.id)} aria-label={`Finish ${t.titulo}`} />
                  <span className="tq-item-nome">{t.titulo}</span>
                  <span className="tq-item-meta">{t.feitos || 0}/{t.estimativa || 1}</span>
                </div>
              ))}
            </div>
          </div>

          <div className="tq-grid tq-g2">
            <div className="tq-card">
              <div className="tq-num" style={{ color: "var(--ocre)" }}>{est.seq}</div>
              <div className="tq-num-lbl"><Flame size={11} style={{ verticalAlign: -1 }} /> day streak</div>
            </div>
            <div className="tq-card">
              <div className="tq-num">{horasMin(est.totalMin)}</div>
              <div className="tq-num-lbl">total logged</div>
            </div>
          </div>
        </div>
      </div>
    </>
  );
}

function saudacao() {
  const h = new Date().getHours();
  if (h < 5) return "Late night";
  if (h < 12) return "Good morning";
  if (h < 18) return "Good afternoon";
  return "Good evening";
}

/* ============================ aba: plano ============================ */

function AbaPlano({ estado, est, addMateria, delMateria, addTarefa, toggleTarefa, delTarefa }) {
  const [nome, setNome] = useState("");
  const [titulo, setTitulo] = useState("");
  const [mat, setMat] = useState(estado.materias[0]?.id || "");
  const [estimativa, setEstimativa] = useState(2);
  const [verFeitas, setVerFeitas] = useState(false);

  const tarefas = estado.tarefas.filter((t) => (verFeitas ? t.feita : !t.feita));
  const corDe = (id) => (estado.materias.find((m) => m.id === id) || {}).cor || "var(--giz-3)";

  return (
    <>
      <div className="tq-topo">
        <div>
          <div className="tq-eyebrow">Study plan</div>
          <h1 className="tq-titulo">Subjects and tasks</h1>
          <p className="tq-sub">What you track here becomes the slice the charts and the log use.</p>
        </div>
      </div>

      <div className="tq-grid tq-g2">
        <div className="tq-card">
          <div className="tq-card-h">Subjects</div>
          <div className="tq-linha-campo">
            <input className="tq-campo" placeholder="Subject name" value={nome}
              onChange={(e) => setNome(e.target.value)}
              onKeyDown={(e) => { if (e.key === "Enter" && nome.trim()) { addMateria(nome.trim()); setNome(""); } }} />
            <button className="tq-btn tq-btn-icone" onClick={() => { if (nome.trim()) { addMateria(nome.trim()); setNome(""); } }} aria-label="Add subject"><Plus size={15} /></button>
          </div>
          <div style={{ marginTop: 8 }}>
            {estado.materias.map((m) => (
              <div className="tq-linha-item" key={m.id}>
                <span className="tq-pino" style={{ background: m.cor }} />
                <span className="tq-item-nome">{m.nome}</span>
                <span className="tq-item-meta">{horasMin(est.porMateria.get(m.id) || 0)}</span>
                <button className="tq-x" onClick={() => delMateria(m.id)} aria-label={`Remove ${m.nome}`}><Trash2 size={14} /></button>
              </div>
            ))}
            {estado.materias.length === 0 && <div className="tq-vazio"><strong>No subjects yet</strong>Create one to split your time by topic.</div>}
          </div>
        </div>

        <div className="tq-card">
          <div className="tq-card-h">
            <span>Tasks</span>
            <button className="tq-btn tq-btn-mini" onClick={() => setVerFeitas((v) => !v)}>{verFeitas ? "show open" : "show done"}</button>
          </div>
          <div className="tq-linha-campo" style={{ marginBottom: 8 }}>
            <input className="tq-campo" placeholder="Describe the task" value={titulo}
              onChange={(e) => setTitulo(e.target.value)}
              onKeyDown={(e) => { if (e.key === "Enter" && titulo.trim()) { addTarefa(titulo.trim(), mat, estimativa); setTitulo(""); } }} />
          </div>
          <div className="tq-linha-campo">
            <select className="tq-campo" value={mat} onChange={(e) => setMat(e.target.value)} aria-label="Task subject">
              {estado.materias.map((m) => <option key={m.id} value={m.id}>{m.nome}</option>)}
            </select>
            <Passo valor={estimativa} aoMudar={setEstimativa} min={1} max={16} sufixo="×" />
            <button className="tq-btn tq-btn-icone" onClick={() => { if (titulo.trim()) { addTarefa(titulo.trim(), mat, estimativa); setTitulo(""); } }} aria-label="Add task"><Plus size={15} /></button>
          </div>
          <div style={{ marginTop: 10 }}>
            {tarefas.map((t) => (
              <div className={`tq-linha-item${t.feita ? " tq-feito" : ""}`} key={t.id}>
                <button className="tq-check" onClick={() => toggleTarefa(t.id)} aria-label="Toggle done">{t.feita && <Check size={12} />}</button>
                <span className="tq-pino" style={{ background: corDe(t.materiaId) }} />
                <span className="tq-item-nome">{t.titulo}</span>
                <span className="tq-item-meta">{t.feitos || 0}/{t.estimativa || 1}</span>
                <button className="tq-x" onClick={() => delTarefa(t.id)} aria-label="Delete task"><Trash2 size={14} /></button>
              </div>
            ))}
            {tarefas.length === 0 && (
              <div className="tq-vazio">
                <strong>{verFeitas ? "Nothing finished yet" : "List is clear"}</strong>
                {verFeitas ? "Closed tasks show up here." : "Write what has to get done today."}
              </div>
            )}
          </div>
        </div>
      </div>

      <div style={{ height: 16 }} />
      <div className="tq-card">
        <div className="tq-card-h">Time by subject</div>
        {estado.materias.map((m) => {
          const min = est.porMateria.get(m.id) || 0;
          const pct = est.totalMin ? (min / est.totalMin) * 100 : 0;
          return (
            <div key={m.id} style={{ marginBottom: 14 }}>
              <div style={{ display: "flex", justifyContent: "space-between", fontSize: 12.5, marginBottom: 6 }}>
                <span>{m.nome}</span>
                <span className="tq-item-meta">{horasMin(min)} · {pct.toFixed(0)}%</span>
              </div>
              <div className="tq-trilho"><div className="tq-preench" style={{ width: `${pct}%`, background: m.cor }} /></div>
            </div>
          );
        })}
        {est.totalMin === 0 && <div className="tq-vazio"><strong>No data yet</strong>Finish a focus session and the chart fills in.</div>}
      </div>
    </>
  );
}

/* ============================ aba: sessões ============================ */

function AbaSessoes({ estado, delSessao, setNota }) {
  const [filtro, setFiltro] = useState("");
  const [editando, setEditando] = useState(null);
  const [rascunho, setRascunho] = useState("");

  const nomeDe = (id) => (estado.materias.find((m) => m.id === id) || {}).nome || "No subject";
  const corDe = (id) => (estado.materias.find((m) => m.id === id) || {}).cor || "var(--giz-3)";

  const lista = estado.sessoes.filter((s) => (filtro ? s.materiaId === filtro : true)).slice(0, 300);
  const grupos = useMemo(() => {
    const g = new Map();
    for (const s of lista) {
      const k = chaveDia(new Date(s.inicio));
      if (!g.has(k)) g.set(k, []);
      g.get(k).push(s);
    }
    return [...g.entries()];
  }, [lista]);

  return (
    <>
      <div className="tq-topo">
        <div>
          <div className="tq-eyebrow">Log</div>
          <h1 className="tq-titulo">Recorded sessions</h1>
          <p className="tq-sub">{estado.sessoes.length} records · note what worked and what stalled.</p>
        </div>
        <select className="tq-campo" style={{ maxWidth: 200 }} value={filtro} onChange={(e) => setFiltro(e.target.value)} aria-label="Filter by subject">
          <option value="">All subjects</option>
          {estado.materias.map((m) => <option key={m.id} value={m.id}>{m.nome}</option>)}
        </select>
      </div>

      {grupos.length === 0 && (
        <div className="tq-card"><div className="tq-vazio"><strong>Nothing logged yet</strong>Run one focus cycle and it shows up here right away.</div></div>
      )}

      {grupos.map(([dia, itens]) => {
        const total = itens.reduce((a, s) => a + s.minutos, 0);
        const d = new Date(dia + "T00:00:00");
        return (
          <div className="tq-card" key={dia} style={{ marginBottom: 14 }}>
            <div className="tq-card-h">
              <span>{DIAS_CURTOS[d.getDay()]} · {String(d.getDate()).padStart(2, "0")}/{String(d.getMonth() + 1).padStart(2, "0")}/{d.getFullYear()}</span>
              <span>{horasMin(total)} · {itens.length} sessions</span>
            </div>
            {itens.map((s) => (
              <div key={s.id}>
                <div className="tq-linha-item">
                  <span className="tq-pino" style={{ background: corDe(s.materiaId) }} />
                  <span className="tq-item-nome">
                    {nomeDe(s.materiaId)}
                    {!s.completa && <span className="tq-item-meta"> · partial</span>}
                    {s.nota && <span className="tq-item-meta"> · {s.nota}</span>}
                  </span>
                  <span className="tq-item-meta">{dataCurta(s.inicio)}</span>
                  <span className="tq-item-meta" style={{ minWidth: 54, textAlign: "right" }}>{horasMin(s.minutos)}</span>
                  <button className="tq-x" onClick={() => { setEditando(s.id); setRascunho(s.nota || ""); }} aria-label="Add note"><Pencil size={13} /></button>
                  <button className="tq-x" onClick={() => delSessao(s.id)} aria-label="Delete session"><Trash2 size={13} /></button>
                </div>
                {editando === s.id && (
                  <div className="tq-linha-campo" style={{ padding: "6px 0 12px" }}>
                    <input className="tq-campo" autoFocus placeholder="What happened in this session?" value={rascunho}
                      onChange={(e) => setRascunho(e.target.value)}
                      onKeyDown={(e) => { if (e.key === "Enter") { setNota(s.id, rascunho); setEditando(null); } if (e.key === "Escape") setEditando(null); }} />
                    <button className="tq-btn tq-btn-mini" onClick={() => { setNota(s.id, rascunho); setEditando(null); }}>Save</button>
                  </div>
                )}
              </div>
            ))}
          </div>
        );
      })}
    </>
  );
}

/* ============================ aba: números ============================ */

function AbaNumeros({ estado, est, ajustes, xp, avisar }) {
  const max14 = Math.max(60, ...est.dias14.map((d) => d.min));
  const maxMapa = Math.max(60, ...est.mapa.flat().map((c) => c.min));
  const maxSem = Math.max(1, ...est.porSemanaDia.map((x) => (x.dias ? x.soma / x.dias : 0)));

  return (
    <>
      <div className="tq-topo">
        <div>
          <div className="tq-eyebrow">Reading the data</div>
          <h1 className="tq-titulo">Numbers</h1>
          <p className="tq-sub">{horasMin(est.mediaSessao)} per session on average, across {est.diasAtivos} days with study.</p>
        </div>
      </div>

      <PainelRetro estado={estado} est={est} ajustes={ajustes} avisar={avisar} />
      <div style={{ height: 16 }} />
      <div className="tq-grid tq-g4">
        <div className="tq-card"><div className="tq-num">{horasMin(est.totalMin)}</div><div className="tq-num-lbl">total time</div></div>
        <div className="tq-card"><div className="tq-num">{est.totalSessoes}</div><div className="tq-num-lbl">cycles closed</div></div>
        <div className="tq-card"><div className="tq-num" style={{ color: "var(--ocre)" }}>{est.seq}</div><div className="tq-num-lbl">current streak</div></div>
        <div className="tq-card"><div className="tq-num">{est.melhorSeq}</div><div className="tq-num-lbl">best streak</div></div>
      </div>

      <div style={{ height: 16 }} />
      <div className="tq-card">
        <div className="tq-card-h"><span>Last 14 days</span><span>goal {horasMin(ajustes.metaDiaria)}/day</span></div>
        <div className="tq-barras">
          {est.dias14.map((d) => (
            <div className="tq-barra-col" key={d.k} title={`${d.k}: ${horasMin(d.min)}`}>
              <span className="tq-barra-lbl">{d.min ? Math.round(d.min) : ""}</span>
              <div className="tq-barra" data-hoje={d.hoje ? "1" : "0"} style={{ height: `${(d.min / max14) * 100}%` }} />
              <span className="tq-barra-lbl">{d.rot}</span>
            </div>
          ))}
        </div>
      </div>

      <div style={{ height: 16 }} />
      <div className="tq-grid tq-g2">
        <div className="tq-card">
          <div className="tq-card-h"><span>20-week map</span><span>{est.diasAtivos} days marked</span></div>
          <div className="tq-mapa">
            {est.mapa.map((col, i) => (
              <div className="tq-mapa-col" key={i}>
                {col.map((c) => (
                  <div key={c.k} className="tq-cel" title={c.futuro ? undefined : `${c.k}: ${horasMin(c.min)}`}
                    style={c.futuro
                      ? { visibility: "hidden" }
                      : c.min ? { background: "var(--ocre)", opacity: 0.25 + 0.75 * Math.min(1, c.min / maxMapa) } : undefined} />
                ))}
              </div>
            ))}
          </div>
          <div className="tq-legenda"><span>less</span>
            {[0.2, 0.45, 0.7, 1].map((o) => <span key={o} className="tq-cel" style={{ background: "var(--ocre)", opacity: o }} />)}
            <span>more</span>
          </div>
        </div>

        <div className="tq-card">
          <div className="tq-card-h">Average by weekday</div>
          {est.porSemanaDia.map((x, i) => {
            const media = x.dias ? x.soma / x.dias : 0;
            return (
              <div key={i} style={{ marginBottom: 11 }}>
                <div style={{ display: "flex", justifyContent: "space-between", fontSize: 12, marginBottom: 5 }}>
                  <span style={{ textTransform: "capitalize" }}>{DIAS_CURTOS[i]}</span>
                  <span className="tq-item-meta">{horasMin(media)}</span>
                </div>
                <div className="tq-trilho"><div className="tq-preench" style={{ width: `${(media / maxSem) * 100}%` }} /></div>
              </div>
            );
          })}
        </div>
      </div>

      <div style={{ height: 16 }} />
      <div className="tq-grid tq-g3">
        <div className="tq-card">
          <div className="tq-num">{est.melhorDiaK ? horasMin(est.melhorDiaMin) : "—"}</div>
          <div className="tq-num-lbl">best day {est.melhorDiaK ? `(${est.melhorDiaK.split("-").reverse().slice(0, 2).join("/")})` : ""}</div>
        </div>
        <div className="tq-card"><div className="tq-num">{est.maxSessoesDia}</div><div className="tq-num-lbl">most cycles in one day</div></div>
        <div className="tq-card"><div className="tq-num">{xp}</div><div className="tq-num-lbl">XP earned</div></div>
      </div>
    </>
  );
}

/* ============================ aba: medalhas ============================ */

function AbaMedalhas({ estado, est, nivel, xp }) {
  const ganhas = CONQUISTAS.filter((c) => estado.conquistas.includes(c.id)).length;
  const pct = (nivel.resto / nivel.falta) * 100;
  return (
    <>
      <div className="tq-topo">
        <div>
          <div className="tq-eyebrow">Progress</div>
          <h1 className="tq-titulo">Board badges</h1>
          <p className="tq-sub">{ganhas} of {CONQUISTAS.length} earned.</p>
        </div>
      </div>

      <div className="tq-card" style={{ marginBottom: 18 }}>
        <div className="tq-card-h"><span>Level {nivel.nivel}</span><span>{nivel.resto} / {nivel.falta} XP</span></div>
        <div className="tq-trilho"><div className="tq-preench" style={{ width: `${pct}%` }} /></div>
        <div className="tq-sub" style={{ marginTop: 10 }}>
          1 XP per focused minute, 20 per closed cycle, 50 per badge. Total: {xp} XP over {horasMin(est.totalMin)} of study.
        </div>
      </div>

      <div className="tq-grid tq-g3">
        {CONQUISTAS.map((c) => (
          <div className="tq-medalha" key={c.id} data-on={estado.conquistas.includes(c.id) ? "1" : "0"}>
            <div className="tq-medalha-ic">{c.icone}</div>
            <div>
              <div className="tq-medalha-t">{c.titulo}</div>
              <div className="tq-medalha-d">{c.desc}</div>
            </div>
          </div>
        ))}
      </div>
    </>
  );
}

/* ============================ aba: ajustes ============================ */

function AbaAjustes({ ajustes, setAjuste, exportar, exportarCSV, importar, setEstado, avisar, estado, telaAcesa, sinc, sincronizar }) {
  const arquivoRef = useRef(null);
  const [confirmar, setConfirmar] = useState(false);

  return (
    <>
      <div className="tq-topo">
        <div>
          <div className="tq-eyebrow">Setup</div>
          <h1 className="tq-titulo">Settings</h1>
          <p className="tq-sub">Everything saves on its own and comes back on any device signed in to your account.</p>
        </div>
      </div>

      <div className="tq-grid tq-g2">
        <div className="tq-card">
          <div className="tq-card-h">Cycle lengths</div>
          {[
            ["foco", "Focus", 1, 180],
            ["curta", "Short break", 1, 60],
            ["longa", "Long break", 1, 90],
            ["ciclosAteLonga", "Cycles before the long break", 2, 12],
          ].map(([chave, rot, min, max]) => (
            <div className="tq-switch" key={chave}>
              <div className="tq-switch-txt">{rot}</div>
              <Passo valor={ajustes[chave]} aoMudar={(v) => setAjuste(chave, v)} min={min} max={max} sufixo={chave === "ciclosAteLonga" ? "" : " min"} />
            </div>
          ))}
        </div>

        <div className="tq-card">
          <div className="tq-card-h">Behavior</div>
          <Chave titulo="Start breaks on their own" sub="The break begins the moment focus ends." on={ajustes.iniciarPausas} aoMudar={(v) => setAjuste("iniciarPausas", v)} />
          <Chave titulo="Start focus on its own" sub="Rolls into the next cycle without asking." on={ajustes.iniciarFoco} aoMudar={(v) => setAjuste("iniciarFoco", v)} />
          <Chave titulo="Sound alert" sub="Plays at the end of each phase." on={ajustes.som} aoMudar={(v) => setAjuste("som", v)} />
          <Chave titulo="Ticking" sub="A quiet beat every second while the timer runs." on={ajustes.tique} aoMudar={(v) => setAjuste("tique", v)} />
          <Chave
            titulo="Flowtime break in free mode"
            sub="When you stop, it opens a break of about a fifth of the time focused: up to 25 min → 5, 25–50 → 8, 50–90 → 10, above that → 15."
            on={ajustes.modoLivre === "flowtime"} aoMudar={(v) => setAjuste("modoLivre", v ? "flowtime" : "cronometro")} />
          <Chave
            titulo="Keep the screen on during focus"
            sub={telaAcesa === "ativa" ? "On right now — the screen stays awake while focus runs."
              : telaAcesa === "negada" ? "This browser blocked the request. No effect here."
              : telaAcesa === "indisponivel" ? "This browser does not support the feature."
              : "Applies while a focus session is running."}
            on={ajustes.manterTela} aoMudar={(v) => setAjuste("manterTela", v)} />
          <div className="tq-switch">
            <div>
              <div className="tq-switch-txt">Volume</div>
              <div className="tq-switch-sub">{Math.round(ajustes.volume * 100)}%</div>
            </div>
            <div style={{ display: "flex", alignItems: "center", gap: 8 }}>
              {ajustes.volume > 0 ? <Volume2 size={15} /> : <VolumeX size={15} />}
              <input type="range" min="0" max="1" step="0.05" value={ajustes.volume} onChange={(e) => setAjuste("volume", Number(e.target.value))} aria-label="Volume" />
            </div>
          </div>
        </div>

        <div className="tq-card">
          <div className="tq-card-h">Goals</div>
          <div className="tq-switch">
            <div><div className="tq-switch-txt"><Target size={13} style={{ verticalAlign: -2 }} /> Daily goal</div><div className="tq-switch-sub">{horasMin(ajustes.metaDiaria)}</div></div>
            <input className="tq-campo" style={{ width: 110 }} type="number" min="10" max="960" step="10"
              value={ajustes.metaDiaria} onChange={(e) => setAjuste("metaDiaria", Number(e.target.value) || 0)} aria-label="Daily goal in minutes" />
          </div>
          <div className="tq-switch">
            <div><div className="tq-switch-txt"><BookOpen size={13} style={{ verticalAlign: -2 }} /> Weekly goal</div><div className="tq-switch-sub">{horasMin(ajustes.metaSemanal)}</div></div>
            <input className="tq-campo" style={{ width: 110 }} type="number" min="30" max="6000" step="30"
              value={ajustes.metaSemanal} onChange={(e) => setAjuste("metaSemanal", Number(e.target.value) || 0)} aria-label="Weekly goal in minutes" />
          </div>
        </div>

        <div className="tq-card">
          <div className="tq-card-h">
            <span>Your data</span>
            <button className="tq-btn tq-btn-mini" onClick={sincronizar}>
              <RefreshCw size={12} className={sinc.situacao === "andando" ? "tq-girar" : undefined} /> sync now
            </button>
          </div>
          <p className="tq-sub" style={{ marginTop: 0, marginBottom: 12 }}>
            {sinc.situacao === "erro"
              ? "Storage did not answer. Anything you do now stays in this tab until a sync goes through."
              : sinc.em
                ? `Last exchange with your other devices at ${new Date(sinc.em).toLocaleTimeString("en-GB", { hour: "2-digit", minute: "2-digit" })}. Sessions, tasks and cards merge by id, and whatever you delete on one device stays deleted on the others.`
                : "No exchange with storage yet in this session."}
          </p>
          <p className="tq-sub" style={{ marginTop: 0, marginBottom: 14 }}>
            {estado.sessoes.length} sessions and {estado.tarefas.length} tasks stored. The backup is a JSON file you can restore right here.
          </p>
          <div style={{ display: "flex", gap: 10, flexWrap: "wrap" }}>
            <button className="tq-btn" onClick={exportar}><Download size={15} /> Backup JSON</button>
            <button className="tq-btn" onClick={exportarCSV}><Download size={15} /> Sessions as CSV</button>
            <button className="tq-btn" onClick={() => arquivoRef.current && arquivoRef.current.click()}><Upload size={15} /> Restore</button>
            <input ref={arquivoRef} type="file" accept="application/json" style={{ display: "none" }}
              onChange={(e) => { const f = e.target.files && e.target.files[0]; if (f) importar(f); e.target.value = ""; }} />
          </div>
          <div style={{ height: 18 }} />
          {!confirmar ? (
            <button className="tq-btn tq-btn-perigo tq-btn-mini" onClick={() => setConfirmar(true)}>Erase everything</button>
          ) : (
            <div style={{ display: "flex", gap: 10, alignItems: "center", flexWrap: "wrap" }}>
              <span className="tq-sub" style={{ margin: 0 }}>This erases sessions, tasks and badges. No way back.</span>
              <button className="tq-btn tq-btn-mini tq-btn-perigo" onClick={() => {
                setEstado({ ...ESTADO_INICIAL, criadoEm: new Date().toISOString(), ajustes: { ...ESTADO_INICIAL.ajustes, tema: ajustes.tema } });
                setConfirmar(false); avisar("Board wiped. Starting from zero.");
              }}>Confirm</button>
              <button className="tq-btn tq-btn-mini" onClick={() => setConfirmar(false)}>Cancel</button>
            </div>
          )}
        </div>
      </div>
    </>
  );
}

/* ============================ selo de sincronização ============================ */

function SeloSinc({ sinc }) {
  if (sinc.situacao === "andando") return <span>syncing…</span>;
  if (sinc.situacao === "erro") return <span style={{ color: "var(--coral)" }}>storage unavailable</span>;
  if (!sinc.em) return <span>waiting</span>;
  const hora = new Date(sinc.em).toLocaleTimeString("en-GB", { hour: "2-digit", minute: "2-digit" });
  if (sinc.destino === "local") return <span>saved on this device · {hora}</span>;
  if (sinc.destino === "pendente") return <span style={{ color: "var(--ocre)" }}>offline — saved locally · {hora}</span>;
  return <span>synced across devices · {hora}</span>;
}

/* ============================ aba: revisar ============================ */

function AbaRevisar({ estado, addCartoes, revisarCartao, delCartao, avisar }) {
  const cartoes = estado.cartoes || [];
  const [virado, setVirado] = useState(false);
  const [frente, setFrente] = useState("");
  const [verso, setVerso] = useState("");
  const [mat, setMat] = useState(estado.materias[0]?.id || "");
  const [tema, setTema] = useState("");
  const [quantos, setQuantos] = useState(6);
  const [gerando, setGerando] = useState(false);
  const [verBaralho, setVerBaralho] = useState(false);

  const fila = useMemo(
    () => cartoes.filter((c) => (c.proximo || 0) <= Date.now()).sort((a, b) => (a.proximo || 0) - (b.proximo || 0)),
    [cartoes]
  );
  const atual = fila[0];
  const nomeDe = (id) => (estado.materias.find((m) => m.id === id) || {}).nome || "no subject";
  const corDe = (id) => (estado.materias.find((m) => m.id === id) || {}).cor || "var(--giz-3)";

  const responder = (nota) => {
    if (!atual) return;
    revisarCartao(atual.id, nota);
    setVirado(false);
  };

  const gerar = async () => {
    if (!tema.trim() || gerando) return;
    setGerando(true);
    try {
      const texto = await chamarClaude(
        `You write study flashcards in English.\n\n` +
        `Topic: ${tema.trim()}\nSubject: ${nomeDe(mat)}\nHow many: ${quantos}\n\n` +
        `Write ${quantos} active-recall cards. The front must be a direct, specific question that forces retrieval ` +
        `rather than recognition. The back answers in two sentences at most. No yes/no questions.\n\n` +
        `Reply with a JSON array ONLY, no code fences and no text before or after, in the format ` +
        `[{"frente":"...","verso":"..."}]`,
        2000
      );
      const lista = extrairJSON(texto);
      const bons = lista
        .filter((c) => c && c.frente && c.verso)
        .slice(0, 20)
        .map((c) => ({ frente: String(c.frente).trim(), verso: String(c.verso).trim(), materiaId: mat }));
      if (!bons.length) throw new Error("vazio");
      addCartoes(bons);
      setTema("");
      avisar(`${bons.length} cards added to the deck.`);
    } catch (e) {
      avisar(e && e.message === "sem-proxy"
        ? "Card generation needs the Claude proxy deployed. Writing your own works fine."
        : "Could not generate the cards right now. Try again or write one yourself.");
    } finally {
      setGerando(false);
    }
  };

  return (
    <>
      <div className="tq-topo">
        <div>
          <div className="tq-eyebrow">Spaced repetition</div>
          <h1 className="tq-titulo">Review</h1>
          <p className="tq-sub">
            {cartoes.length} cards in the deck · {fila.length} due now. The interval grows with every correct answer (SM-2).
          </p>
        </div>
        <button className="tq-btn tq-btn-mini" onClick={() => setVerBaralho((v) => !v)}>
          {verBaralho ? "back to review" : "view deck"}
        </button>
      </div>

      {!verBaralho && (
        <div className="tq-grid tq-g2" style={{ alignItems: "start" }}>
          <div className="tq-grid" style={{ gap: 14 }}>
            {atual ? (
              <>
                <div className="tq-cartao">
                  <div className="tq-eyebrow" style={{ margin: 0, color: corDe(atual.materiaId) }}>{nomeDe(atual.materiaId)}</div>
                  <div className="tq-cartao-frente">{atual.frente}</div>
                  {virado && <div className="tq-cartao-verso">{atual.verso}</div>}
                </div>
                {!virado ? (
                  <button className="tq-btn tq-btn-forte" style={{ justifyContent: "center" }} onClick={() => setVirado(true)}>
                    Show answer
                  </button>
                ) : (
                  <div className="tq-notas">
                    <button className="tq-btn" onClick={() => responder(0)} style={{ color: "var(--coral)" }}>Again</button>
                    <button className="tq-btn" onClick={() => responder(3)}>Hard</button>
                    <button className="tq-btn" onClick={() => responder(4)}>Good</button>
                    <button className="tq-btn" onClick={() => responder(5)} style={{ color: "var(--menta)" }}>Easy</button>
                  </div>
                )}
                <div className="tq-item-meta" style={{ textAlign: "center" }}>
                  {fila.length} left · the next interval grows with your answer
                </div>
              </>
            ) : (
              <div className="tq-card">
                <div className="tq-vazio">
                  <strong>{cartoes.length ? "Nothing due right now" : "Empty deck"}</strong>
                  {cartoes.length
                    ? "The next cards come back on their own when the date arrives."
                    : "Make cards from what you just studied — spaced review is what makes it stick."}
                </div>
              </div>
            )}
          </div>

          <div className="tq-grid" style={{ gap: 16 }}>
            <div className="tq-card">
              <div className="tq-card-h"><span><Sparkles size={12} style={{ verticalAlign: -2 }} /> Generate cards</span></div>
              <p className="tq-sub" style={{ marginTop: 0, marginBottom: 12 }}>
                Describe the topic and Claude writes the questions. Read them before you trust them: the deck is yours.
              </p>
              <input className="tq-campo" placeholder="e.g. present perfect vs simple past" value={tema}
                onChange={(e) => setTema(e.target.value)}
                onKeyDown={(e) => { if (e.key === "Enter") gerar(); }} />
              <div style={{ height: 10 }} />
              <div className="tq-linha-campo">
                <select className="tq-campo" value={mat} onChange={(e) => setMat(e.target.value)} aria-label="Card subject">
                  {estado.materias.map((m) => <option key={m.id} value={m.id}>{m.nome}</option>)}
                </select>
                <Passo valor={quantos} aoMudar={setQuantos} min={3} max={12} sufixo="" />
              </div>
              <div style={{ height: 12 }} />
              <button className="tq-btn tq-btn-forte" style={{ width: "100%", justifyContent: "center" }} onClick={gerar} disabled={gerando || !tema.trim()}>
                {gerando ? <Loader2 size={15} className="tq-girar" /> : <Sparkles size={15} />}
                {gerando ? "Writing…" : "Generate cards"}
              </button>
            </div>

            <div className="tq-card">
              <div className="tq-card-h">Write your own</div>
              <input className="tq-campo" placeholder="Front — the question" value={frente} onChange={(e) => setFrente(e.target.value)} />
              <div style={{ height: 10 }} />
              <input className="tq-campo" placeholder="Back — the answer" value={verso} onChange={(e) => setVerso(e.target.value)} />
              <div style={{ height: 12 }} />
              <button className="tq-btn" style={{ width: "100%", justifyContent: "center" }}
                onClick={() => {
                  if (!frente.trim() || !verso.trim()) return;
                  addCartoes([{ frente: frente.trim(), verso: verso.trim(), materiaId: mat }]);
                  setFrente(""); setVerso("");
                }}>
                <Plus size={15} /> Add to deck
              </button>
            </div>
          </div>
        </div>
      )}

      {verBaralho && (
        <div className="tq-card">
          <div className="tq-card-h"><span>Full deck</span><span>{cartoes.length} cards</span></div>
          {cartoes.length === 0 && <div className="tq-vazio"><strong>No cards</strong>Go back and make the first ones.</div>}
          {cartoes.map((c) => (
            <div className="tq-linha-item" key={c.id}>
              <span className="tq-pino" style={{ background: corDe(c.materiaId) }} />
              <span className="tq-item-nome" title={c.verso}>{c.frente}</span>
              <span className="tq-item-meta">
                {(c.proximo || 0) <= Date.now()
                  ? "due"
                  : `in ${Math.max(1, Math.ceil(((c.proximo || 0) - Date.now()) / DIA_MS))}d`}
              </span>
              <button className="tq-x" onClick={() => delCartao(c.id)} aria-label="Delete card"><Trash2 size={13} /></button>
            </div>
          ))}
        </div>
      )}
    </>
  );
}

/* ============================ retrospectiva ============================ */

function PainelRetro({ estado, est, ajustes, avisar }) {
  const [texto, setTexto] = useState("");
  const [pensando, setPensando] = useState(false);

  const pedir = async () => {
    if (pensando) return;
    setPensando(true);
    try {
      const porMateria = estado.materias
        .map((m) => `${m.nome}: ${Math.round(est.porMateria.get(m.id) || 0)} min`)
        .join("; ");
      const ultimos = est.dias14.map((d) => `${d.rot} ${Math.round(d.min)}`).join(", ");
      const semana = est.porSemanaDia
        .map((x, i) => `${DIAS_CURTOS[i]} ${x.dias ? Math.round(x.soma / x.dias) : 0}`)
        .join(", ");
      const horas = {};
      for (const s of estado.sessoes.slice(0, 200)) {
        const h = new Date(s.inicio).getHours();
        const faixa = h < 6 ? "late night" : h < 12 ? "morning" : h < 18 ? "afternoon" : "evening";
        horas[faixa] = (horas[faixa] || 0) + s.minutos;
      }
      const resposta = await chamarClaude(
        `Look at these study numbers and answer in English, in 180 words at most, ` +
        `with no generic praise and no long numbered lists.\n\n` +
        `Minutes per day over the last 14 days: ${ultimos}\n` +
        `Average per weekday: ${semana}\n` +
        `Minutes per subject: ${porMateria}\n` +
        `Minutes per part of the day: ${Object.entries(horas).map(([k, v]) => `${k} ${v}`).join(", ")}\n` +
        `Daily goal: ${ajustes.metaDiaria} min. Current streak: ${est.seq} days. Average session: ${est.mediaSessao} min.\n\n` +
        `Say what the numbers actually show — patterns, imbalances, weak days — and end with two concrete changes ` +
        `for next week. If there is too little data, say so instead of inventing a trend.`,
        900
      );
      setTexto(resposta);
    } catch (e) {
      avisar(e && e.message === "sem-proxy"
        ? "The retrospective needs the Claude proxy deployed. The charts above work without it."
        : "The analysis did not come through. Try again in a moment.");
    } finally {
      setPensando(false);
    }
  };

  return (
    <div className="tq-card">
      <div className="tq-card-h">
        <span><Sparkles size={12} style={{ verticalAlign: -2 }} /> Retrospective</span>
        <button className="tq-btn tq-btn-mini" onClick={pedir} disabled={pensando || est.totalSessoes === 0}>
          {pensando ? <Loader2 size={12} className="tq-girar" /> : <RefreshCw size={12} />}
          {pensando ? "reading the numbers" : texto ? "redo" : "analyze"}
        </button>
      </div>
      {texto
        ? <div className="tq-coach">{texto}</div>
        : <p className="tq-sub" style={{ margin: 0 }}>
            {est.totalSessoes === 0
              ? "Close a few sessions and reading the patterns becomes possible."
              : "Sends your aggregate numbers (minutes per day, per subject and per part of the day) to Claude and returns a short read with two practical changes."}
          </p>}
    </div>
  );
}
