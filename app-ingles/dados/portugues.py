"""O que o dicionário precisa saber de português: limpar o que vem das bases, trocar o que é de
Portugal pelo que se diz no Brasil e listar as formas de cada palavra."""

import re
from typing import Callable

from dados.conjugar import conjugar

_ARTIGO = re.compile(r"^(o|a|os|as|um|uma) (?=\S)", re.I)
_FERIADOS = {"natal", "páscoa", "ramadã", "quaresma", "pentecostes"}
_ANTIGAS = ((r"[qg]ü(?=[eiéí])", lambda m: m[0].replace("ü", "u")), (r"éi(?=[ao])", "ei"), (r"ói(?=[aoc])", "oi"), (r"ôo", "oo"), (r"êem", "eem"))
# Na ordem em que uma forma é lembrada: "fala" é antes "ele fala" do que "fala tu".
_TEMPOS = (
    ("pres", "presente"), ("perf", "passado"), ("imperf", "passado"), ("ger", "gerúndio"), ("part", "particípio"), ("subj", "ordem"), ("imp_tu", "ordem"),
    ("fut", "futuro"), ("cond", "condicional"), ("subj_imperf", "passado"), ("subj_fut", "futuro"), ("mqp", "passado"), ("inf_p", "infinitivo"),
)


def _plurais(p: str) -> list[str]:
    if p.endswith("ão"):
        return [p[:-2] + f for f in ("ões", "ãos", "ães")]
    if p.endswith("m"):
        return [p[:-1] + "ns"]
    if p.endswith("il"):
        return [p[:-2] + "is", p[:-2] + "eis"]
    if re.search(r"[aeou]l$", p):
        aberta = {"a": "ais", "e": "éis", "o": "óis", "u": "uis"}[p[-2]]
        return [p[:-2] + aberta] + ([p[:-2] + "eis"] if p[-2] == "e" else [])
    if p.endswith("ês"):
        return [p[:-2] + "eses"]
    if re.search(r"[íáéóú]s$", p):
        return [p + "es", p[:-2] + {"í": "i", "á": "a", "é": "e", "ó": "o", "ú": "u"}[p[-2]] + "ses"]
    if re.search(r"[rz]$", p):
        return [p + "es"]
    return [] if re.search(r"[sx]$", p) else [p + "s"]


def _femininos(p: str) -> list[str]:
    if p.endswith("ão"):
        return [p[:-2] + f for f in ("ã", "ona", "oa")]
    if p.endswith("ês"):
        return [p[:-2] + "esa"]
    if p.endswith("eu"):
        return [p[:-2] + "eia"]
    if p.endswith("o"):
        return [p[:-1] + "a"]
    return [p + "a"] if re.search(r"(or|ol|u)$", p) else []


