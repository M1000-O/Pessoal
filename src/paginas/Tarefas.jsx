import React, { useState, useEffect, useRef, useMemo, useCallback } from "react";
import {
  Plus, Trash2, X, ChevronDown, ChevronRight, Calendar, Circle, CheckCircle2,
  MoreVertical, Pencil, ListTodo, ArrowUpDown, StickyNote
} from "lucide-react";
import { ler as lerArmazenado, gravar as gravarArmazenado, destinoAtual } from "../lib/nuvem.js";
import { mesclarTarefas, assinaturaTarefas } from "../lib/fusaoTarefas.js";

/* ------------------------------------------------------------------
 * Tarefas — mesma ideia do Google Tarefas: uma ou mais listas, tarefa
 * com título e detalhes opcionais (nota, data, subtarefas de um nível),
 * concluídas somem para uma seção recolhida em vez de desaparecer.
 * ------------------------------------------------------------------ */

const uid = () => Math.random().toString(36).slice(2, 10) + Date.now().toString(36).slice(-4);
const CHAVE = "painel:tarefas";
const APP = "tarefas";

const hojeISO = () => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
};
const parseISO = (s) => {
  const [a, m, d] = s.split("-").map(Number);
  return new Date(a, m - 1, d);
};
const rotuloData = (iso) => {
  if (!iso) return null;
  const hoje = new Date(); hoje.setHours(0, 0, 0, 0);
  const d = parseISO(iso); d.setHours(0, 0, 0, 0);
  const dias = Math.round((d - hoje) / 86400000);
  if (dias === 0) return { texto: "Hoje", atraso: false };
  if (dias === 1) return { texto: "Amanhã", atraso: false };
  if (dias === -1) return { texto: "Ontem", atraso: true };
  if (dias < -1) return { texto: `${d.getDate()}/${d.getMonth() + 1}`, atraso: true };
  return { texto: `${d.getDate()}/${d.getMonth() + 1}`, atraso: false };
};

const ESTADO_INICIAL = {
  criadoEm: new Date().toISOString(),
  listas: [{ id: "l1", nome: "Minhas tarefas", ordem: 0, mudadoEm: 0 }],
  tarefas: [],
  removidos: { listas: [], tarefas: [] },
};

