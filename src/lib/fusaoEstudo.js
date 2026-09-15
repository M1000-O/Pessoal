/* Regras de fusão específicas da seção Estudo (antigo Tempo Quadro). */
import { listaDe, lapidesDe, mesclarListas, DIA_MS } from "./fusao.js";

export { DIA_MS };

export const LISTAS_ESTUDO = ["sessoes", "tarefas", "materias", "cartoes"];

export function mesclarEstudo(local, remoto) {
  if (!remoto || typeof remoto !== "object") return local;
  const { juntos: listas, removidos } = mesclarListas(local, remoto, LISTAS_ESTUDO);
  const juntos = { ...local, ...listas, removidos };
  juntos.sessoes.sort((x, y) => new Date(y.inicio) - new Date(x.inicio));
  juntos.conquistas = [...new Set([...(local.conquistas || []), ...(remoto.conquistas || [])])];
  const remotoMaisNovo = (remoto.ajustesEm || 0) > (local.ajustesEm || 0);
  juntos.ajustes = remotoMaisNovo ? { ...local.ajustes, ...(remoto.ajustes || {}) } : local.ajustes;
  juntos.ajustesEm = Math.max(local.ajustesEm || 0, remoto.ajustesEm || 0);
  const timerRemoto = (remoto.timerAtivo && remoto.timerAtivo.mudadoEm) || 0;
  const timerLocal = (local.timerAtivo && local.timerAtivo.mudadoEm) || 0;
  juntos.timerAtivo = timerRemoto > timerLocal ? remoto.timerAtivo : local.timerAtivo;
  juntos.criadoEm = local.criadoEm < (remoto.criadoEm || local.criadoEm) ? local.criadoEm : (remoto.criadoEm || local.criadoEm);
  return juntos;
}

export function assinaturaEstudo(e) {
  const partes = [];
  for (const chave of LISTAS_ESTUDO) {
    const itens = listaDe(e, chave);
    let carimbos = 0;
    for (const x of itens) carimbos += (x.mudadoEm || 0) + (x.proximo || 0);
    partes.push(chave + itens.length + "." + carimbos + "." + lapidesDe(e, chave).length);
  }
  partes.push("c" + (e.conquistas || []).length, "a" + (e.ajustesEm || 0), "t" + ((e.timerAtivo && e.timerAtivo.mudadoEm) || 0));
  return partes.join("|");
}

/* XP é derivado, nunca somado: dois aparelhos chegam ao mesmo número */
export function xpDe(e) {
  let x = 0;
  for (const s of listaDe(e, "sessoes")) x += s.minutos + (s.completa ? 20 : 0);
  return x + (e.conquistas || []).length * 50;
}
