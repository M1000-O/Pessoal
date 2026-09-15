import React, { useState, useEffect, useMemo, useRef, useCallback } from "react";
import {
  Plus, ArrowLeft, ArrowRight, X, Trash2, Pencil, Check,
  ShoppingCart, Car, Home, Zap, HeartPulse, Gamepad2, UtensilsCrossed,
  GraduationCap, Repeat, CircleDashed, Wallet, Briefcase, Undo2,
  Target, CalendarClock, Receipt, PieChart, Settings, Download,
  TrendingUp, TrendingDown, AlertTriangle, Search, PiggyBank, Upload
} from "lucide-react";
import { ler as lerArmazenado, gravar as gravarArmazenado, destinoAtual } from "../lib/nuvem.js";
import { mesclarFinancas, assinaturaFinancas } from "../lib/fusaoFinancas.js";

/* ------------------------------------------------------------------ */
/* utilidades                                                          */
/* ------------------------------------------------------------------ */

const BRL = (n) =>
  new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" }).format(n || 0);

const BRLcurto = (n) => {
  const a = Math.abs(n);
  if (a >= 1000000) return "R$ " + (n / 1000000).toFixed(1).replace(".", ",") + "M";
  if (a >= 1000) return "R$ " + (n / 1000).toFixed(1).replace(".", ",") + "k";
  return "R$ " + Math.round(n);
};

const MESES = ["Janeiro","Fevereiro","Março","Abril","Maio","Junho","Julho","Agosto","Setembro","Outubro","Novembro","Dezembro"];
const MESES_CURTO = ["jan","fev","mar","abr","mai","jun","jul","ago","set","out","nov","dez"];
const DIAS_SEM = ["Domingo","Segunda","Terça","Quarta","Quinta","Sexta","Sábado"];

const hojeISO = () => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
};
const chaveMes = (ano, mes) => `${ano}-${String(mes + 1).padStart(2, "0")}`;
const parseISO = (s) => {
  const [a, m, d] = s.split("-").map(Number);
  return new Date(a, m - 1, d);
};
const diasNoMes = (ano, mes) => new Date(ano, mes + 1, 0).getDate();
const uid = () => Math.random().toString(36).slice(2, 10) + Date.now().toString(36).slice(-4);

const ICONES = {
  ShoppingCart, Car, Home, Zap, HeartPulse, Gamepad2, UtensilsCrossed,
  GraduationCap, Repeat, CircleDashed, Wallet, Briefcase, Undo2, PiggyBank
};
const Icone = ({ nome, size = 16, style }) => {
  const C = ICONES[nome] || CircleDashed;
  return <C size={size} style={style} strokeWidth={1.8} />;
};

const FORMAS = ["Pix", "Débito", "Crédito", "Dinheiro", "Boleto", "Transferência"];

/* ------------------------------------------------------------------ */
/* estado inicial                                                      */
/* ------------------------------------------------------------------ */

const CATS_PADRAO = [
  { id: "c1", nome: "Mercado",     tipo: "saida",   icone: "ShoppingCart",     cor: "#D9A441", limite: 0 },
  { id: "c2", nome: "Transporte",  tipo: "saida",   icone: "Car",              cor: "#7FA9C9", limite: 0 },
  { id: "c3", nome: "Moradia",     tipo: "saida",   icone: "Home",             cor: "#B08968", limite: 0 },
  { id: "c4", nome: "Contas",      tipo: "saida",   icone: "Zap",              cor: "#C99A6E", limite: 0 },
  { id: "c5", nome: "Saúde",       tipo: "saida",   icone: "HeartPulse",       cor: "#CF8489", limite: 0 },
  { id: "c6", nome: "Lazer",       tipo: "saida",   icone: "Gamepad2",         cor: "#9B8FC4", limite: 0 },
  { id: "c7", nome: "Comer fora",  tipo: "saida",   icone: "UtensilsCrossed",  cor: "#E2705A", limite: 0 },
  { id: "c8", nome: "Educação",    tipo: "saida",   icone: "GraduationCap",    cor: "#6FA8A0", limite: 0 },
  { id: "c9", nome: "Assinaturas", tipo: "saida",   icone: "Repeat",           cor: "#A88BB0", limite: 0 },
  { id: "c10", nome: "Outros",     tipo: "saida",   icone: "CircleDashed",     cor: "#8E8172", limite: 0 },
  { id: "e1", nome: "Salário",     tipo: "entrada", icone: "Wallet",           cor: "#6FBF8B", limite: 0 },
  { id: "e2", nome: "Extra",       tipo: "entrada", icone: "Briefcase",        cor: "#87C7A1", limite: 0 },
  { id: "e3", nome: "Reembolso",   tipo: "entrada", icone: "Undo2",            cor: "#9FCFB4", limite: 0 },
];

const ESTADO_VAZIO = {
  versao: 2,
  criadoEm: new Date().toISOString(),
  lancamentos: [],
  categorias: CATS_PADRAO,
  fixas: [],
  metas: [],
  pagas: {},
  config: { orcamento: 0 },
  configEm: 0,
  removidos: { lancamentos: [], categorias: [], fixas: [], metas: [] },
};

/* ------------------------------------------------------------------ */
/* CSS                                                                 */
/* ------------------------------------------------------------------ */

