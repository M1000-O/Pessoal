#!/usr/bin/env bash
# Baixa os modelos de tradução da Mozilla (os mesmos do Firefox) e confere cada um.
set -euo pipefail
aqui="$(cd "$(dirname "$0")" && pwd)"
destino="${1:-$aqui/../app/src/main/assets/modelos}"
base=https://storage.googleapis.com/moz-fx-translations-data--303e-prod-translations-data
mkdir -p "$destino"

baixar() { # caminho, nome final, sha256 do arquivo aberto
  if [ -f "$destino/$2" ] && echo "$3  $destino/$2" | sha256sum -c --quiet - 2>/dev/null; then echo "já existe: $2"; return; fi
  curl -fsSL --retry 3 "$base/$1" | gunzip > "$destino/$2.parte"
  echo "$3  $destino/$2.parte" | sha256sum -c --quiet -
  mv "$destino/$2.parte" "$destino/$2"
  echo "baixado: $2"
}

baixar models/en-pt/retrain_hr_fix_names_Vnb0RUXTTd67hR-oLHM3eg/exported/lex.50.50.enpt.s2t.bin.gz en-pt.lexico.bin ccb4c31c9e1899d77a200e71a86958e6ef6c8649627d0bbf3f873b57d9f236bd
baixar models/en-pt/retrain_hr_fix_names_Vnb0RUXTTd67hR-oLHM3eg/exported/model.enpt.intgemm.alphas.bin.gz en-pt.modelo.bin 07892fd2544ee79dcb643615d8f2debb9793fae16842e87c328e27a3dd26a770
baixar models/en-pt/retrain_hr_fix_names_Vnb0RUXTTd67hR-oLHM3eg/exported/vocab.enpt.spm.gz vocabulario.spm d9f46182823d5bbc84201252b2dfcac28f63e561f0ec827ed858f241864c9def
baixar models/pt-en/retrain_hr_drxrs5bGSsOWvfK9lyZISw/exported/lex.50.50.pten.s2t.bin.gz pt-en.lexico.bin 2685d8b6530be92a4db4cc61f15a097eb114552be15cb6c1699e9d2d99d24470
baixar models/pt-en/retrain_hr_drxrs5bGSsOWvfK9lyZISw/exported/model.pten.intgemm.alphas.bin.gz pt-en.modelo.bin 7b854f1ec5a485dd33efd7c1bc01dd7d5a57f566957c5e47722af333f0ce9157