const CSS = `
.tf * { box-sizing: border-box; }
.tf { --azul: #5B9CFA; --azul-esc: #4C8DF5; --tinta: #E8EEF7; --mudo: #93A1B5; --linha: rgba(255,255,255,0.08);
  --card: #131A26; --card-2: #182130; --fundo: #0B0F17; --vermelho: #F0785C;
  --ease: cubic-bezier(.16,1,.3,1);
  font-family: 'Inter', system-ui, -apple-system, sans-serif; color: var(--tinta);
  background:
    radial-gradient(90% 60% at 100% 0%, rgba(91,156,250,0.07), transparent 60%),
    radial-gradient(70% 50% at 0% 100%, rgba(91,156,250,0.05), transparent 60%),
    var(--fundo);
  min-height: 100%; padding: 30px 34px 70px; }
.tf-topo { animation: tf-cai .5s var(--ease) both; }
.tf-topo { display: flex; align-items: center; justify-content: space-between; gap: 16px; flex-wrap: wrap; margin-bottom: 22px; }
.tf-sel { position: relative; }
.tf-sel-btn { display: flex; align-items: center; gap: 8px; background: none; border: 0; cursor: pointer;
  font-size: 22px; font-weight: 700; color: var(--tinta); padding: 4px 6px; border-radius: 8px; }
.tf-sel-btn:hover { background: rgba(255,255,255,0.05); }
.tf-menu { position: absolute; top: 100%; left: 0; margin-top: 6px; background: var(--card); border: 1px solid var(--linha);
  border-radius: 12px; box-shadow: 0 18px 40px rgba(0,0,0,.55); min-width: 220px; z-index: 20; padding: 6px;
  animation: tf-menu-abre .16s var(--ease) both; transform-origin: top left; }
@keyframes tf-menu-abre { from { opacity: 0; transform: translateY(-6px) scale(.97); } }
.tf-menu-item { display: flex; align-items: center; gap: 9px; width: 100%; padding: 9px 10px; border-radius: 7px;
  border: 0; background: none; text-align: left; font: inherit; font-size: 13.5px; color: var(--tinta); cursor: pointer; }
.tf-menu-item:hover { background: rgba(255,255,255,0.05); }
.tf-menu-item[data-on="1"] { background: rgba(91,156,250,0.14); color: var(--azul); font-weight: 600; }
.tf-menu-sep { height: 1px; background: var(--linha); margin: 6px 2px; }

.tf-acoes { display: flex; align-items: center; gap: 8px; }
.tf-icobtn { width: 34px; height: 34px; border-radius: 8px; border: 1px solid var(--linha); background: var(--card);
  color: var(--mudo); display: grid; place-items: center; cursor: pointer; }
.tf-icobtn:hover { color: var(--tinta); border-color: rgba(91,156,250,0.45); background: rgba(91,156,250,0.08); }

.tf-add { display: flex; align-items: center; gap: 10px; background: var(--card); border: 1px solid var(--linha);
  border-radius: 10px; padding: 4px 6px 4px 14px; margin-bottom: 18px; }
.tf-add-ic { color: var(--azul); flex: 0 0 auto; }
.tf-add input { flex: 1; border: 0; background: none; font: inherit; font-size: 14px; padding: 10px 0; outline: none; color: var(--tinta); }
.tf-add input::placeholder { color: #5C6B80; }
.tf-add button { flex: 0 0 auto; background: var(--azul); color: #fff; border: 0; border-radius: 7px;
  padding: 8px 14px; font: inherit; font-size: 13px; font-weight: 600; cursor: pointer; }
.tf-add button:disabled { opacity: .4; cursor: not-allowed; }

.tf-card { background: var(--card); border: 1px solid var(--linha); border-radius: 10px; overflow: hidden; }
.tf-linha { display: flex; align-items: flex-start; gap: 11px; padding: 12px 14px; border-bottom: 1px solid var(--linha); }
.tf-linha:last-child { border-bottom: 0; }
.tf-linha[data-sub="1"] { padding-left: 42px; background: rgba(255,255,255,0.02); }
.tf-check { width: 20px; height: 20px; border-radius: 50%; border: 0; background: none; cursor: pointer;
  color: var(--mudo); flex: 0 0 20px; margin-top: 1px; display: grid; place-items: center; }
.tf-check:hover { color: var(--azul); }
.tf-check[data-feita="1"] { color: var(--azul); }
.tf-meio { flex: 1; min-width: 0; cursor: pointer; }
.tf-titulo { font-size: 14px; line-height: 1.4; word-break: break-word; }
.tf-linha[data-feita="1"] .tf-titulo { color: var(--mudo); text-decoration: line-through; }
.tf-meta { display: flex; align-items: center; gap: 8px; margin-top: 4px; flex-wrap: wrap; }
.tf-chip { display: inline-flex; align-items: center; gap: 4px; font-size: 11px; color: var(--mudo);
  background: rgba(255,255,255,0.05); padding: 3px 8px; border-radius: 12px; }
.tf-chip[data-atraso="1"] { color: var(--vermelho); background: rgba(240,120,92,.16); }
.tf-nota-prev { font-size: 12px; color: var(--mudo); margin-top: 3px; overflow: hidden; text-overflow: ellipsis;
  white-space: nowrap; }
.tf-expandir { background: none; border: 0; color: var(--mudo); cursor: pointer; padding: 4px; flex: 0 0 auto;
  display: grid; place-items: center; margin-top: 1px; }
.tf-expandir:hover { color: var(--tinta); }

.tf-concluidas-cab { display: flex; align-items: center; gap: 8px; padding: 12px 14px; cursor: pointer;
  font-size: 13px; color: var(--mudo); font-weight: 600; }
.tf-concluidas-cab:hover { background: rgba(255,255,255,0.02); }

.tf-vazio { text-align: center; padding: 46px 20px; color: var(--mudo); }
.tf-vazio strong { display: block; color: var(--tinta); font-size: 14.5px; margin-bottom: 6px; font-weight: 600; }
.tf-vazio p { font-size: 13px; margin: 0; }

/* ---------- folha (modal) ---------- */
.tf-fundo { position: fixed; inset: 0; background: rgba(4,6,10,.62); display: flex; align-items: flex-end;
  justify-content: center; z-index: 60; backdrop-filter: blur(4px); -webkit-backdrop-filter: blur(4px);
  animation: tf-fade .2s ease; }
@keyframes tf-fade { from { opacity: 0; } }
@media (min-width: 640px) { .tf-fundo { align-items: center; } }
.tf-folha { background: var(--card); width: 100%; max-width: 460px; border: 1px solid var(--linha); border-bottom: 0;
  border-radius: 16px 16px 0 0; padding: 20px 20px 26px;
  max-height: 88vh; overflow-y: auto; box-shadow: 0 -20px 60px rgba(0,0,0,.5);
  animation: tf-sobe .28s var(--ease) both; }
@keyframes tf-sobe { from { opacity: 0; transform: translateY(24px); } }
@media (min-width: 640px) { .tf-folha { border-radius: 16px; border-bottom: 1px solid var(--linha); } }
.tf-folha-cab { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
.tf-folha-cab h2 { font-size: 16px; font-weight: 700; margin: 0; }
.tf-x { background: none; border: 0; color: var(--mudo); cursor: pointer; padding: 6px; border-radius: 6px; }
.tf-x:hover { background: rgba(255,255,255,0.05); color: var(--tinta); }
.tf-rotulo { font-size: 11px; letter-spacing: .04em; text-transform: uppercase; color: var(--mudo); margin: 16px 0 6px; }
.tf-input { width: 100%; border: 1px solid var(--linha); border-radius: 8px; padding: 10px 12px; font: inherit;
  font-size: 14px; color: var(--tinta); outline: none; background: var(--card); }
.tf-input:focus-visible { border-color: var(--azul); }
textarea.tf-input { resize: vertical; min-height: 70px; line-height: 1.5; }
.tf-linha-campo { display: flex; gap: 10px; align-items: center; }
.tf-btn { font: inherit; font-size: 13px; font-weight: 600; border-radius: 8px; padding: 10px 16px; cursor: pointer;
  border: 1px solid var(--linha); background: var(--card); color: var(--tinta); display: inline-flex; align-items: center; gap: 7px; }
.tf-btn:hover { background: rgba(255,255,255,0.05); }
.tf-btn-primario { background: var(--azul); border-color: var(--azul); color: #fff; }
.tf-btn-primario:hover { background: var(--azul); filter: brightness(1.06); }
.tf-btn-perigo { color: var(--vermelho); }
.tf-btn-perigo:hover { background: rgba(240,120,92,.12); border-color: var(--vermelho); }
.tf-sub-lista { margin-top: 6px; }
.tf-sub-item { display: flex; align-items: center; gap: 9px; padding: 7px 0; }
.tf-sub-item input { flex: 1; }

/* ---------- movimento ---------- */
@keyframes tf-cai { from { opacity: 0; transform: translateY(-8px); } }
@keyframes tf-in { from { opacity: 0; transform: translateY(12px); } }
.tf-add { animation: tf-in .5s var(--ease) .05s both; transition: border-color .2s, box-shadow .2s; }
.tf-add:focus-within { border-color: var(--azul); box-shadow: 0 0 0 4px rgba(91,156,250,.12); }
.tf-add button { transition: filter .16s, transform .12s; }
.tf-add button:hover:not(:disabled) { filter: brightness(1.08); }
.tf-add button:active:not(:disabled) { transform: scale(.96); }
.tf-card { animation: tf-in .5s var(--ease) .1s both; }
.tf-linha { transition: background .16s ease; }
.tf-linha:hover { background: rgba(255,255,255,0.025); }
.tf-card > .tf-linha { animation: tf-in .42s var(--ease) both; }
.tf-card > .tf-linha:nth-child(1) { animation-delay: .06s; }
.tf-card > .tf-linha:nth-child(2) { animation-delay: .1s; }
.tf-card > .tf-linha:nth-child(3) { animation-delay: .14s; }
.tf-card > .tf-linha:nth-child(4) { animation-delay: .18s; }
.tf-card > .tf-linha:nth-child(5) { animation-delay: .22s; }
.tf-card > .tf-linha:nth-child(6) { animation-delay: .26s; }
.tf-card > .tf-linha:nth-child(n+7) { animation-delay: .3s; }
.tf-check { transition: color .16s, transform .16s var(--ease); }
.tf-check:hover { transform: scale(1.18); }
.tf-check:active { transform: scale(.82); }
.tf-check[data-feita="1"] { animation: tf-pop .3s var(--ease); }
@keyframes tf-pop { 0%{ transform: scale(.6);} 60%{ transform: scale(1.22);} 100%{ transform: scale(1);} }
.tf-btn { transition: background .16s, border-color .16s, filter .16s, transform .12s; }
.tf-btn:active { transform: scale(.97); }
.tf-btn-primario { box-shadow: 0 10px 24px -12px rgba(91,156,250,.9); }
.tf-btn-primario:hover { transform: translateY(-1px); }
.tf-icobtn { transition: color .16s, border-color .16s, background .16s, transform .12s; }
.tf-icobtn:active { transform: scale(.94); }
.tf-input { transition: border-color .18s, box-shadow .18s; }
.tf-input:focus-visible { box-shadow: 0 0 0 4px rgba(91,156,250,.12); }
.tf-vazio { animation: tf-fade .5s ease both; }
@media (prefers-reduced-motion: reduce) {
  .tf *, .tf *::before, .tf *::after { animation: none !important; transition-duration: .01ms !important; }
}
`;