const CSS = `
.cx * { box-sizing: border-box; }
.cx {
  --ink: #0B0F17;
  --sup: #131A26;
  --sup2: #1B2330;
  --linha: rgba(255,255,255,0.08);
  --brass: #E9B45C;
  --sage: #57C98C;
  --clay: #F0785C;
  --osso: #E8EEF7;
  --mudo: #93A1B5;
  --ease: cubic-bezier(.16,1,.3,1);

  --disp: 'Space Grotesk', 'Trebuchet MS', sans-serif;
  --corpo: 'Inter', system-ui, sans-serif;
  --mono: 'JetBrains Mono', ui-monospace, Menlo, monospace;

  background:
    radial-gradient(80% 50% at 100% 0%, rgba(233,180,92,0.07), transparent 60%),
    radial-gradient(70% 45% at 0% 100%, rgba(87,201,140,0.05), transparent 60%),
    var(--ink);
  color: var(--osso);
  font-family: var(--corpo);
  min-height: 100vh;
  -webkit-font-smoothing: antialiased;
}
.cx button { font-family: inherit; cursor: pointer; border: none; background: none; color: inherit; }
.cx input, .cx select, .cx textarea { font-family: inherit; }
.cx :focus-visible { outline: 2px solid var(--brass); outline-offset: 2px; border-radius: 4px; }

.wrap { max-width: 720px; margin: 0 auto; padding: 0 16px 120px; }

/* cabeçalho -------------------------------------------------------- */
.topo {
  position: sticky; top: 0; z-index: 20;
  background: linear-gradient(var(--ink) 78%, transparent);
  padding: 14px 0 12px;
}
.topo-linha { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.marca { font-family: var(--disp); font-weight: 800; font-size: 19px; letter-spacing: -0.03em; }
.marca span { color: var(--brass); }
.navmes { display: flex; align-items: center; gap: 2px; }
.navmes button { padding: 7px; border-radius: 8px; color: var(--mudo); display: flex; }
.navmes button:hover { background: var(--sup2); color: var(--osso); }
.navmes .rot {
  font-family: var(--mono); font-size: 12.5px; letter-spacing: 0.06em;
  text-transform: uppercase; min-width: 108px; text-align: center; color: var(--osso);
  padding: 6px 4px; border-radius: 8px;
}
.navmes .rot:hover { background: var(--sup2); }

/* ritmo — elemento assinatura -------------------------------------- */
.ritmo {
  background: var(--sup); border: 1px solid var(--linha);
  border-radius: 16px; padding: 18px 18px 16px; margin-top: 4px;
  position: relative; overflow: hidden;
}
.ritmo::after {
  content: ''; position: absolute; inset: 0; pointer-events: none;
  background: radial-gradient(120% 80% at 100% 0%, rgba(233,180,92,0.10), transparent 60%);
}
.olho {
  font-family: var(--mono); font-size: 10px; letter-spacing: 0.18em;
  text-transform: uppercase; color: var(--mudo);
}
.ritmo-valor {
  font-family: var(--mono); font-weight: 600; font-size: 34px;
  letter-spacing: -0.02em; margin: 6px 0 2px; line-height: 1;
}
.ritmo-sub { font-size: 13px; color: var(--mudo); line-height: 1.45; }
.ritmo-sub b { color: var(--osso); font-weight: 600; }

.trilhos { margin-top: 16px; display: grid; gap: 9px; }
.trilho-rot {
  display: flex; justify-content: space-between; align-items: baseline;
  font-size: 11px; color: var(--mudo); margin-bottom: 4px;
  font-family: var(--mono); letter-spacing: 0.04em;
}
.trilho { height: 7px; background: var(--sup2); border-radius: 99px; overflow: hidden; }
.trilho i { display: block; height: 100%; border-radius: 99px; transition: width .5s cubic-bezier(.22,1,.36,1); }

.veredito {
  margin-top: 14px; padding-top: 13px; border-top: 1px dashed var(--linha);
  display: flex; align-items: flex-start; gap: 9px; font-size: 13px; line-height: 1.45;
}
.veredito b { font-family: var(--mono); font-weight: 600; }

/* tiles ------------------------------------------------------------ */
.tiles { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-top: 10px; }
.tile {
  background: var(--sup); border: 1px solid var(--linha);
  border-radius: 13px; padding: 12px 12px 11px;
}
.tile .rot { font-family: var(--mono); font-size: 9.5px; letter-spacing: 0.14em; text-transform: uppercase; color: var(--mudo); }
.tile .val { font-family: var(--mono); font-weight: 600; font-size: 16px; margin-top: 6px; letter-spacing: -0.01em; }

/* abas ------------------------------------------------------------- */
.abas {
  position: fixed; left: 0; right: 0; bottom: 0; z-index: 30;
  background: rgba(11,15,23,0.86); backdrop-filter: blur(16px); -webkit-backdrop-filter: blur(16px);
  border-top: 1px solid var(--linha);
  padding: 8px 8px calc(8px + env(safe-area-inset-bottom));
}
.abas-in { max-width: 720px; margin: 0 auto; display: grid; grid-template-columns: repeat(5, 1fr); gap: 2px; }
.aba {
  display: flex; flex-direction: column; align-items: center; gap: 4px;
  padding: 7px 2px; border-radius: 10px; color: var(--mudo);
  font-size: 10px; letter-spacing: 0.02em; transition: color .18s, background .18s;
}
.aba.on { color: var(--brass); background: var(--sup); }

/* botão flutuante -------------------------------------------------- */
.fab {
  position: fixed; right: max(16px, calc(50vw - 344px));
  bottom: calc(74px + env(safe-area-inset-bottom)); z-index: 31;
  width: 54px; height: 54px; border-radius: 50%;
  background: var(--brass); color: #0B0F17;
  display: flex; align-items: center; justify-content: center;
  box-shadow: 0 8px 22px rgba(233,180,92,0.28);
  transition: transform .16s;
}
.fab:hover { transform: translateY(-2px) scale(1.03); }
.fab:active { transform: scale(.95); }

/* cartões / listas ------------------------------------------------- */
.secao { margin-top: 22px; }
.secao-tit {
  display: flex; align-items: center; justify-content: space-between;
  font-family: var(--disp); font-weight: 700; font-size: 15px;
  letter-spacing: -0.01em; margin-bottom: 10px;
}
.card { background: var(--sup); border: 1px solid var(--linha); border-radius: 14px; overflow: hidden; }
.card + .card { margin-top: 8px; }

.dia-rot {
  display: flex; justify-content: space-between; align-items: baseline;
  font-family: var(--mono); font-size: 10.5px; letter-spacing: 0.12em;
  text-transform: uppercase; color: var(--mudo); padding: 14px 4px 6px;
}
.linha-l {
  display: flex; align-items: center; gap: 11px; padding: 11px 13px;
  border-bottom: 1px solid var(--linha); width: 100%; text-align: left;
}
.linha-l:last-child { border-bottom: none; }
.linha-l:hover { background: var(--sup2); }
.pt {
  width: 33px; height: 33px; border-radius: 9px; flex-shrink: 0;
  display: flex; align-items: center; justify-content: center;
}
.l-meio { flex: 1; min-width: 0; }
.l-nome { font-size: 14px; font-weight: 500; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.l-sub { font-size: 11.5px; color: var(--mudo); margin-top: 2px; }
.l-val { font-family: var(--mono); font-weight: 600; font-size: 14px; white-space: nowrap; }

/* barras de categoria ---------------------------------------------- */
.catbar { padding: 13px; border-bottom: 1px solid var(--linha); }
.catbar:last-child { border-bottom: none; }
.catbar-topo { display: flex; align-items: center; gap: 10px; margin-bottom: 9px; }
.catbar-tr { height: 6px; background: var(--sup2); border-radius: 99px; overflow: hidden; }
.catbar-tr i { display: block; height: 100%; border-radius: 99px; transition: width .5s cubic-bezier(.22,1,.36,1); }
.catbar-pe { display: flex; justify-content: space-between; font-family: var(--mono); font-size: 10.5px; color: var(--mudo); margin-top: 6px; }

/* donut ------------------------------------------------------------ */
.donut-bloco { display: flex; gap: 18px; align-items: center; padding: 16px 14px; flex-wrap: wrap; }
.donut-leg { flex: 1; min-width: 180px; display: grid; gap: 7px; }
.leg-l { display: flex; align-items: center; gap: 8px; font-size: 12.5px; }
.leg-p { width: 9px; height: 9px; border-radius: 3px; flex-shrink: 0; }
.leg-n { flex: 1; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.leg-v { font-family: var(--mono); font-size: 11.5px; color: var(--mudo); }

/* histórico -------------------------------------------------------- */
.hist { display: flex; align-items: flex-end; gap: 10px; padding: 18px 14px 12px; height: 168px; }
.hist-col { flex: 1; display: flex; flex-direction: column; align-items: center; gap: 6px; height: 100%; justify-content: flex-end; }
.hist-par { display: flex; gap: 3px; align-items: flex-end; height: 100%; width: 100%; justify-content: center; }
.hist-b { width: 11px; border-radius: 3px 3px 0 0; transition: height .5s cubic-bezier(.22,1,.36,1); min-height: 2px; }
.hist-rot { font-family: var(--mono); font-size: 9.5px; color: var(--mudo); text-transform: uppercase; letter-spacing: 0.06em; }

/* modal ------------------------------------------------------------ */
.fundo {
  position: fixed; inset: 0; z-index: 50; background: rgba(4,6,10,0.72);
  backdrop-filter: blur(5px); -webkit-backdrop-filter: blur(5px); display: flex; align-items: flex-end; justify-content: center;
  animation: fade .18s ease;
}
@keyframes fade { from { opacity: 0 } }
@keyframes sobe { from { transform: translateY(22px); opacity: 0 } }
.folha {
  background: var(--sup); width: 100%; max-width: 560px;
  border-radius: 20px 20px 0 0; border: 1px solid var(--linha); border-bottom: none;
  max-height: 92vh; overflow-y: auto; animation: sobe .26s cubic-bezier(.22,1,.36,1);
  padding: 0 18px calc(24px + env(safe-area-inset-bottom));
}
@media (min-width: 640px) {
  .fundo { align-items: center; }
  .folha { border-radius: 20px; border-bottom: 1px solid var(--linha); }
}
.folha-topo {
  position: sticky; top: 0; background: var(--sup); padding: 17px 0 13px;
  display: flex; align-items: center; justify-content: space-between; z-index: 2;
  font-family: var(--disp); font-weight: 700; font-size: 17px; letter-spacing: -0.01em;
}
.folha-topo button { color: var(--mudo); padding: 5px; border-radius: 8px; display: flex; }
.folha-topo button:hover { background: var(--sup2); color: var(--osso); }

/* formulário ------------------------------------------------------- */
.campo { margin-bottom: 14px; }
.campo > label {
  display: block; font-family: var(--mono); font-size: 10px; letter-spacing: 0.14em;
  text-transform: uppercase; color: var(--mudo); margin-bottom: 7px;
}
.ent {
  width: 100%; background: var(--ink); border: 1px solid var(--linha);
  border-radius: 10px; padding: 11px 13px; color: var(--osso); font-size: 15px;
}
.ent:focus { border-color: var(--brass); outline: none; }
.ent::placeholder { color: #5C6B80; }
select.ent { appearance: none; background-image: linear-gradient(45deg, transparent 50%, #93A1B5 50%), linear-gradient(135deg, #93A1B5 50%, transparent 50%); background-position: calc(100% - 17px) 50%, calc(100% - 12px) 50%; background-size: 5px 5px, 5px 5px; background-repeat: no-repeat; padding-right: 34px; }

.valor-ent {
  font-family: var(--mono); font-weight: 600; font-size: 30px; text-align: center;
  padding: 14px; letter-spacing: -0.01em;
}
.segm { display: grid; grid-template-columns: 1fr 1fr; gap: 6px; background: var(--ink); padding: 4px; border-radius: 12px; border: 1px solid var(--linha); }
.segm button { padding: 10px; border-radius: 9px; font-size: 13.5px; font-weight: 500; color: var(--mudo); transition: .16s; }
.segm button.on-s { background: rgba(240,120,92,0.14); color: var(--clay); }
.segm button.on-e { background: rgba(87,201,140,0.14); color: var(--sage); }

.chips { display: flex; flex-wrap: wrap; gap: 6px; }
.chip {
  display: flex; align-items: center; gap: 6px; padding: 8px 11px;
  border-radius: 99px; border: 1px solid var(--linha); background: var(--ink);
  font-size: 12.5px; color: var(--mudo); transition: .16s;
}
.chip.on { color: var(--osso); }

.btn {
  width: 100%; padding: 14px; border-radius: 12px; background: var(--brass);
  color: #0B0F17; font-weight: 600; font-size: 15px; margin-top: 6px;
  transition: filter .16s;
}
.btn:hover { filter: brightness(1.07); }
.btn:disabled { opacity: .35; cursor: not-allowed; }
.btn-sec { background: var(--sup2); color: var(--osso); border: 1px solid var(--linha); }
.btn-per { background: transparent; color: var(--clay); border: 1px solid var(--linha); }

.mini {
  padding: 8px 13px; border-radius: 9px; background: var(--sup2);
  border: 1px solid var(--linha); font-size: 12.5px; font-weight: 500;
  display: inline-flex; align-items: center; gap: 6px;
}
.mini:hover { border-color: var(--brass); }
.mini.pago { background: rgba(87,201,140,0.12); border-color: transparent; color: var(--sage); }

/* vazio ------------------------------------------------------------ */
.vazio { text-align: center; padding: 44px 20px; }
.vazio h3 { font-family: var(--disp); font-weight: 700; font-size: 17px; margin: 0 0 7px; letter-spacing: -0.01em; }
.vazio p { color: var(--mudo); font-size: 13.5px; line-height: 1.55; margin: 0 auto 18px; max-width: 300px; }

.busca { display: flex; align-items: center; gap: 9px; background: var(--sup); border: 1px solid var(--linha); border-radius: 11px; padding: 0 13px; }
.busca input { flex: 1; background: none; border: none; padding: 11px 0; color: var(--osso); font-size: 14px; outline: none; }

.tag {
  font-family: var(--mono); font-size: 9.5px; letter-spacing: 0.1em; text-transform: uppercase;
  padding: 3px 7px; border-radius: 5px; background: var(--sup2); color: var(--mudo);
}
.tag.al { background: rgba(240,120,92,0.15); color: var(--clay); }
.tag.ok { background: rgba(87,201,140,0.13); color: var(--sage); }
.tag.pr { background: rgba(233,180,92,0.14); color: var(--brass); }

/* ---------- movimento ---------- */
@keyframes cx-in { from { opacity: 0; transform: translateY(14px); } }
@keyframes cx-fade { from { opacity: 0; } }
@keyframes cx-pop { from { opacity: 0; transform: scale(.6) translateY(10px); } }
.ritmo { animation: cx-in .5s var(--ease) both; }
.tiles { animation: cx-in .5s var(--ease) .06s both; }
.tile { transition: transform .18s var(--ease), border-color .18s; }
.tile:hover { transform: translateY(-2px); border-color: rgba(255,255,255,0.14); }
.secao { animation: cx-in .5s var(--ease) both; }
.secao:nth-of-type(2) { animation-delay: .08s; }
.secao:nth-of-type(3) { animation-delay: .13s; }
.secao:nth-of-type(4) { animation-delay: .18s; }
.busca, .chips { animation: cx-in .45s var(--ease) both; }
.linha-l { transition: background .16s ease, padding-left .16s ease; }
.linha-l:hover { padding-left: 16px; }
.mini { transition: border-color .16s, background .16s, transform .12s; }
.mini:active { transform: scale(.95); }
.chip { transition: color .16s, border-color .16s, background .16s, transform .12s; }
.chip:active { transform: scale(.96); }
.btn { transition: filter .16s, transform .12s, box-shadow .2s; box-shadow: 0 10px 24px -14px rgba(233,180,92,.9); }
.btn:hover:not(:disabled) { transform: translateY(-1px); }
.btn:active:not(:disabled) { transform: scale(.99); }
.fab { animation: cx-pop .42s var(--ease) both; }
.aba { position: relative; }
.aba::after { content:""; position:absolute; top:2px; left:50%; width:0; height:3px; border-radius:3px;
  background: var(--brass); transform: translateX(-50%); transition: width .24s var(--ease); }
.aba.on::after { width: 22px; }
.ritmo-valor { animation: cx-fade .6s ease .1s both; }
.ent { transition: border-color .18s, box-shadow .18s; }
.ent:focus { box-shadow: 0 0 0 3px rgba(233,180,92,.14); }

@media (prefers-reduced-motion: reduce) {
  .cx *, .cx *::before, .cx *::after { animation-duration: .01ms !important; animation-iteration-count: 1 !important; transition-duration: .01ms !important; }
}
`;

