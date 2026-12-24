"""FreeDict inglês-português e português-inglês (GPL), nos pacotes dict-freedict-* do Debian."""

import gzip
import re
from typing import Iterator

from dados.fontes.proposta import Proposta, pela_ordem

_TITULO = re.compile(r"^(?P<palavra>\S.*?) /[^/]*/(?P<classes>(?: <[^>]+>)*)$")
_CLASSES = {"s": "s", "n": "s", "f": "s", "m": "s", "vt": "v", "vi": "v", "v": "v", "vr": "v", "adj": "a", "adv": "r", "prep": "e", "conj": "c", "pron": "p", "int": "i", "num": "n", "art": "d"}


def ler(caminho: str, de: str) -> Iterator[Proposta]:
    """[de] é a língua das palavras de entrada: "en" ou "pt"."""
    palavra, classe, posicao = None, "", 0
    with gzip.open(caminho, "rt", encoding="utf-8") as f:
        for linha in f:
            linha = linha.rstrip("\n")
            titulo = _TITULO.match(linha)
            if titulo:
                classes = {_CLASSES.get(c, "") for c in re.findall(r"<([^>]+)>", titulo["classes"])}
                palavra, classe, posicao = titulo["palavra"], classes.pop() if len(classes) == 1 else "", 0
            elif palavra and linha.strip():
                for traducao in re.split(r"[,;]", re.sub(r"^\d+\. ", "", linha)):
                    if traducao := traducao.strip():
                        en, pt = (palavra, traducao) if de == "en" else (traducao, palavra)
                        yield Proposta(en, classe, pt, "freedict", pela_ordem(posicao))
                        posicao += 1
