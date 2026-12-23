"""Grava app/src/main/assets/frequencias.bin a partir das listas do wordfreq.

Uso: python3 -m dados.preparar_frequencias PASTA_COM_OS_ARQUIVOS_LARGE
"""

import re
import sys

from dados.fontes.frequencia import LINGUAS, gravar_frequencias, ler_wordfreq

DESTINO = "app/src/main/assets/frequencias.bin"
MAXIMO = {"en": 90_000, "pt": 90_000}
PALAVRA = re.compile(r"[^\W\d_]+(?:['’-][^\W\d_]+)*")


def mais_usadas(freq: dict[str, float], quantas: int) -> dict[str, float]:
    so_palavras = ((p, z) for p, z in freq.items() if PALAVRA.fullmatch(p))
    return dict(sorted(so_palavras, key=lambda x: -x[1])[:quantas])


if __name__ == "__main__":
    listas = {l: mais_usadas(ler_wordfreq(f"{sys.argv[1]}/large_{l}.msgpack.gz"), MAXIMO.get(l, 40_000)) for l in LINGUAS}
    print(gravar_frequencias(DESTINO, listas), "palavras em", DESTINO)