export default function Tarefas() {
  const [dados, setDados] = useState(ESTADO_INICIAL);
  const [carregando, setCarregando] = useState(true);
  const [listaAtivaId, setListaAtivaId] = useState("l1");
  const [menuListas, setMenuListas] = useState(false);
  const [renomeando, setRenomeando] = useState(null);
  const [novoTitulo, setNovoTitulo] = useState("");
  const [modal, setModal] = useState(null); // tarefa em edição
  const [concluidasAbertas, setConcluidasAbertas] = useState(false);
  const [ordenarPorData, setOrdenarPorData] = useState(false);
  const [expandidas, setExpandidas] = useState(() => new Set());

  const dadosRef = useRef(dados); dadosRef.current = dados;
  const sincronizando = useRef(false);
  const [sinc, setSinc] = useState({ situacao: "inicial", destino: "pendente" });

  const sincronizar = useCallback(async () => {
    if (sincronizando.current) return;
    sincronizando.current = true;
    try {
      const remoto = await lerArmazenado(CHAVE, APP, mesclarTarefas);
      const base = dadosRef.current;
      const juntos = mesclarTarefas(base, remoto || {});
      if (assinaturaTarefas(juntos) !== assinaturaTarefas(base)) { dadosRef.current = juntos; setDados(juntos); }
      const r = await gravarArmazenado(CHAVE, APP, juntos, mesclarTarefas, assinaturaTarefas);
      setSinc({ situacao: "ok", destino: r.destino || destinoAtual(APP) });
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
      if (!vivo) return;
      const listas = dadosRef.current.listas;
      if (listas.length && !listas.some((l) => l.id === listaAtivaId)) setListaAtivaId(listas[0].id);
      setCarregando(false);
    })();
    return () => { vivo = false; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [sincronizar]);

  useEffect(() => {
    if (carregando) return;
    const id = setTimeout(() => { sincronizar(); }, 800);
    return () => clearTimeout(id);
  }, [dados, carregando, sincronizar]);

  useEffect(() => {
    if (carregando) return;
    const aoVoltar = () => { if (document.visibilityState === "visible") sincronizar(); };
    document.addEventListener("visibilitychange", aoVoltar);
    window.addEventListener("focus", aoVoltar);
    const id = setInterval(aoVoltar, 45000);
    return () => {
      document.removeEventListener("visibilitychange", aoVoltar);
      window.removeEventListener("focus", aoVoltar);
      clearInterval(id);
    };
  }, [carregando, sincronizar]);

  /* lista some -> realoca seleção */
  useEffect(() => {
    if (carregando || !dados.listas.length) return;
    if (!dados.listas.some((l) => l.id === listaAtivaId)) setListaAtivaId(dados.listas[0].id);
  }, [dados.listas, listaAtivaId, carregando]);

  /* ---------------- mutações ---------------- */
  const apagar = (chave, id) => setDados((d) => ({
    ...d,
    [chave]: d[chave].filter((x) => x.id !== id),
    removidos: { ...d.removidos, [chave]: [...new Set([...(d.removidos?.[chave] || []), id])] },
  }));

  const criarLista = (nome) => {
    const id = uid();
    setDados((d) => ({ ...d, listas: [...d.listas, { id, nome, ordem: d.listas.length, mudadoEm: Date.now() }] }));
    setListaAtivaId(id);
    setMenuListas(false);
  };
  const renomearLista = (id, nome) => {
    setDados((d) => ({ ...d, listas: d.listas.map((l) => (l.id === id ? { ...l, nome, mudadoEm: Date.now() } : l)) }));
    setRenomeando(null);
  };
  const apagarLista = (id) => {
    if (dados.listas.length <= 1) return;
    setDados((d) => ({
      ...d,
      listas: d.listas.filter((l) => l.id !== id),
      tarefas: d.tarefas.filter((t) => t.listaId !== id),
      removidos: {
        ...d.removidos,
        listas: [...new Set([...(d.removidos?.listas || []), id])],
        tarefas: [...new Set([...(d.removidos?.tarefas || []), ...d.tarefas.filter((t) => t.listaId === id).map((t) => t.id)])],
      },
    }));
    setMenuListas(false);
  };

  const adicionarTarefa = (titulo, paiId) => {
    if (!titulo.trim()) return;
    const id = uid();
    setDados((d) => ({
      ...d,
      tarefas: [
        { id, listaId: listaAtivaId, titulo: titulo.trim(), notas: "", data: null, feita: false, paiId: paiId || null, mudadoEm: Date.now() },
        ...d.tarefas,
      ],
    }));
    return id;
  };
  const alternarFeita = (t) => setDados((d) => ({
    ...d,
    tarefas: d.tarefas.map((x) => (x.id === t.id ? { ...x, feita: !x.feita, mudadoEm: Date.now() } : x)),
  }));
  const salvarTarefa = (t) => setDados((d) => ({
    ...d, tarefas: d.tarefas.map((x) => (x.id === t.id ? { ...t, mudadoEm: Date.now() } : x)),
  }));
  const apagarTarefa = (id) => {
    setDados((d) => ({
      ...d,
      tarefas: d.tarefas.filter((x) => x.id !== id && x.paiId !== id),
      removidos: {
        ...d.removidos,
        tarefas: [...new Set([...(d.removidos?.tarefas || []), id, ...d.tarefas.filter((x) => x.paiId === id).map((x) => x.id)])],
      },
    }));
    setModal(null);
  };

  /* ---------------- derivados ---------------- */
  const daLista = useMemo(() => dados.tarefas.filter((t) => t.listaId === listaAtivaId), [dados.tarefas, listaAtivaId]);
  const principais = useMemo(() => daLista.filter((t) => !t.paiId), [daLista]);
  const subDe = useCallback((id) => daLista.filter((t) => t.paiId === id), [daLista]);

  const abertas = useMemo(() => {
    const lista = principais.filter((t) => !t.feita);
    if (!ordenarPorData) return lista;
    return [...lista].sort((a, b) => {
      if (!a.data && !b.data) return 0;
      if (!a.data) return 1;
      if (!b.data) return -1;
      return a.data.localeCompare(b.data);
    });
  }, [principais, ordenarPorData]);
  const concluidas = useMemo(() => principais.filter((t) => t.feita), [principais]);

  const listaAtiva = dados.listas.find((l) => l.id === listaAtivaId) || dados.listas[0];

  const alternarExpandida = (id) => setExpandidas((s) => {
    const novo = new Set(s);
    novo.has(id) ? novo.delete(id) : novo.add(id);
    return novo;
  });

  if (carregando) {
    return (
      <div className="tf">
        <style>{CSS}</style>
        <div style={{ color: "var(--mudo)", fontSize: 13 }}>abrindo as tarefas…</div>
      </div>
    );
  }

  return (
    <div className="tf">
      <style>{CSS}</style>

      <div className="tf-topo">
        <div className="tf-sel">
          <button className="tf-sel-btn" onClick={() => setMenuListas((v) => !v)}>
            <ListTodo size={20} style={{ color: "var(--azul)" }} />
            {listaAtiva?.nome}
            <ChevronDown size={18} style={{ color: "var(--mudo)" }} />
          </button>
          {menuListas && (
            <>
              <div style={{ position: "fixed", inset: 0, zIndex: 15 }} onClick={() => setMenuListas(false)} />
              <div className="tf-menu">
                {dados.listas.map((l) => (
                  <button key={l.id} className="tf-menu-item" data-on={l.id === listaAtivaId ? "1" : "0"}
                    onClick={() => { setListaAtivaId(l.id); setMenuListas(false); }}>
                    <ListTodo size={15} /> {l.nome}
                  </button>
                ))}
                <div className="tf-menu-sep" />
                <button className="tf-menu-item" onClick={() => { const n = prompt("Nome da nova lista:"); if (n?.trim()) criarLista(n.trim()); }}>
                  <Plus size={15} /> Nova lista
                </button>
                <button className="tf-menu-item" onClick={() => { setRenomeando(listaAtiva); setMenuListas(false); }}>
                  <Pencil size={15} /> Renomear esta lista
                </button>
                {dados.listas.length > 1 && (
                  <button className="tf-menu-item" style={{ color: "var(--vermelho)" }} onClick={() => apagarLista(listaAtivaId)}>
                    <Trash2 size={15} /> Excluir esta lista
                  </button>
                )}
              </div>
            </>
          )}
        </div>

        <div className="tf-acoes">
          <button className="tf-icobtn" title={ordenarPorData ? "Ordenar por criação" : "Ordenar por data"}
            onClick={() => setOrdenarPorData((v) => !v)}>
            <ArrowUpDown size={16} />
          </button>
        </div>
      </div>

      <div className="tf-add">
        <Plus size={17} className="tf-add-ic" />
        <input
          placeholder="Adicionar uma tarefa"
          value={novoTitulo}
          onChange={(e) => setNovoTitulo(e.target.value)}
          onKeyDown={(e) => { if (e.key === "Enter" && novoTitulo.trim()) { adicionarTarefa(novoTitulo); setNovoTitulo(""); } }}
        />
        <button disabled={!novoTitulo.trim()} onClick={() => { if (novoTitulo.trim()) { adicionarTarefa(novoTitulo); setNovoTitulo(""); } }}>
          Adicionar
        </button>
      </div>

      <div className="tf-card">
        {abertas.length === 0 && concluidas.length === 0 && (
          <div className="tf-vazio">
            <strong>Nada por aqui</strong>
            <p>Escreva a primeira tarefa no campo acima.</p>
          </div>
        )}

        {abertas.map((t) => {
          const subs = subDe(t.id);
          const aberta = expandidas.has(t.id);
          const rot = rotuloData(t.data);
          return (
            <React.Fragment key={t.id}>
              <div className="tf-linha" data-feita="0">
                <button className="tf-check" data-feita="0" onClick={() => alternarFeita(t)} aria-label="Concluir tarefa">
                  <Circle size={19} />
                </button>
                <div className="tf-meio" onClick={() => setModal(t)}>
                  <div className="tf-titulo">{t.titulo}</div>
                  {(rot || t.notas) && (
                    <div className="tf-meta">
                      {rot && <span className="tf-chip" data-atraso={rot.atraso ? "1" : "0"}><Calendar size={11} /> {rot.texto}</span>}
                      {t.notas && <span className="tf-nota-prev"><StickyNote size={11} style={{ display: "inline", verticalAlign: -1, marginRight: 3 }} />{t.notas}</span>}
                    </div>
                  )}
                </div>
                {subs.length > 0 && (
                  <button className="tf-expandir" onClick={() => alternarExpandida(t.id)} aria-label="Mostrar subtarefas">
                    {aberta ? <ChevronDown size={16} /> : <ChevronRight size={16} />}
                    <span style={{ fontSize: 11, marginLeft: 2 }}>{subs.filter((s) => s.feita).length}/{subs.length}</span>
                  </button>
                )}
              </div>
              {aberta && subs.map((s) => (
                <div className="tf-linha" data-sub="1" data-feita={s.feita ? "1" : "0"} key={s.id}>
                  <button className="tf-check" data-feita={s.feita ? "1" : "0"} onClick={() => alternarFeita(s)} aria-label="Concluir subtarefa">
                    {s.feita ? <CheckCircle2 size={18} /> : <Circle size={18} />}
                  </button>
                  <div className="tf-meio" onClick={() => setModal(s)}>
                    <div className="tf-titulo">{s.titulo}</div>
                  </div>
                </div>
              ))}
            </React.Fragment>
          );
        })}

        {concluidas.length > 0 && (
          <>
            <button className="tf-concluidas-cab" onClick={() => setConcluidasAbertas((v) => !v)}>
              {concluidasAbertas ? <ChevronDown size={15} /> : <ChevronRight size={15} />}
              Concluídas ({concluidas.length})
            </button>
            {concluidasAbertas && concluidas.map((t) => (
              <div className="tf-linha" data-feita="1" key={t.id}>
                <button className="tf-check" data-feita="1" onClick={() => alternarFeita(t)} aria-label="Reabrir tarefa">
                  <CheckCircle2 size={19} />
                </button>
                <div className="tf-meio" onClick={() => setModal(t)}>
                  <div className="tf-titulo">{t.titulo}</div>
                </div>
              </div>
            ))}
          </>
        )}
      </div>

      {renomeando && (
        <FolhaRenomear lista={renomeando} aoSalvar={renomearLista} aoFechar={() => setRenomeando(null)} />
      )}
      {modal && (
        <FolhaTarefa
          tarefa={modal}
          subtarefas={subDe(modal.id)}
          aoSalvar={salvarTarefa}
          aoApagar={apagarTarefa}
          aoAdicionarSub={(titulo) => adicionarTarefa(titulo, modal.id)}
          aoAlternarSub={alternarFeita}
          aoApagarSub={apagarTarefa}
          aoFechar={() => setModal(null)}
        />
      )}
    </div>
  );
}

function FolhaRenomear({ lista, aoSalvar, aoFechar }) {
  const [nome, setNome] = useState(lista.nome);
  return (
    <div className="tf-fundo" onClick={aoFechar}>
      <div className="tf-folha" onClick={(e) => e.stopPropagation()}>
        <div className="tf-folha-cab"><h2>Renomear lista</h2><button className="tf-x" onClick={aoFechar}><X size={18} /></button></div>
        <input className="tf-input" autoFocus value={nome} onChange={(e) => setNome(e.target.value)}
          onKeyDown={(e) => { if (e.key === "Enter" && nome.trim()) aoSalvar(lista.id, nome.trim()); }} />
        <div style={{ height: 14 }} />
        <button className="tf-btn tf-btn-primario" style={{ width: "100%", justifyContent: "center" }}
          onClick={() => nome.trim() && aoSalvar(lista.id, nome.trim())}>Salvar</button>
      </div>
    </div>
  );
}

function FolhaTarefa({ tarefa, subtarefas, aoSalvar, aoApagar, aoAdicionarSub, aoAlternarSub, aoApagarSub, aoFechar }) {
  const [titulo, setTitulo] = useState(tarefa.titulo);
  const [notas, setNotas] = useState(tarefa.notas || "");
  const [data, setData] = useState(tarefa.data || "");
  const [novaSub, setNovaSub] = useState("");
  const ehSub = !!tarefa.paiId;

  const salvar = () => {
    if (!titulo.trim()) return;
    aoSalvar({ ...tarefa, titulo: titulo.trim(), notas, data: data || null });
    aoFechar();
  };

  return (
    <div className="tf-fundo" onClick={aoFechar}>
      <div className="tf-folha" onClick={(e) => e.stopPropagation()}>
        <div className="tf-folha-cab">
          <h2>{ehSub ? "Subtarefa" : "Tarefa"}</h2>
          <button className="tf-x" onClick={aoFechar}><X size={18} /></button>
        </div>

        <input className="tf-input" autoFocus value={titulo} onChange={(e) => setTitulo(e.target.value)}
          onKeyDown={(e) => { if (e.key === "Enter") salvar(); }} placeholder="Título" />

        <div className="tf-rotulo">Data (opcional)</div>
        <div className="tf-linha-campo">
          <input className="tf-input" type="date" value={data} onChange={(e) => setData(e.target.value)} />
          {data && <button className="tf-btn" onClick={() => setData("")}><X size={14} /> limpar</button>}
        </div>
        <div style={{ display: "flex", gap: 8, marginTop: 8 }}>
          <button className="tf-btn" onClick={() => setData(hojeISO())}>Hoje</button>
          <button className="tf-btn" onClick={() => {
            const d = new Date(); d.setDate(d.getDate() + 1);
            setData(`${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`);
          }}>Amanhã</button>
        </div>

        <div className="tf-rotulo">Notas</div>
        <textarea className="tf-input" value={notas} onChange={(e) => setNotas(e.target.value)} placeholder="Detalhes, links, o que for útil" />

        {!ehSub && (
          <>
            <div className="tf-rotulo">Subtarefas</div>
            <div className="tf-sub-lista">
              {subtarefas.map((s) => (
                <div className="tf-sub-item" key={s.id}>
                  <button className="tf-check" data-feita={s.feita ? "1" : "0"} onClick={() => aoAlternarSub(s)}>
                    {s.feita ? <CheckCircle2 size={17} /> : <Circle size={17} />}
                  </button>
                  <span style={{ flex: 1, fontSize: 13.5, textDecoration: s.feita ? "line-through" : "none", color: s.feita ? "var(--mudo)" : "inherit" }}>
                    {s.titulo}
                  </span>
                  <button className="tf-x" onClick={() => aoApagarSub(s.id)}><Trash2 size={14} /></button>
                </div>
              ))}
              <div className="tf-linha-campo" style={{ marginTop: 6 }}>
                <input className="tf-input" placeholder="Adicionar subtarefa" value={novaSub}
                  onChange={(e) => setNovaSub(e.target.value)}
                  onKeyDown={(e) => { if (e.key === "Enter" && novaSub.trim()) { aoAdicionarSub(novaSub.trim()); setNovaSub(""); } }} />
                <button className="tf-btn" onClick={() => { if (novaSub.trim()) { aoAdicionarSub(novaSub.trim()); setNovaSub(""); } }}>
                  <Plus size={14} />
                </button>
              </div>
            </div>
          </>
        )}

        <div style={{ display: "flex", gap: 10, marginTop: 20 }}>
          <button className="tf-btn tf-btn-primario" style={{ flex: 1, justifyContent: "center" }} onClick={salvar}>Salvar</button>
          <button className="tf-btn tf-btn-perigo" onClick={() => aoApagar(tarefa.id)}><Trash2 size={14} /> Excluir</button>
        </div>
      </div>
    </div>
  );
}
