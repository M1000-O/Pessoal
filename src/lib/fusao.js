/* ------------------------------------------------------------------
 * Primitivas de fusão — usadas por qualquer seção do painel.
 * Regra: nunca sobrescrever. Toda escrita lê o outro lado, funde e
 * devolve a união. Itens têm id e carimbo (mudadoEm); exclusões viram
 * lápides para que o item apagado num aparelho não volte do outro.
 * Cada seção (Estudo, Finanças) declara suas próprias listas e regras
 * extras em cima destas funções — ver lib/fusaoEstudo.js e
 * lib/fusaoFinancas.js.
 * ------------------------------------------------------------------ */

export const DIA_MS = 86400000;

export function listaDe(obj, chave) {
  return obj && Array.isArray(obj[chave]) ? obj[chave] : [];
}

export function lapidesDe(obj, chave) {
  return obj && obj.removidos && Array.isArray(obj.removidos[chave]) ? obj.removidos[chave] : [];
}

/** União por id; o carimbo mudadoEm mais recente vence; lápides removem de vez. */
export function unir(a, b, lapides) {
  const mapa = new Map();
  for (const item of [...a, ...b]) {
    if (!item || !item.id) continue;
    const atual = mapa.get(item.id);
    if (!atual) mapa.set(item.id, item);
    else mapa.set(item.id, (item.mudadoEm || 0) > (atual.mudadoEm || 0) ? item : atual);
  }
  for (const id of lapides) mapa.delete(id);
  return [...mapa.values()];
}

/** Funde todas as listas declaradas em `listas`, devolvendo também o conjunto de lápides já unido. */
export function mesclarListas(local, remoto, listas) {
  const juntos = {};
  const removidos = {};
  for (const chave of listas) {
    removidos[chave] = [...new Set([...lapidesDe(local, chave), ...lapidesDe(remoto, chave)])];
    juntos[chave] = unir(listaDe(local, chave), listaDe(remoto, chave), removidos[chave]);
  }
  return { juntos, removidos };
}

/** Um escalar/objeto associado a um carimbo próprio (ex.: ajustes, config): o mais novo vence inteiro. */
export function maisNovo(localVal, localCarimbo, remotoVal, remotoCarimbo) {
  return (remotoCarimbo || 0) > (localCarimbo || 0) ? remotoVal : localVal;
}

/** Um dicionário de flags onde marcar em qualquer aparelho deve valer (ex.: contas pagas). */
export function unirDicionarioOu(a, b) {
  return { ...(a || {}), ...(b || {}) };
}
