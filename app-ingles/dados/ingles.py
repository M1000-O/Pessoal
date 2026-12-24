"""As formas de cada palavra em inglês: went de go, children de child, bigger de big.

As irregulares vêm da lista curada e das exceções do WordNet; as outras saem das regras, e só
entram as que alguém usa de verdade (estão na lista de frequência).
"""

import os
import re
from typing import Callable

_LISTA = os.path.join(os.path.dirname(__file__), "curadoria", "irregulares.txt")
_PREFIXOS = re.compile(r"^(a|be|by|co|counter|cross|down|fore|for|hand|in|inter|mis|off|on|out|over|pre|re|re-|sub|un|under|un-|up|with)(?=.{2})")
_PLURAIS = {"person": ["people"], "penny": ["pennies", "pence"], "die": ["dice", "dies"]}
_SER = [("presente", "am"), ("presente", "is"), ("presente", "are"), ("passado", "was"), ("passado", "were"), ("particípio", "been"), ("gerúndio", "being")]
_RARA = 2.7


def ler_irregulares(caminho: str = _LISTA) -> dict[str, tuple[list[str], list[str]]]:
    with open(caminho, encoding="utf-8") as f:
        linhas = [linha.split("|") for linha in f if linha.strip() and not linha.startswith("#")]
    return {base.strip(): (passado.split(), participio.split()) for base, passado, participio in linhas}


def ler_excecoes(pasta: str) -> dict[str, dict[str, set[str]]]:
    """Listas *.exc do WordNet: classe → forma → palavras de que ela vem."""
    excecoes: dict[str, dict[str, set[str]]] = {"v": {}, "s": {}, "a": {}}
    for nome, classe in (("verb", "v"), ("noun", "s"), ("adj", "a"), ("adv", "a")):
        with open(os.path.join(pasta, f"{nome}.exc"), encoding="utf-8") as f:
            for linha in f:
                forma, *bases = linha.split()
                excecoes[classe].setdefault(forma, set()).update(bases)
    return excecoes


def _dobra(p: str) -> bool:
    return re.search(r"(^|[^aeiou])(qu)?[aeiouy][bdfgklmnprstvz]$", p) is not None and not p.endswith(("w", "x", "y"))


def _com_s(p: str) -> list[str]:
    if re.search(r"[^aeiou]y$", p):
        return [p[:-1] + "ies"]
    if p.endswith("z") and not p.endswith("zz"):
        return [p + "zes", p + "es"]
    if p.endswith("o"):
        return [p + "es", p + "s"]
    return [p + "es"] if re.search(r"(s|x|z|ch|sh)$", p) else [p + "s"]


def _com(p: str, final: str) -> list[str]:
    """As escritas possíveis de [p] com um final que começa por vogal: -ed, -er, -est, -ing."""
    if final == "ing":
        if p.endswith("ie"):
            return [p[:-2] + "ying"]
        if p.endswith("e"):
            return [p[:-1] + "ing", p + "ing"]
    elif p.endswith("e"):
        return [p + final[1:]]
    elif re.search(r"[^aeiou]y$", p):
        return [p[:-1] + "i" + final]
    if p.endswith("ic") and final in ("ed", "ing"):
        return [p + "k" + final]
    return [p + p[-1] + final, p + final] if _dobra(p) else [p + final]


class Formas:
    def __init__(self, uso: Callable[[str], float], excecoes: dict[str, dict[str, set[str]]]):
        """[uso]: quanto a palavra é usada, de 0 (ninguém) a 8."""
        self.uso = uso
        self.irregulares = ler_irregulares()
        self.verbos = excecoes.get("v", {})
        self._irregulares_de: dict[tuple[str, str], list[str]] = {}
        for classe, formas in excecoes.items():
            for forma, bases in formas.items():
                for base in bases:
                    self._irregulares_de.setdefault((classe, base), []).append(forma)

    def de(self, palavra: str, classes: set[str]) -> list[tuple[str, str]]:
        """Pares (tipo, forma), sem a própria palavra repetida em tipos que não mudam nada."""
        if palavra == "be":
            return list(_SER)
        achadas: list[tuple[str, str]] = []
        if "v" in classes:
            achadas += self._verbo(palavra)
        if "s" in classes:
            achadas += self._plural(palavra)
        if classes & {"a", "r"}:
            achadas += self._comparativo(palavra)
        return list(dict.fromkeys(par for par in achadas if par[1] != palavra))

    def de_uso(self, palavra: str, forma: str) -> bool:
        """Falso para "informations": existe na internet, mas não é para ensinar."""
        return self.uso(forma) >= self.uso(palavra) - _RARA

    def _melhor(self, opcoes: list[str]) -> list[str]:
        melhor = max(opcoes, key=self.uso)
        return [melhor] if self.uso(melhor) > 0 else []

    def _verbo(self, p: str) -> list[tuple[str, str]]:
        irregular = self.irregulares.get(p) or self._derivado(p)
        passado, participio = irregular or ([regular := self._melhor(_com(p, "ed"))][0], regular)
        existe = lambda formas: formas if p in self.irregulares else [f for f in formas if self.uso(f) > 0]
        return (
            [("3ª pessoa", f) for f in self._melhor(_com_s(p))]
            + [("passado", f) for f in existe(passado)]
            + [("particípio", f) for f in existe(participio)]
            + [("gerúndio", f) for f in self._melhor(_com(p, "ing"))]
        )

    def _derivado(self, p: str) -> tuple[list[str], list[str]] | None:
        prefixo = _PREFIXOS.match(p)
        if not prefixo or p[prefixo.end():] not in self.irregulares:
            return None
        inicio = prefixo[0]
        certas = lambda formas: [inicio + f for f in formas if p in self.verbos.get(inicio + f, ()) or inicio + f == p]
        passado, participio = map(certas, self.irregulares[p[prefixo.end():]])
        return (passado, participio) if passado and participio else None

    def _plural(self, p: str) -> list[tuple[str, str]]:
        if p in _PLURAIS:
            return [("plural", f) for f in _PLURAIS[p]]
        irregulares = sorted((f for f in self._irregulares_de.get(("s", p), []) if self.uso(f) > 0), key=lambda f: -self.uso(f))
        return [("plural", f) for f in irregulares[:2] or self._melhor(_com_s(p))]

    def _comparativo(self, p: str) -> list[tuple[str, str]]:
        irregulares = self._irregulares_de.get(("a", p), [])
        mais = [f for f in irregulares if f.endswith("er") or f in ("worse", "less", "more")]
        mais_de_todos = [f for f in irregulares if f.endswith("st")]
        if not (mais and mais_de_todos):
            mais, mais_de_todos = self._melhor(_com(p, "er")), self._melhor(_com(p, "est"))
            if not (mais and mais_de_todos and min(self.uso(mais[0]), self.uso(mais_de_todos[0])) >= 1.5):
                return []
        return [("comparativo", f) for f in mais] + [("superlativo", f) for f in mais_de_todos]