/* ------------------------------------------------------------------ */
/* app                                                                 */
/* ------------------------------------------------------------------ */

const CHAVE = "painel:financas";
const APP = "financas";

export default function Financas() {
  const [dados, setDados] = useState(ESTADO_VAZIO);
  const [carregando, setCarregando] = useState(true);
  const [aba, setAba] = useState("inicio");
  const agora = new Date();
  const [ano, setAno] = useState(agora.getFullYear());
  const [mes, setMes] = useState(agora.getMonth());
  const [modal, setModal] = useState(null);
  const [busca, setBusca] = useState("");
  const [filtro, setFiltro] = useState("todos");

  /* ---------- sincronização (mesmo motor da seção Estudo, fatia "financas") ---------- */
  const dadosRef = useRef(dados); dadosRef.current = dados;
  const sincronizando = useRef(false);
  const [sinc, setSinc] = useState({ situacao: "inicial", em: null, destino: "pendente" });

  const sincronizar = useCallback(async () => {
    if (sincronizando.current) return;
    sincronizando.current = true;
    setSinc((v) => ({ ...v, situacao: "andando" }));
    try {
      const remoto = await lerArmazenado(CHAVE, APP, mesclarFinancas);
      const base = dadosRef.current;
      const juntos = mesclarFinancas(base, remoto || {});
      if (assinaturaFinancas(juntos) !== assinaturaFinancas(base)) { dadosRef.current = juntos; setDados(juntos); }
      const r = await gravarArmazenado(CHAVE, APP, juntos, mesclarFinancas, assinaturaFinancas);
      setSinc({ situacao: "ok", em: Date.now(), destino: r.destino || destinoAtual(APP) });
    } catch {
      setSinc((v) => ({ ...v, situacao: "erro" }));
    } finally {
      sincronizando.current = false;
    }
  }, []);

  useEffect(() => {
    let vivo = true;
    (async () => {
      await sincronizar();
      if (vivo) setCarregando(false);
    })();
    return () => { vivo = false; };
  }, [sincronizar]);

  useEffect(() => {
    if (carregando) return;
    const id = setTimeout(() => { sincronizar(); }, 900);
    return () => clearTimeout(id);
  }, [dados, carregando, sincronizar]);

  useEffect(() => {
    if (carregando) return;
    const aoVoltar = () => { if (document.visibilityState === "visible") sincronizar(); };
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

  /* ---------------- derivados ---------------- */
  const mk = chaveMes(ano, mes);
  const ehMesAtual = ano === agora.getFullYear() && mes === agora.getMonth();
  const totalDias = diasNoMes(ano, mes);
  const diaCorte = ehMesAtual ? agora.getDate() : (parseISO(mk + "-01") > agora ? 0 : totalDias);

  const doMes = useMemo(
    () => dados.lancamentos.filter((l) => l.data.startsWith(mk)),
    [dados.lancamentos, mk]
  );

  const entradas = useMemo(() => doMes.filter(l => l.tipo === "entrada").reduce((s, l) => s + l.valor, 0), [doMes]);
  const saidas = useMemo(() => doMes.filter(l => l.tipo === "saida").reduce((s, l) => s + l.valor, 0), [doMes]);
  const saldo = entradas - saidas;

  const somaLimites = dados.categorias.reduce((s, c) => s + (c.limite || 0), 0);
  const orcamento = dados.config.orcamento > 0 ? dados.config.orcamento : (somaLimites > 0 ? somaLimites : entradas);

  const porCategoria = useMemo(() => {
    const m = {};
    doMes.filter(l => l.tipo === "saida").forEach(l => { m[l.cat] = (m[l.cat] || 0) + l.valor; });
    return dados.categorias
      .filter(c => c.tipo === "saida")
      .map(c => ({ ...c, gasto: m[c.id] || 0 }))
      .filter(c => c.gasto > 0 || c.limite > 0)
      .sort((a, b) => b.gasto - a.gasto);
  }, [doMes, dados.categorias]);

  const historico = useMemo(() => {
    const out = [];
    for (let i = 5; i >= 0; i--) {
      const d = new Date(ano, mes - i, 1);
      const k = chaveMes(d.getFullYear(), d.getMonth());
      const ls = dados.lancamentos.filter(l => l.data.startsWith(k));
      out.push({
        rot: MESES_CURTO[d.getMonth()],
        ent: ls.filter(l => l.tipo === "entrada").reduce((s, l) => s + l.valor, 0),
        sai: ls.filter(l => l.tipo === "saida").reduce((s, l) => s + l.valor, 0),
      });
    }
    return out;
  }, [dados.lancamentos, ano, mes]);

  /* ---------------- ações ---------------- */
  const apagar = (chave, id) => setDados((d) => ({
    ...d,
    [chave]: d[chave].filter((x) => x.id !== id),
    removidos: { ...d.removidos, [chave]: [...new Set([...(d.removidos?.[chave] || []), id])] },
  }));

  const salvarLanc = (l) => {
    setDados(d => ({
      ...d,
      lancamentos: l.id
        ? d.lancamentos.map(x => (x.id === l.id ? { ...l, mudadoEm: Date.now() } : x))
        : [...d.lancamentos, { ...l, id: uid(), mudadoEm: Date.now() }],
    }));
    setModal(null);
  };
  const apagarLanc = (id) => { apagar("lancamentos", id); setModal(null); };
  const salvarCat = (c) => {
    setDados(d => ({
      ...d,
      categorias: c.id
        ? d.categorias.map(x => (x.id === c.id ? { ...c, mudadoEm: Date.now() } : x))
        : [...d.categorias, { ...c, id: uid(), mudadoEm: Date.now() }],
    }));
    setModal(null);
  };
  const apagarCat = (id) => {
    const agora = Date.now();
    setDados(d => ({
      ...d,
      categorias: d.categorias.filter(x => x.id !== id),
      lancamentos: d.lancamentos.map(l => (l.cat === id ? { ...l, cat: "c10", mudadoEm: agora } : l)),
      removidos: { ...d.removidos, categorias: [...new Set([...(d.removidos?.categorias || []), id])] },
    }));
    setModal(null);
  };
  const salvarFixa = (f) => {
    setDados(d => ({
      ...d,
      fixas: f.id
        ? d.fixas.map(x => (x.id === f.id ? { ...f, mudadoEm: Date.now() } : x))
        : [...d.fixas, { ...f, id: uid(), mudadoEm: Date.now() }],
    }));
    setModal(null);
  };
  const apagarFixa = (id) => { apagar("fixas", id); setModal(null); };
  const pagarFixa = (f) => {
    const k = `${f.id}:${mk}`;
    const dia = String(Math.min(f.dia, totalDias)).padStart(2, "0");
    setDados(d => ({
      ...d,
      pagas: { ...d.pagas, [k]: true },
      lancamentos: [...d.lancamentos, {
        id: uid(), tipo: f.tipo || "saida", valor: f.valor, cat: f.cat,
        desc: f.nome, data: `${mk}-${dia}`, forma: f.forma || "Boleto", fixa: f.id, mudadoEm: Date.now(),
      }],
    }));
  };
  const desfazerFixa = (f) => {
    const k = `${f.id}:${mk}`;
    setDados(d => {
      const p = { ...d.pagas }; delete p[k];
      const alvo = d.lancamentos.find(l => l.fixa === f.id && l.data.startsWith(mk));
      return {
        ...d, pagas: p,
        lancamentos: alvo ? d.lancamentos.filter(l => l.id !== alvo.id) : d.lancamentos,
        removidos: alvo
          ? { ...d.removidos, lancamentos: [...new Set([...(d.removidos?.lancamentos || []), alvo.id])] }
          : d.removidos,
      };
    });
  };
  const salvarMeta = (m) => {
    setDados(d => ({
      ...d,
      metas: m.id
        ? d.metas.map(x => (x.id === m.id ? { ...m, mudadoEm: Date.now() } : x))
        : [...d.metas, { ...m, id: uid(), guardado: 0, mudadoEm: Date.now() }],
    }));
    setModal(null);
  };
  const apagarMeta = (id) => { apagar("metas", id); setModal(null); };
  const moverMeta = (id, v) => {
    setDados(d => ({
      ...d,
      metas: d.metas.map(m => (m.id === id ? { ...m, guardado: Math.max(0, m.guardado + v), mudadoEm: Date.now() } : m)),
    }));
  };

  const catPorId = (id) => dados.categorias.find(c => c.id === id) || { nome: "Sem categoria", cor: "#8E8172", icone: "CircleDashed" };

  const mudarMes = (n) => {
    const d = new Date(ano, mes + n, 1);
    setAno(d.getFullYear()); setMes(d.getMonth());
  };

  const exportarCSV = () => {
    const linhas = [["Data", "Tipo", "Categoria", "Descrição", "Forma", "Valor"]];
    [...dados.lancamentos].sort((a, b) => a.data.localeCompare(b.data)).forEach(l => {
      linhas.push([l.data, l.tipo === "entrada" ? "Entrada" : "Saída", catPorId(l.cat).nome, l.desc || "", l.forma || "", String(l.valor).replace(".", ",")]);
    });
    const csv = "\uFEFF" + linhas.map(r => r.map(c => `"${String(c).replace(/"/g, '""')}"`).join(";")).join("\n");
    const a = document.createElement("a");
    a.href = URL.createObjectURL(new Blob([csv], { type: "text/csv;charset=utf-8" }));
    a.download = `caixa-${hojeISO()}.csv`;
    a.click();
  };
  const exportarJSON = () => {
    const a = document.createElement("a");
    a.href = URL.createObjectURL(new Blob([JSON.stringify(dados, null, 2)], { type: "application/json" }));
    a.download = `caixa-backup-${hojeISO()}.json`;
    a.click();
  };

  if (carregando) {
    return (
      <div className="cx">
        <style>{CSS}</style>
        <div style={{ display: "flex", alignItems: "center", justifyContent: "center", minHeight: "70vh", color: "var(--mudo)", fontFamily: "var(--mono)", fontSize: 12, letterSpacing: "0.14em", textTransform: "uppercase" }}>
          abrindo o caixa…
        </div>
      </div>
    );
  }

  const abas = [
    { k: "inicio", i: TrendingUp, r: "Início" },
    { k: "extrato", i: Receipt, r: "Extrato" },
    { k: "fixas", i: CalendarClock, r: "Fixas" },
    { k: "metas", i: Target, r: "Metas" },
    { k: "ajustes", i: Settings, r: "Ajustes" },
  ];

  return (
    <div className="cx">
      <style>{CSS}</style>

      <div className="wrap">
        <header className="topo">
          <div className="topo-linha">
            <div className="marca" style={{ display: "flex", alignItems: "center", gap: 8 }}>
              Cai<span>xa</span>
              <span
                title={sinc.situacao === "andando" ? "Sincronizando…" : sinc.destino === "local" ? "Salvo neste aparelho" : sinc.destino === "nuvem" ? "Sincronizado" : "Offline — salvo localmente"}
                style={{
                  width: 6, height: 6, borderRadius: "50%",
                  background: sinc.situacao === "andando" ? "var(--brass)" : sinc.destino === "nuvem" ? "var(--sage)" : "var(--mudo)",
                  opacity: sinc.situacao === "andando" ? 1 : 0.6,
                }}
              />
            </div>
            <div className="navmes">
              <button onClick={() => mudarMes(-1)} aria-label="Mês anterior"><ArrowLeft size={16} /></button>
              <button
                className="rot"
                onClick={() => { setAno(agora.getFullYear()); setMes(agora.getMonth()); }}
                title="Voltar para o mês atual"
              >
                {MESES_CURTO[mes]} {ano}
              </button>
              <button onClick={() => mudarMes(1)} aria-label="Próximo mês"><ArrowRight size={16} /></button>
            </div>
          </div>
        </header>

        {aba === "inicio" && (
          <Inicio
            {...{ entradas, saidas, saldo, orcamento, diaCorte, totalDias, mes, ehMesAtual,
                  porCategoria, historico, doMes, catPorId, dados, mk }}
            aoAbrirLanc={(l) => setModal({ t: "lanc", d: l })}
            aoEditarCat={(c) => setModal({ t: "cat", d: c })}
            aoDefinirOrcamento={() => setModal({ t: "orcamento" })}
          />
        )}

        {aba === "extrato" && (
          <Extrato
            {...{ doMes, catPorId, busca, setBusca, filtro, setFiltro, entradas, saidas }}
            aoAbrir={(l) => setModal({ t: "lanc", d: l })}
          />
        )}

        {aba === "fixas" && (
          <Fixas
            {...{ dados, mk, totalDias, catPorId, ehMesAtual, diaCorte }}
            aoPagar={pagarFixa} aoDesfazer={desfazerFixa}
            aoAbrir={(f) => setModal({ t: "fixa", d: f })}
          />
        )}

        {aba === "metas" && (
          <Metas
            metas={dados.metas} aoMover={moverMeta}
            aoAbrir={(m) => setModal({ t: "meta", d: m })}
          />
        )}

        {aba === "ajustes" && (
          <Ajustes
            {...{ dados, exportarCSV, exportarJSON }}
            aoEditarCat={(c) => setModal({ t: "cat", d: c })}
            aoDefinirOrcamento={() => setModal({ t: "orcamento" })}
            aoImportar={(d) => setDados(d)}
          />
        )}
      </div>

      <button className="fab" onClick={() => setModal({ t: "lanc", d: null })} aria-label="Novo lançamento">
        <Plus size={25} strokeWidth={2.2} />
      </button>

      <nav className="abas">
        <div className="abas-in">
          {abas.map(a => (
            <button key={a.k} className={`aba ${aba === a.k ? "on" : ""}`} onClick={() => setAba(a.k)}>
              <a.i size={18} strokeWidth={aba === a.k ? 2.1 : 1.7} />
              {a.r}
            </button>
          ))}
        </div>
      </nav>

      {modal?.t === "lanc" && (
        <FormLancamento
          inicial={modal.d} categorias={dados.categorias} mesAberto={mk}
          aoSalvar={salvarLanc} aoApagar={apagarLanc} aoFechar={() => setModal(null)}
        />
      )}
      {modal?.t === "cat" && (
        <FormCategoria inicial={modal.d} aoSalvar={salvarCat} aoApagar={apagarCat} aoFechar={() => setModal(null)} />
      )}
      {modal?.t === "fixa" && (
        <FormFixa inicial={modal.d} categorias={dados.categorias} aoSalvar={salvarFixa} aoApagar={apagarFixa} aoFechar={() => setModal(null)} />
      )}
      {modal?.t === "meta" && (
        <FormMeta inicial={modal.d} aoSalvar={salvarMeta} aoApagar={apagarMeta} aoFechar={() => setModal(null)} />
      )}
      {modal?.t === "orcamento" && (
        <FormOrcamento
          atual={dados.config.orcamento}
          aoSalvar={(v) => { setDados(d => ({ ...d, config: { ...d.config, orcamento: v }, configEm: Date.now() })); setModal(null); }}
          aoFechar={() => setModal(null)}
        />
      )}
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* início                                                              */
/* ------------------------------------------------------------------ */

function Inicio({ entradas, saidas, saldo, orcamento, diaCorte, totalDias, mes, ehMesAtual,
                  porCategoria, historico, doMes, catPorId, dados, mk,
                  aoAbrirLanc, aoEditarCat, aoDefinirOrcamento }) {

  const pctTempo = Math.min(100, (diaCorte / totalDias) * 100);
  const pctGasto = orcamento > 0 ? Math.min(100, (saidas / orcamento) * 100) : 0;
  const projecao = diaCorte > 0 ? (saidas / diaCorte) * totalDias : 0;
  const diasRestantes = Math.max(0, totalDias - diaCorte);
  const sobra = orcamento - saidas;
  const porDia = diasRestantes > 0 ? sobra / diasRestantes : sobra;
  const adiantado = orcamento > 0 && pctGasto > pctTempo + 3;

  const recentes = [...doMes].sort((a, b) => b.data.localeCompare(a.data)).slice(0, 5);
  const semNada = dados.lancamentos.length === 0;

  return (
    <>
      {/* ASSINATURA: ritmo do mês */}
      <section className="ritmo">
        <div className="olho">Ritmo do mês</div>
        <div className="ritmo-valor" style={{ color: orcamento > 0 && adiantado ? "var(--clay)" : "var(--osso)" }}>
          {BRL(saidas)}
        </div>
        <div className="ritmo-sub">
          {diaCorte === 0
            ? <>Mês ainda não começou. Nada gasto até aqui.</>
            : orcamento > 0
              ? <>de <b>{BRL(orcamento)}</b> · dia <b>{diaCorte}</b> de {totalDias}</>
              : <>gastos em {MESES[mes].toLowerCase()} · dia <b>{diaCorte}</b> de {totalDias}</>}
        </div>

        <div className="trilhos">
          <div>
            <div className="trilho-rot"><span>MÊS DECORRIDO</span><span>{Math.round(pctTempo)}%</span></div>
            <div className="trilho"><i style={{ width: `${pctTempo}%`, background: "var(--mudo)", opacity: .5 }} /></div>
          </div>
          <div>
            <div className="trilho-rot">
              <span>ORÇAMENTO USADO</span>
              <span style={{ color: adiantado ? "var(--clay)" : "var(--sage)" }}>
                {orcamento > 0 ? Math.round((saidas / orcamento) * 100) + "%" : "—"}
              </span>
            </div>
            <div className="trilho">
              <i style={{ width: `${pctGasto}%`, background: adiantado ? "var(--clay)" : "var(--sage)" }} />
            </div>
          </div>
        </div>

        <div className="veredito">
          {orcamento <= 0 ? (
            <>
              <PieChart size={16} style={{ color: "var(--brass)", flexShrink: 0, marginTop: 1 }} />
              <span style={{ color: "var(--mudo)" }}>
                Defina um orçamento mensal e o ritmo passa a comparar o que você gastou com o quanto do mês já passou.{" "}
                <button onClick={aoDefinirOrcamento} style={{ color: "var(--brass)", fontWeight: 600, textDecoration: "underline" }}>
                  Definir agora
                </button>
              </span>
            </>
          ) : diaCorte === 0 ? (
            <>
              <CalendarClock size={16} style={{ color: "var(--brass)", flexShrink: 0, marginTop: 1 }} />
              <span style={{ color: "var(--mudo)" }}>Orçamento de <b style={{ color: "var(--osso)" }}>{BRL(orcamento)}</b> reservado para este mês.</span>
            </>
          ) : adiantado ? (
            <>
              <AlertTriangle size={16} style={{ color: "var(--clay)", flexShrink: 0, marginTop: 1 }} />
              <span style={{ color: "var(--mudo)" }}>
                Neste ritmo você fecha {MESES[mes].toLowerCase()} em <b style={{ color: "var(--clay)" }}>{BRL(projecao)}</b>
                {" — "}{BRL(projecao - orcamento)} acima do orçamento.
                {diasRestantes > 0 && <> Segure em <b style={{ color: "var(--osso)" }}>{BRL(Math.max(0, porDia))}/dia</b> nos {diasRestantes} dias que faltam.</>}
              </span>
            </>
          ) : (
            <>
              <Check size={16} style={{ color: "var(--sage)", flexShrink: 0, marginTop: 1 }} />
              <span style={{ color: "var(--mudo)" }}>
                Ritmo sob controle. Projeção de fechamento: <b style={{ color: "var(--sage)" }}>{BRL(projecao)}</b>.
                {diasRestantes > 0 && <> Você tem <b style={{ color: "var(--osso)" }}>{BRL(Math.max(0, porDia))}/dia</b> até o fim do mês.</>}
              </span>
            </>
          )}
        </div>
      </section>

      <div className="tiles">
        <div className="tile">
          <div className="rot">Entradas</div>
          <div className="val" style={{ color: "var(--sage)" }}>{BRL(entradas)}</div>
        </div>
        <div className="tile">
          <div className="rot">Saídas</div>
          <div className="val" style={{ color: "var(--clay)" }}>{BRL(saidas)}</div>
        </div>
        <div className="tile">
          <div className="rot">Sobrou</div>
          <div className="val" style={{ color: saldo >= 0 ? "var(--osso)" : "var(--clay)" }}>{BRL(saldo)}</div>
        </div>
      </div>

      {semNada && (
        <section className="secao">
          <div className="card">
            <div className="vazio">
              <h3>Comece pelo primeiro gasto</h3>
              <p>Toque no botão dourado e registre o que você gastou hoje. Em uma semana o ritmo do mês já começa a fazer sentido.</p>
              <button className="mini" onClick={() => aoAbrirLanc(null)}>
                <Plus size={15} /> Lançar agora
              </button>
            </div>
          </div>
        </section>
      )}

      {porCategoria.length > 0 && (
        <>
          <section className="secao">
            <div className="secao-tit">
              <span>Para onde o dinheiro foi</span>
              <span className="olho">{MESES_CURTO[mes]}</span>
            </div>
            <div className="card">
              <Donut itens={porCategoria.filter(c => c.gasto > 0)} total={saidas} />
            </div>
          </section>

          <section className="secao">
            <div className="secao-tit">
              <span>Limites por categoria</span>
              <span className="olho">{porCategoria.filter(c => c.limite > 0).length} com limite</span>
            </div>
            <div className="card">
              {porCategoria.map(c => {
                const pct = c.limite > 0 ? (c.gasto / c.limite) * 100 : 0;
                const estourou = c.limite > 0 && c.gasto > c.limite;
                return (
                  <div className="catbar" key={c.id}>
                    <div className="catbar-topo">
                      <div className="pt" style={{ background: c.cor + "1f", color: c.cor }}>
                        <Icone nome={c.icone} />
                      </div>
                      <div className="l-meio">
                        <div className="l-nome">{c.nome}</div>
                        <div className="l-sub">
                          {c.limite > 0
                            ? (estourou
                                ? <span style={{ color: "var(--clay)" }}>{BRL(c.gasto - c.limite)} acima do limite</span>
                                : <>restam {BRL(c.limite - c.gasto)}</>)
                            : "sem limite definido"}
                        </div>
                      </div>
                      <button className="mini" onClick={() => aoEditarCat(c)} style={{ padding: "6px 9px" }}>
                        <Pencil size={13} />
                      </button>
                    </div>
                    <div className="catbar-tr">
                      <i style={{
                        width: `${c.limite > 0 ? Math.min(100, pct) : (saidas > 0 ? (c.gasto / saidas) * 100 : 0)}%`,
                        background: estourou ? "var(--clay)" : c.cor,
                        opacity: c.limite > 0 ? 1 : 0.45,
                      }} />
                    </div>
                    <div className="catbar-pe">
                      <span>{BRL(c.gasto)}</span>
                      <span>{c.limite > 0 ? BRL(c.limite) : (saidas > 0 ? Math.round((c.gasto / saidas) * 100) + "% do mês" : "")}</span>
                    </div>
                  </div>
                );
              })}
            </div>
          </section>
        </>
      )}

      {dados.lancamentos.length > 0 && (
        <section className="secao">
          <div className="secao-tit"><span>Últimos 6 meses</span></div>
          <div className="card">
            <Historico dados={historico} />
          </div>
        </section>
      )}

      {recentes.length > 0 && (
        <section className="secao">
          <div className="secao-tit"><span>Últimos lançamentos</span></div>
          <div className="card">
            {recentes.map(l => <LinhaLanc key={l.id} l={l} cat={catPorId(l.cat)} aoAbrir={aoAbrirLanc} mostrarData />)}
          </div>
        </section>
      )}
    </>
  );
}

/* donut em SVG puro */
function Donut({ itens, total }) {
  const R = 52, ESP = 15, C = 2 * Math.PI * R;
  let off = 0;
  const arcos = itens.map(i => {
    const frac = total > 0 ? i.gasto / total : 0;
    const a = { cor: i.cor, dash: frac * C, off };
    off += frac * C;
    return a;
  });
  const maior = itens[0];

  return (
    <div className="donut-bloco">
      <div style={{ position: "relative", width: 134, height: 134, flexShrink: 0, margin: "0 auto" }}>
        <svg width="134" height="134" viewBox="0 0 134 134" style={{ transform: "rotate(-90deg)" }}>
          <circle cx="67" cy="67" r={R} fill="none" stroke="#232E3E" strokeWidth={ESP} />
          {arcos.map((a, i) => (
            <circle key={i} cx="67" cy="67" r={R} fill="none"
              stroke={a.cor} strokeWidth={ESP}
              strokeDasharray={`${a.dash} ${C - a.dash}`}
              strokeDashoffset={-a.off} />
          ))}
        </svg>
        <div style={{ position: "absolute", inset: 0, display: "flex", flexDirection: "column", alignItems: "center", justifyContent: "center" }}>
          <div style={{ fontFamily: "var(--mono)", fontSize: 9.5, letterSpacing: ".14em", color: "var(--mudo)", textTransform: "uppercase" }}>total</div>
          <div style={{ fontFamily: "var(--mono)", fontWeight: 600, fontSize: 15, marginTop: 2 }}>{BRLcurto(total)}</div>
        </div>
      </div>
      <div className="donut-leg">
        {itens.slice(0, 6).map(i => (
          <div className="leg-l" key={i.id}>
            <span className="leg-p" style={{ background: i.cor }} />
            <span className="leg-n">{i.nome}</span>
            <span className="leg-v">{BRL(i.gasto)}</span>
            <span className="leg-v" style={{ minWidth: 34, textAlign: "right" }}>
              {total > 0 ? Math.round((i.gasto / total) * 100) : 0}%
            </span>
          </div>
        ))}
        {itens.length > 6 && (
          <div className="leg-l" style={{ color: "var(--mudo)", fontSize: 11.5 }}>
            + {itens.length - 6} outras categorias
          </div>
        )}
        {maior && (
          <div style={{ marginTop: 4, paddingTop: 9, borderTop: "1px dashed var(--linha)", fontSize: 12, color: "var(--mudo)", lineHeight: 1.45 }}>
            Maior peso: <b style={{ color: "var(--osso)", fontWeight: 600 }}>{maior.nome}</b>, {total > 0 ? Math.round((maior.gasto / total) * 100) : 0}% de tudo que saiu.
          </div>
        )}
      </div>
    </div>
  );
}

function Historico({ dados }) {
  const max = Math.max(1, ...dados.map(d => Math.max(d.ent, d.sai)));
  return (
    <>
      <div className="hist">
        {dados.map((d, i) => (
          <div className="hist-col" key={i}>
            <div className="hist-par">
              <div className="hist-b" style={{ height: `${(d.ent / max) * 100}%`, background: "var(--sage)", opacity: i === dados.length - 1 ? 1 : 0.55 }} title={`Entradas: ${BRL(d.ent)}`} />
              <div className="hist-b" style={{ height: `${(d.sai / max) * 100}%`, background: "var(--clay)", opacity: i === dados.length - 1 ? 1 : 0.55 }} title={`Saídas: ${BRL(d.sai)}`} />
            </div>
            <div className="hist-rot">{d.rot}</div>
          </div>
        ))}
      </div>
      <div style={{ display: "flex", gap: 16, justifyContent: "center", paddingBottom: 14, fontSize: 11.5, color: "var(--mudo)" }}>
        <span style={{ display: "flex", alignItems: "center", gap: 6 }}><span className="leg-p" style={{ background: "var(--sage)" }} /> entradas</span>
        <span style={{ display: "flex", alignItems: "center", gap: 6 }}><span className="leg-p" style={{ background: "var(--clay)" }} /> saídas</span>
      </div>
    </>
  );
}

function LinhaLanc({ l, cat, aoAbrir, mostrarData }) {
  const d = parseISO(l.data);
  return (
    <button className="linha-l" onClick={() => aoAbrir(l)}>
      <div className="pt" style={{ background: cat.cor + "1f", color: cat.cor }}>
        <Icone nome={cat.icone} />
      </div>
      <div className="l-meio">
        <div className="l-nome">{l.desc || cat.nome}</div>
        <div className="l-sub">
          {cat.nome}{l.forma ? " · " + l.forma : ""}
          {mostrarData ? ` · ${d.getDate()}/${d.getMonth() + 1}` : ""}
        </div>
      </div>
      <div className="l-val" style={{ color: l.tipo === "entrada" ? "var(--sage)" : "var(--osso)" }}>
        {l.tipo === "entrada" ? "+" : "−"}{BRL(l.valor).replace("R$", "").trim()}
      </div>
    </button>
  );
}

/* ------------------------------------------------------------------ */
/* extrato                                                             */
/* ------------------------------------------------------------------ */

function Extrato({ doMes, catPorId, busca, setBusca, filtro, setFiltro, entradas, saidas, aoAbrir }) {
  const lista = doMes
    .filter(l => filtro === "todos" || l.tipo === filtro)
    .filter(l => {
      if (!busca.trim()) return true;
      const q = busca.toLowerCase();
      return (l.desc || "").toLowerCase().includes(q) || catPorId(l.cat).nome.toLowerCase().includes(q);
    })
    .sort((a, b) => b.data.localeCompare(a.data));

  const grupos = {};
  lista.forEach(l => { (grupos[l.data] = grupos[l.data] || []).push(l); });
  const dias = Object.keys(grupos).sort((a, b) => b.localeCompare(a));

  return (
    <>
      <div style={{ marginTop: 6 }} className="busca">
        <Search size={16} style={{ color: "var(--mudo)" }} />
        <input value={busca} onChange={e => setBusca(e.target.value)} placeholder="Buscar por descrição ou categoria" />
        {busca && <button onClick={() => setBusca("")} style={{ color: "var(--mudo)", display: "flex" }}><X size={15} /></button>}
      </div>

      <div className="chips" style={{ marginTop: 10 }}>
        {[["todos", "Tudo"], ["saida", "Saídas"], ["entrada", "Entradas"]].map(([k, r]) => (
          <button key={k} className={`chip ${filtro === k ? "on" : ""}`}
            onClick={() => setFiltro(k)}
            style={filtro === k ? { borderColor: "var(--brass)", background: "rgba(233,180,92,0.1)" } : {}}>
            {r}
          </button>
        ))}
        <span style={{ marginLeft: "auto", alignSelf: "center", fontFamily: "var(--mono)", fontSize: 11, color: "var(--mudo)" }}>
          {lista.length} {lista.length === 1 ? "lançamento" : "lançamentos"}
        </span>
      </div>

      {dias.length === 0 ? (
        <div className="card" style={{ marginTop: 16 }}>
          <div className="vazio">
            <h3>Nada por aqui</h3>
            <p>{busca ? "Nenhum lançamento bate com essa busca." : "Este mês ainda não tem lançamentos. Toque no botão dourado para registrar o primeiro."}</p>
          </div>
        </div>
      ) : dias.map(dia => {
        const d = parseISO(dia);
        const soma = grupos[dia].reduce((s, l) => s + (l.tipo === "entrada" ? l.valor : -l.valor), 0);
        return (
          <div key={dia}>
            <div className="dia-rot">
              <span>{String(d.getDate()).padStart(2, "0")} {MESES_CURTO[d.getMonth()]} · {DIAS_SEM[d.getDay()]}</span>
              <span style={{ color: soma >= 0 ? "var(--sage)" : "var(--mudo)" }}>
                {soma >= 0 ? "+" : "−"}{BRL(Math.abs(soma)).replace("R$", "").trim()}
              </span>
            </div>
            <div className="card">
              {grupos[dia].map(l => <LinhaLanc key={l.id} l={l} cat={catPorId(l.cat)} aoAbrir={aoAbrir} />)}
            </div>
          </div>
        );
      })}
    </>
  );
}

/* ------------------------------------------------------------------ */
/* fixas                                                               */
/* ------------------------------------------------------------------ */

function Fixas({ dados, mk, totalDias, catPorId, ehMesAtual, diaCorte, aoPagar, aoDesfazer, aoAbrir }) {
  const lista = [...dados.fixas].sort((a, b) => a.dia - b.dia);
  const totalMes = lista.reduce((s, f) => s + f.valor, 0);
  const pago = lista.filter(f => dados.pagas[`${f.id}:${mk}`]).reduce((s, f) => s + f.valor, 0);

  return (
    <>
      <div className="tiles" style={{ marginTop: 6, gridTemplateColumns: "1fr 1fr" }}>
        <div className="tile">
          <div className="rot">Compromisso do mês</div>
          <div className="val">{BRL(totalMes)}</div>
        </div>
        <div className="tile">
          <div className="rot">Ainda em aberto</div>
          <div className="val" style={{ color: totalMes - pago > 0 ? "var(--brass)" : "var(--sage)" }}>{BRL(totalMes - pago)}</div>
        </div>
      </div>

      <section className="secao">
        <div className="secao-tit">
          <span>Contas fixas</span>
          <button className="mini" onClick={() => aoAbrir(null)}><Plus size={14} /> Nova</button>
        </div>

        {lista.length === 0 ? (
          <div className="card">
            <div className="vazio">
              <h3>Cadastre o que se repete</h3>
              <p>Aluguel, internet, assinaturas, financiamento. Uma vez cadastrado, todo mês aparece aqui e some com um toque quando você paga.</p>
              <button className="mini" onClick={() => aoAbrir(null)}><Plus size={15} /> Cadastrar conta fixa</button>
            </div>
          </div>
        ) : (
          <div className="card">
            {lista.map(f => {
              const cat = catPorId(f.cat);
              const pg = !!dados.pagas[`${f.id}:${mk}`];
              const dia = Math.min(f.dia, totalDias);
              const atrasada = !pg && ehMesAtual && diaCorte > dia;
              const perto = !pg && ehMesAtual && dia - diaCorte >= 0 && dia - diaCorte <= 3;
              return (
                <div className="linha-l" key={f.id} style={{ opacity: pg ? 0.6 : 1 }}>
                  <div className="pt" style={{ background: cat.cor + "1f", color: cat.cor }}>
                    <Icone nome={cat.icone} />
                  </div>
                  <div className="l-meio">
                    <div className="l-nome" style={{ textDecoration: pg ? "line-through" : "none" }}>{f.nome}</div>
                    <div className="l-sub" style={{ display: "flex", alignItems: "center", gap: 6, flexWrap: "wrap" }}>
                      <span>dia {dia} · {BRL(f.valor)}</span>
                      {pg && <span className="tag ok">pago</span>}
                      {atrasada && <span className="tag al">atrasada</span>}
                      {perto && <span className="tag pr">vence já</span>}
                    </div>
                  </div>
                  <div style={{ display: "flex", gap: 5, flexShrink: 0 }}>
                    <button className="mini" onClick={() => aoAbrir(f)} style={{ padding: "7px 9px" }}><Pencil size={13} /></button>
                    {pg
                      ? <button className="mini pago" onClick={() => aoDesfazer(f)}><Undo2 size={13} /></button>
                      : <button className="mini" onClick={() => aoPagar(f)}><Check size={13} /> Pagar</button>}
                  </div>
                </div>
              );
            })}
          </div>
        )}
        {lista.length > 0 && (
          <p style={{ color: "var(--mudo)", fontSize: 12, marginTop: 10, lineHeight: 1.5 }}>
            Marcar como paga cria o lançamento no extrato automaticamente, no dia do vencimento.
          </p>
        )}
      </section>
    </>
  );
}

/* ------------------------------------------------------------------ */
/* metas                                                               */
/* ------------------------------------------------------------------ */

function Metas({ metas, aoMover, aoAbrir }) {
  const [aberta, setAberta] = useState(null);
  const [valor, setValor] = useState("");

  const mover = (id, sinal) => {
    const v = parseFloat(valor.replace(",", "."));
    if (!v || v <= 0) return;
    aoMover(id, sinal * v);
    setValor(""); setAberta(null);
  };

  return (
    <section className="secao" style={{ marginTop: 6 }}>
      <div className="secao-tit">
        <span>Metas de reserva</span>
        <button className="mini" onClick={() => aoAbrir(null)}><Plus size={14} /> Nova</button>
      </div>

      {metas.length === 0 ? (
        <div className="card">
          <div className="vazio">
            <h3>Dê nome ao dinheiro guardado</h3>
            <p>Reserva de emergência, troca do carro, viagem. Quando o dinheiro tem destino, ele resiste melhor ao mês.</p>
            <button className="mini" onClick={() => aoAbrir(null)}><Target size={15} /> Criar primeira meta</button>
          </div>
        </div>
      ) : metas.map(m => {
        const pct = m.alvo > 0 ? Math.min(100, (m.guardado / m.alvo) * 100) : 0;
        const falta = Math.max(0, m.alvo - m.guardado);
        const completa = m.guardado >= m.alvo && m.alvo > 0;
        return (
          <div className="card" key={m.id} style={{ marginBottom: 8 }}>
            <div style={{ padding: 15 }}>
              <div style={{ display: "flex", alignItems: "flex-start", gap: 11, marginBottom: 12 }}>
                <div className="pt" style={{ background: (m.cor || "#D9A441") + "1f", color: m.cor || "#D9A441", width: 36, height: 36 }}>
                  {completa ? <Check size={17} /> : <Target size={17} strokeWidth={1.8} />}
                </div>
                <div className="l-meio">
                  <div className="l-nome" style={{ fontSize: 15 }}>{m.nome}</div>
                  <div className="l-sub">
                    {completa ? <span style={{ color: "var(--sage)" }}>Meta alcançada</span> : <>faltam {BRL(falta)}</>}
                    {m.prazo ? ` · até ${MESES_CURTO[parseISO(m.prazo + "-01").getMonth()]}/${m.prazo.slice(2, 4)}` : ""}
                  </div>
                </div>
                <button className="mini" onClick={() => aoAbrir(m)} style={{ padding: "7px 9px" }}><Pencil size={13} /></button>
              </div>

              <div className="catbar-tr" style={{ height: 8 }}>
                <i style={{ width: `${pct}%`, background: completa ? "var(--sage)" : (m.cor || "var(--brass)") }} />
              </div>
              <div className="catbar-pe" style={{ fontSize: 11.5 }}>
                <span style={{ color: "var(--osso)" }}>{BRL(m.guardado)}</span>
                <span>{BRL(m.alvo)} · {Math.round(pct)}%</span>
              </div>

              {aberta === m.id ? (
                <div style={{ display: "flex", gap: 6, marginTop: 13 }}>
                  <input className="ent" inputMode="decimal" autoFocus value={valor}
                    onChange={e => setValor(e.target.value)} placeholder="0,00"
                    style={{ fontFamily: "var(--mono)", padding: "10px 12px" }} />
                  <button className="mini" onClick={() => mover(m.id, 1)} style={{ color: "var(--sage)" }}>Guardar</button>
                  <button className="mini" onClick={() => mover(m.id, -1)} style={{ color: "var(--clay)" }}>Tirar</button>
                  <button className="mini" onClick={() => { setAberta(null); setValor(""); }}><X size={14} /></button>
                </div>
              ) : (
                <button className="mini" style={{ marginTop: 13 }} onClick={() => setAberta(m.id)}>
                  <PiggyBank size={14} /> Movimentar
                </button>
              )}
            </div>
          </div>
        );
      })}
    </section>
  );
}

/* ------------------------------------------------------------------ */
/* ajustes                                                             */
/* ------------------------------------------------------------------ */

function Ajustes({ dados, exportarCSV, exportarJSON, aoEditarCat, aoDefinirOrcamento, aoImportar }) {
  const arquivo = useRef(null);

  const importar = (e) => {
    const f = e.target.files?.[0];
    if (!f) return;
    const r = new FileReader();
    r.onload = () => {
      try {
        const d = JSON.parse(r.result);
        if (!Array.isArray(d.lancamentos)) throw new Error();
        aoImportar({ ...ESTADO_VAZIO, ...d, config: { ...ESTADO_VAZIO.config, ...(d.config || {}) } });
      } catch {
        alert("Arquivo não reconhecido. Use um backup gerado pelo próprio Caixa.");
      }
    };
    r.readAsText(f);
    e.target.value = "";
  };

  return (
    <>
      <section className="secao" style={{ marginTop: 6 }}>
        <div className="secao-tit"><span>Orçamento</span></div>
        <div className="card">
          <button className="linha-l" onClick={aoDefinirOrcamento}>
            <div className="pt" style={{ background: "rgba(233,180,92,0.13)", color: "var(--brass)" }}><PieChart size={16} /></div>
            <div className="l-meio">
              <div className="l-nome">Teto de gastos do mês</div>
              <div className="l-sub">
                {dados.config.orcamento > 0
                  ? `${BRL(dados.config.orcamento)} por mês`
                  : "Somando os limites das categorias"}
              </div>
            </div>
            <ArrowRight size={15} style={{ color: "var(--mudo)" }} />
          </button>
        </div>
      </section>

      <section className="secao">
        <div className="secao-tit">
          <span>Categorias</span>
          <button className="mini" onClick={() => aoEditarCat(null)}><Plus size={14} /> Nova</button>
        </div>
        <div className="card">
          {dados.categorias.map(c => (
            <button className="linha-l" key={c.id} onClick={() => aoEditarCat(c)}>
              <div className="pt" style={{ background: c.cor + "1f", color: c.cor }}><Icone nome={c.icone} /></div>
              <div className="l-meio">
                <div className="l-nome">{c.nome}</div>
                <div className="l-sub">
                  {c.tipo === "entrada" ? "entrada" : (c.limite > 0 ? `limite de ${BRL(c.limite)}` : "saída, sem limite")}
                </div>
              </div>
              <Pencil size={14} style={{ color: "var(--mudo)" }} />
            </button>
          ))}
        </div>
      </section>

      <section className="secao">
        <div className="secao-tit"><span>Seus dados</span></div>
        <div className="card">
          <button className="linha-l" onClick={exportarCSV}>
            <div className="pt" style={{ background: "var(--sup2)", color: "var(--osso)" }}><Download size={16} /></div>
            <div className="l-meio">
              <div className="l-nome">Baixar planilha (CSV)</div>
              <div className="l-sub">Abre direto no Excel ou Google Planilhas</div>
            </div>
          </button>
          <button className="linha-l" onClick={exportarJSON}>
            <div className="pt" style={{ background: "var(--sup2)", color: "var(--osso)" }}><Download size={16} /></div>
            <div className="l-meio">
              <div className="l-nome">Salvar backup completo</div>
              <div className="l-sub">Arquivo com tudo: lançamentos, fixas e metas</div>
            </div>
          </button>
          <button className="linha-l" onClick={() => arquivo.current?.click()}>
            <div className="pt" style={{ background: "var(--sup2)", color: "var(--osso)" }}><Upload size={16} /></div>
            <div className="l-meio">
              <div className="l-nome">Restaurar backup</div>
              <div className="l-sub">Substitui tudo que está aqui pelo arquivo escolhido</div>
            </div>
          </button>
          <input ref={arquivo} type="file" accept=".json" onChange={importar} style={{ display: "none" }} />
        </div>
        <p style={{ color: "var(--mudo)", fontSize: 12, marginTop: 12, lineHeight: 1.55 }}>
          {dados.lancamentos.length} lançamentos guardados. Os dados ficam salvos automaticamente e voltam quando você reabre o app.
        </p>
      </section>
    </>
  );
}

/* ------------------------------------------------------------------ */
/* formulários                                                         */
/* ------------------------------------------------------------------ */

function Folha({ titulo, aoFechar, children }) {
  useEffect(() => {
    const h = (e) => e.key === "Escape" && aoFechar();
    window.addEventListener("keydown", h);
    return () => window.removeEventListener("keydown", h);
  }, [aoFechar]);
  return (
    <div className="fundo" onClick={(e) => e.target === e.currentTarget && aoFechar()}>
      <div className="folha" role="dialog" aria-modal="true">
        <div className="folha-topo">
          <span>{titulo}</span>
          <button onClick={aoFechar} aria-label="Fechar"><X size={19} /></button>
        </div>
        {children}
      </div>
    </div>
  );
}

function FormLancamento({ inicial, categorias, mesAberto, aoSalvar, aoApagar, aoFechar }) {
  const editando = !!inicial;
  const [tipo, setTipo] = useState(inicial?.tipo || "saida");
  const [valor, setValor] = useState(inicial ? String(inicial.valor).replace(".", ",") : "");
  const [cat, setCat] = useState(inicial?.cat || "");
  const [desc, setDesc] = useState(inicial?.desc || "");
  const [forma, setForma] = useState(inicial?.forma || "Pix");
  const [data, setData] = useState(inicial?.data || (mesAberto === hojeISO().slice(0, 7) ? hojeISO() : mesAberto + "-01"));

  const disp = categorias.filter(c => c.tipo === tipo);
  useEffect(() => {
    if (!disp.find(c => c.id === cat)) setCat(disp[0]?.id || "");
  }, [tipo]); // eslint-disable-line

  const n = parseFloat(valor.replace(/\./g, "").replace(",", "."));
  const valido = n > 0 && cat;

  return (
    <Folha titulo={editando ? "Editar lançamento" : "Novo lançamento"} aoFechar={aoFechar}>
      <div className="segm" style={{ marginBottom: 16 }}>
        <button className={tipo === "saida" ? "on-s" : ""} onClick={() => setTipo("saida")}>
          <TrendingDown size={14} style={{ display: "inline", marginRight: 6, verticalAlign: -2 }} />Saída
        </button>
        <button className={tipo === "entrada" ? "on-e" : ""} onClick={() => setTipo("entrada")}>
          <TrendingUp size={14} style={{ display: "inline", marginRight: 6, verticalAlign: -2 }} />Entrada
        </button>
      </div>

      <div className="campo">
        <label>Valor</label>
        <input className="ent valor-ent" inputMode="decimal" autoFocus={!editando}
          value={valor} onChange={e => setValor(e.target.value.replace(/[^\d.,]/g, ""))}
          placeholder="0,00"
          style={{ color: tipo === "entrada" ? "var(--sage)" : "var(--osso)" }} />
      </div>

      <div className="campo">
        <label>Categoria</label>
        <div className="chips">
          {disp.map(c => (
            <button key={c.id} className={`chip ${cat === c.id ? "on" : ""}`} onClick={() => setCat(c.id)}
              style={cat === c.id ? { borderColor: c.cor, background: c.cor + "1a", color: "var(--osso)" } : {}}>
              <Icone nome={c.icone} size={14} style={{ color: c.cor }} />
              {c.nome}
            </button>
          ))}
        </div>
      </div>

      <div className="campo">
        <label>Descrição</label>
        <input className="ent" value={desc} onChange={e => setDesc(e.target.value)}
          placeholder={tipo === "entrada" ? "Ex.: salário de julho" : "Ex.: feira da semana"} />
      </div>

      <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 10 }}>
        <div className="campo">
          <label>Data</label>
          <input className="ent" type="date" value={data} onChange={e => setData(e.target.value)} />
        </div>
        <div className="campo">
          <label>Forma</label>
          <select className="ent" value={forma} onChange={e => setForma(e.target.value)}>
            {FORMAS.map(f => <option key={f} value={f}>{f}</option>)}
          </select>
        </div>
      </div>

      <button className="btn" disabled={!valido}
        onClick={() => aoSalvar({ ...(inicial || {}), tipo, valor: n, cat, desc: desc.trim(), forma, data })}>
        {editando ? "Salvar alterações" : "Lançar"}
      </button>
      {editando && (
        <button className="btn btn-per" style={{ marginTop: 8 }} onClick={() => aoApagar(inicial.id)}>
          <Trash2 size={15} style={{ display: "inline", marginRight: 7, verticalAlign: -3 }} />Excluir lançamento
        </button>
      )}
    </Folha>
  );
}

const PALETA = ["#D9A441","#7FA9C9","#B08968","#C99A6E","#CF8489","#9B8FC4","#E2705A","#6FA8A0","#A88BB0","#6FBF8B","#8E8172","#87C7A1"];
const LISTA_ICONES = Object.keys(ICONES);

function FormCategoria({ inicial, aoSalvar, aoApagar, aoFechar }) {
  const editando = !!inicial;
  const [nome, setNome] = useState(inicial?.nome || "");
  const [tipo, setTipo] = useState(inicial?.tipo || "saida");
  const [cor, setCor] = useState(inicial?.cor || PALETA[0]);
  const [icone, setIcone] = useState(inicial?.icone || "CircleDashed");
  const [limite, setLimite] = useState(inicial?.limite ? String(inicial.limite).replace(".", ",") : "");

  return (
    <Folha titulo={editando ? "Editar categoria" : "Nova categoria"} aoFechar={aoFechar}>
      <div className="segm" style={{ marginBottom: 16 }}>
        <button className={tipo === "saida" ? "on-s" : ""} onClick={() => setTipo("saida")}>Saída</button>
        <button className={tipo === "entrada" ? "on-e" : ""} onClick={() => setTipo("entrada")}>Entrada</button>
      </div>

      <div className="campo">
        <label>Nome</label>
        <input className="ent" value={nome} onChange={e => setNome(e.target.value)} placeholder="Ex.: Combustível" autoFocus />
      </div>

      {tipo === "saida" && (
        <div className="campo">
          <label>Limite mensal (opcional)</label>
          <input className="ent" inputMode="decimal" value={limite}
            onChange={e => setLimite(e.target.value.replace(/[^\d.,]/g, ""))} placeholder="0,00"
            style={{ fontFamily: "var(--mono)" }} />
        </div>
      )}

      <div className="campo">
        <label>Cor</label>
        <div className="chips">
          {PALETA.map(c => (
            <button key={c} onClick={() => setCor(c)}
              style={{ width: 30, height: 30, borderRadius: 9, background: c, border: cor === c ? "2px solid var(--osso)" : "2px solid transparent" }}
              aria-label={`Cor ${c}`} />
          ))}
        </div>
      </div>

      <div className="campo">
        <label>Ícone</label>
        <div className="chips">
          {LISTA_ICONES.map(i => (
            <button key={i} onClick={() => setIcone(i)} className="chip"
              style={{ padding: 9, borderColor: icone === i ? cor : "var(--linha)", color: icone === i ? cor : "var(--mudo)" }}
              aria-label={i}>
              <Icone nome={i} size={17} />
            </button>
          ))}
        </div>
      </div>

      <button className="btn" disabled={!nome.trim()}
        onClick={() => aoSalvar({ ...(inicial || {}), nome: nome.trim(), tipo, cor, icone, limite: parseFloat((limite || "0").replace(/\./g, "").replace(",", ".")) || 0 })}>
        {editando ? "Salvar alterações" : "Criar categoria"}
      </button>
      {editando && (
        <button className="btn btn-per" style={{ marginTop: 8 }} onClick={() => aoApagar(inicial.id)}>
          <Trash2 size={15} style={{ display: "inline", marginRight: 7, verticalAlign: -3 }} />Excluir categoria
        </button>
      )}
    </Folha>
  );
}

function FormFixa({ inicial, categorias, aoSalvar, aoApagar, aoFechar }) {
  const editando = !!inicial;
  const [nome, setNome] = useState(inicial?.nome || "");
  const [valor, setValor] = useState(inicial ? String(inicial.valor).replace(".", ",") : "");
  const [dia, setDia] = useState(inicial?.dia || 5);
  const [cat, setCat] = useState(inicial?.cat || categorias.find(c => c.tipo === "saida")?.id);
  const [forma, setForma] = useState(inicial?.forma || "Boleto");
  const saidas = categorias.filter(c => c.tipo === "saida");
  const n = parseFloat((valor || "0").replace(/\./g, "").replace(",", "."));

  return (
    <Folha titulo={editando ? "Editar conta fixa" : "Nova conta fixa"} aoFechar={aoFechar}>
      <div className="campo">
        <label>Nome da conta</label>
        <input className="ent" value={nome} onChange={e => setNome(e.target.value)} placeholder="Ex.: Aluguel" autoFocus />
      </div>
      <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 10 }}>
        <div className="campo">
          <label>Valor</label>
          <input className="ent" inputMode="decimal" value={valor}
            onChange={e => setValor(e.target.value.replace(/[^\d.,]/g, ""))} placeholder="0,00"
            style={{ fontFamily: "var(--mono)" }} />
        </div>
        <div className="campo">
          <label>Vence no dia</label>
          <select className="ent" value={dia} onChange={e => setDia(Number(e.target.value))}>
            {Array.from({ length: 31 }, (_, i) => i + 1).map(d => <option key={d} value={d}>{d}</option>)}
          </select>
        </div>
      </div>
      <div className="campo">
        <label>Categoria</label>
        <div className="chips">
          {saidas.map(c => (
            <button key={c.id} className={`chip ${cat === c.id ? "on" : ""}`} onClick={() => setCat(c.id)}
              style={cat === c.id ? { borderColor: c.cor, background: c.cor + "1a", color: "var(--osso)" } : {}}>
              <Icone nome={c.icone} size={14} style={{ color: c.cor }} />{c.nome}
            </button>
          ))}
        </div>
      </div>
      <div className="campo">
        <label>Forma de pagamento</label>
        <select className="ent" value={forma} onChange={e => setForma(e.target.value)}>
          {FORMAS.map(f => <option key={f} value={f}>{f}</option>)}
        </select>
      </div>

      <button className="btn" disabled={!nome.trim() || !(n > 0)}
        onClick={() => aoSalvar({ ...(inicial || {}), nome: nome.trim(), valor: n, dia, cat, forma, tipo: "saida" })}>
        {editando ? "Salvar alterações" : "Cadastrar conta"}
      </button>
      {editando && (
        <button className="btn btn-per" style={{ marginTop: 8 }} onClick={() => aoApagar(inicial.id)}>
          <Trash2 size={15} style={{ display: "inline", marginRight: 7, verticalAlign: -3 }} />Excluir conta fixa
        </button>
      )}
    </Folha>
  );
}

