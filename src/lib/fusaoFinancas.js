/* Regras de fusão específicas da seção Finanças (antigo Caixa). */
import { listaDe, lapidesDe, mesclarListas, unirDicionarioOu } from "./fusao.js";

export const LISTAS_FINANCAS = ["lancamentos", "categorias", "fixas", "metas"];

export function mesclarFinancas(local, remoto) {
  if (!remoto || typeof remoto !== "object") return local;
  const { juntos: listas, removidos } = mesclarListas(local, remoto, LISTAS_FINANCAS);
  const juntos = { ...local, ...listas, removidos };
  juntos.lancamentos.sort((a, b) => a.data.localeCompare(b.data));
  /* contas marcadas como pagas em qualquer aparelho continuam pagas */
  juntos.pagas = unirDicionarioOu(local.pagas, remoto.pagas);
  const remotoMaisNovo = (remoto.configEm || 0) > (local.configEm || 0);
  juntos.config = remotoMaisNovo ? { ...local.config, ...(remoto.config || {}) } : local.config;
  juntos.configEm = Math.max(local.configEm || 0, remoto.configEm || 0);
  juntos.criadoEm = local.criadoEm < (remoto.criadoEm || local.criadoEm) ? local.criadoEm : (remoto.criadoEm || local.criadoEm);
  return juntos;
}

export function assinaturaFinancas(e) {
  const partes = [];
  for (const chave of LISTAS_FINANCAS) {
    const itens = listaDe(e, chave);
    let carimbos = 0;
    for (const x of itens) carimbos += x.mudadoEm || 0;
    partes.push(chave + itens.length + "." + carimbos + "." + lapidesDe(e, chave).length);
  }
  partes.push("p" + Object.keys(e.pagas || {}).length, "c" + (e.configEm || 0));
  return partes.join("|");
}