class Portugues:
    def __init__(self, uso: Callable[[str], float], conhece: Callable[[str], bool], de_portugal: str = "", acentos: dict[str, str] | None = None):
        """[uso]: quanto a palavra é usada, de 0 a 8. [conhece]: o corretor ortográfico. [de_portugal]: a lista
        brasileiro.txt. [acentos]: palavra que costumam escrever sem acento → a certa."""
        self.uso = uso
        self._acentos = acentos or {}
        self._conhece = conhece
        self._existe: dict[str, bool] = {}
        self._trocas: dict[str, list[tuple[str, set[str]]]] = {}
        for linha in de_portugal.splitlines():
            campos = [c.strip() for c in linha.split("|")]
            if linha.startswith("#") or len(campos) < 2 or "!" in linha or "<" in linha or "(" in linha:
                continue
            so_se = set(re.split(r"[\s,]+", campos[3])) - {""} if len(campos) > 3 else set()
            de, para = ([re.sub(r"[{}]", "", x) for x in c.split("/")] for c in campos[:2])
            for i, forma in enumerate(de):
                self._trocas.setdefault(forma, []).append((para[min(i, len(para) - 1)], so_se))

    def existe(self, palavra: str) -> bool:
        if palavra not in self._existe:
            self._existe[palavra] = self.uso(palavra.lower()) >= 3.0 or self._conhece(palavra)
        return self._existe[palavra]

    def limpar(self, texto: str, classe: str, nome: bool = False) -> str | None:
        """A tradução pronta para mostrar, ou nulo quando não é português. [nome]: é um nome próprio, e a maiúscula fica."""
        t = re.sub(r"\([^)]*\)|\[[^\]]*\]", " ", texto).replace("’", "'").replace("_", " ")
        t = re.sub(r"\s+", " ", t).strip(" .,;:!?\"'-")
        if classe in ("s", "a", "") and " " in t:
            t = _ARTIGO.sub("", t)
        if not t or len(t) > 48 or re.search(r"[0-9@/=<>*]", t):
            return None
        if not nome:
            t = " ".join(p.lower() if self._sem_maiuscula(p) else p for p in t.split(" "))
        palavras = [self._de_hoje(p) for p in t.split(" ")]
        return " ".join(palavras) if all(palavras) else None

    def _sem_maiuscula(self, p: str) -> bool:
        """"Segunda-feira" e "Inglês" perdem a maiúscula; "Londres" não, porque "londres" não existe; "TV" também não."""
        minuscula = p.lower()
        return p[:1].isupper() and p[1:] == minuscula[1:] and minuscula not in _FERIADOS and (self._conhece(minuscula) or self.uso(minuscula) >= 3.0 and not self._conhece(p))

    def _de_hoje(self, palavra: str) -> str | None:
        if palavra in self._acentos and not self._conhece(palavra):
            palavra = self._acentos[palavra]
        if not palavra[:1].isalpha() or self.existe(palavra):
            return palavra
        for antiga, nova in _ANTIGAS:
            trocada = re.sub(antiga, nova, palavra)
            if trocada != palavra and self.existe(trocada):
                return trocada
        if "-" in palavra:
            partes = [self._de_hoje(p) for p in palavra.split("-")]
            return "-".join(partes) if all(partes) else None
        return None

    def brasileira(self, texto: str, ingles: str) -> tuple[str, bool]:
        """A palavra como se diz no Brasil, e se ela era de Portugal."""
        palavras = set(ingles.lower().split())
        for para, so_se in self._trocas.get(texto, ()):
            if not so_se or any(p == s or s.endswith("*") and p.startswith(s[:-1]) for s in so_se for p in palavras):
                return para, para != texto
        return texto, False

    def formas(self, palavra: str, classes: set[str]) -> list[tuple[str, str]]:
        """Pares (tipo, forma), só com as formas que alguém usa."""
        achadas: list[tuple[str, str]] = []
        if "v" in classes and " " not in palavra:
            achadas += self._verbo(palavra)
        if classes & {"s", "a", "n"} and " " not in palavra:
            plural = self._melhor(_plurais(palavra))
            achadas += [("plural", f) for f in plural]
            if "a" in classes:
                for feminino in self._melhor(_femininos(palavra)):
                    achadas += [("feminino", feminino)] + [("feminino plural", f) for f in self._melhor(_plurais(feminino))]
        vistas = {palavra}
        return [par for par in achadas if not (par[1] in vistas or vistas.add(par[1]))]

    def _melhor(self, opcoes: list[str]) -> list[str]:
        melhor = max(opcoes, key=self.uso, default="")
        return [melhor] if melhor and self.uso(melhor) > 0 else []

    def _verbo(self, verbo: str) -> list[tuple[str, str]]:
        try:
            tempos = conjugar(verbo)
        except ValueError:
            return []
        formas = []
        for tempo, nome in _TEMPOS:
            lista = tempos[tempo] if isinstance(tempos[tempo], (list, tuple)) else [tempos[tempo]]
            formas += [(nome, f) for f in lista if self.uso(f) > 0]
        return formas
