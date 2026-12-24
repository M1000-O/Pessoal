"""Textos de botões, menus e avisos já traduzidos por gente, tirados do Android e de apps livres (Apache 2.0 e MPL 2.0).

São frases curtas e sem contexto, justo as que mais confundem o tradutor: "Turn off", "Sign in".
"""

import os
import re
import xml.etree.ElementTree as ET
from collections import Counter
from typing import Iterable, Iterator

from dados.chave import chave_de_frase


def _texto(elemento: ET.Element) -> str:
    t = "".join(elemento.itertext())
    # No Android, a aspa em volta e a barra invertida não aparecem na tela.
    t = re.sub(r'(?<!\\)"', "", t).replace("\\'", "'").replace('\\"', '"').replace("\\@", "@").replace("\\?", "?")
    return re.sub(r"\s+", " ", t).strip().rstrip("…").removesuffix("...").strip()


def _lidos(caminho: str) -> dict[str, str]:
    return {e.get("name", ""): _texto(e) for e in ET.parse(caminho).getroot().iter("string") if e.get("translatable") != "false" and len(e) == 0}


def _serve(en: str, pt: str) -> bool:
    return (
        2 <= len(en) <= 90 and 1 <= len(pt) <= 120 and en != pt
        and not re.search(r"[%<>{}\\@#^]|https?:|\$\d", en + pt)
        and re.search(r"[A-Za-z]{2}", en) is not None
    )


def ler(caminho_em_ingles: str) -> Iterator[tuple[str, str]]:
    """Os pares de um arquivo values/strings.xml com o arquivo do lado em português do Brasil."""
    pasta, nome = os.path.split(caminho_em_ingles)
    traduzido = os.path.join(os.path.dirname(pasta), "values-pt-rBR", nome)
    if not os.path.exists(traduzido):
        return
    ingles, portugues = _lidos(caminho_em_ingles), _lidos(traduzido)
    for chave, en in ingles.items():
        pt = portugues.get(chave, "")
        if _serve(en, pt):
            yield en, pt


def ler_pasta(pasta: str) -> list[tuple[str, str]]:
    return [par for onde, _, nomes in sorted(os.walk(pasta)) if os.path.basename(onde) == "values" for nome in sorted(nomes) if nome.endswith(".xml") for par in ler(os.path.join(onde, nome))]


def escolher(apps: Iterable[Iterable[tuple[str, str]]]) -> list[tuple[str, str]]:
    """Um par por texto em inglês: a tradução que aparece em mais apps e, no empate, a do primeiro."""
    votos: dict[str, Counter] = {}
    escrita: dict[str, str] = {}
    for app in apps:
        for en, pt in dict.fromkeys(app):
            c = chave_de_frase(en)
            escrita.setdefault(c, en)
            votos.setdefault(c, Counter())[pt] += 1
    return [(escrita[c], v.most_common(1)[0][0]) for c, v in votos.items() if c]
