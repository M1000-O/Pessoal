/* Regras de fusão específicas da seção Tarefas. */
import { listaDe, lapidesDe, mesclarListas } from "./fusao.js";

export const LISTAS_TAREFAS = ["listas", "tarefas"];

export function mesclarTarefas(local, remoto) {
  if (!remoto || typeof remoto !== "object") return local;
  const { juntos: listas, removidos } = mesclarListas(local, remoto, LISTAS_TAREFAS);
  const juntos = { ...local, ...listas, removidos };
  juntos.criadoEm = local.criadoEm < (remoto.criadoEm || local.criadoEm) ? local.criadoEm : (remoto.criadoEm || local.criadoEm);
  return juntos;
}

export function assinaturaTarefas(e) {
  const partes = [];
  for (const chave of LISTAS_TAREFAS) {
    const itens = listaDe(e, chave);
    let carimbos = 0;
    for (const x of itens) carimbos += x.mudadoEm || 0;
    partes.push(chave + itens.length + "." + carimbos + "." + lapidesDe(e, chave).length);
  }
  return partes.join("|");
}