function FormMeta({ inicial, aoSalvar, aoApagar, aoFechar }) {
  const editando = !!inicial;
  const [nome, setNome] = useState(inicial?.nome || "");
  const [alvo, setAlvo] = useState(inicial ? String(inicial.alvo).replace(".", ",") : "");
  const [prazo, setPrazo] = useState(inicial?.prazo || "");
  const [cor, setCor] = useState(inicial?.cor || PALETA[0]);
  const n = parseFloat((alvo || "0").replace(/\./g, "").replace(",", "."));

  return (
    <Folha titulo={editando ? "Editar meta" : "Nova meta"} aoFechar={aoFechar}>
      <div className="campo">
        <label>O que você quer alcançar</label>
        <input className="ent" value={nome} onChange={e => setNome(e.target.value)} placeholder="Ex.: reserva de emergência" autoFocus />
      </div>
      <div className="campo">
        <label>Valor alvo</label>
        <input className="ent" inputMode="decimal" value={alvo}
          onChange={e => setAlvo(e.target.value.replace(/[^\d.,]/g, ""))} placeholder="0,00"
          style={{ fontFamily: "var(--mono)", fontSize: 20 }} />
      </div>
      <div className="campo">
        <label>Prazo (opcional)</label>
        <input className="ent" type="month" value={prazo} onChange={e => setPrazo(e.target.value)} />
      </div>
      <div className="campo">
        <label>Cor</label>
        <div className="chips">
          {PALETA.map(c => (
            <button key={c} onClick={() => setCor(c)}
              style={{ width: 30, height: 30, borderRadius: 9, background: c, border: cor === c ? "2px solid var(--osso)" : "2px solid transparent" }}
              aria-label={`Cor ${c}`} />
          ))}
        </div>
      </div>

      <button className="btn" disabled={!nome.trim() || !(n > 0)}
        onClick={() => aoSalvar({ ...(inicial || {}), nome: nome.trim(), alvo: n, prazo, cor })}>
        {editando ? "Salvar alterações" : "Criar meta"}
      </button>
      {editando && (
        <button className="btn btn-per" style={{ marginTop: 8 }} onClick={() => aoApagar(inicial.id)}>
          <Trash2 size={15} style={{ display: "inline", marginRight: 7, verticalAlign: -3 }} />Excluir meta
        </button>
      )}
    </Folha>
  );
}

function FormOrcamento({ atual, aoSalvar, aoFechar }) {
  const [v, setV] = useState(atual ? String(atual).replace(".", ",") : "");
  const n = parseFloat((v || "0").replace(/\./g, "").replace(",", "."));
  return (
    <Folha titulo="Teto de gastos do mês" aoFechar={aoFechar}>
      <p style={{ color: "var(--mudo)", fontSize: 13.5, lineHeight: 1.55, marginTop: 0, marginBottom: 16 }}>
        É contra este número que o ritmo do mês compara seus gastos. Deixe em branco para usar a soma dos limites das categorias.
      </p>
      <div className="campo">
        <label>Quanto você pode gastar por mês</label>
        <input className="ent valor-ent" inputMode="decimal" autoFocus value={v}
          onChange={e => setV(e.target.value.replace(/[^\d.,]/g, ""))} placeholder="0,00" />
      </div>
      <button className="btn" onClick={() => aoSalvar(n || 0)}>Salvar orçamento</button>
      {atual > 0 && (
        <button className="btn btn-sec" style={{ marginTop: 8 }} onClick={() => aoSalvar(0)}>Remover teto</button>
      )}
    </Folha>
  );
}
