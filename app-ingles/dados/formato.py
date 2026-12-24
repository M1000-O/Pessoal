"""O que vai dentro do dicionário do app. Quem lê é o Dicionario.kt.

    en, pt                 chave(palavra) → frequência em dois algarismos (00 a 80) + JSON com os verbetes
    expr_en, expr_pt       primeira palavra → as expressões que começam com ela
    niveis                 A1 a C2 → as palavras em inglês do nível, as mais usadas primeiro
    sugestoes              começo de palavra (1 a 3 letras) → [["word","en"], ...], as mais usadas primeiro
    frases                 número → "inglês<tab>português"
    memoria_en, memoria_pt chave_de_frase → números das frases com esse texto, separados por espaço

Um verbete é um objeto com estas partes, e parte vazia não é gravada:

    p   a palavra como se escreve            us, uk  pronúncia americana e britânica
    n   nível, de A1 a C2                    t  [[classe, tradução, votos], ...], a melhor primeiro
    s   [[classe, definição, [traduções], [marcas]], ...]
    f   [[tipo, forma], ...]                 y  sinônimos
    x   expressões com a palavra             e  números das frases de exemplo
    de  [[palavra de origem, tipo], ...], quando é uma forma de outra: went → [["go", "passado"]]
"""

import json
from typing import Callable, Iterable

from dados.chave import chave, chave_de_frase
from dados.tabelas import gravar

LINGUAS = ("en", "pt")
SUGESTOES = 14


def _json(valor) -> bytes:
    return json.dumps(valor, ensure_ascii=False, separators=(",", ":")).encode("utf-8")


def _ordenada(tabela: dict[str, bytes]) -> list[tuple[str, bytes]]:
    return sorted(tabela.items(), key=lambda kv: kv[0].encode("utf-8"))


def gravar_dicionario(caminho: str, verbetes: dict[str, Iterable[dict]], frases: list[tuple[str, str]], frequencia: Callable[[str, str], float]) -> dict[str, int]:
    """Grava o dicionário. Os verbetes de mesma chave ficam na ordem em que chegam.

    [frequencia] recebe a palavra e a língua e devolve o quanto ela é usada, de 0 a 8. Devolve o tamanho de cada tabela.
    """
    tabelas: dict[str, dict[str, bytes]] = {}
    comecos: dict[str, list[tuple[float, str, str]]] = {}
    niveis: dict[str, list[tuple[float, str]]] = {}
    for lingua in LINGUAS:
        grupos: dict[str, list[dict]] = {}
        expressoes: dict[str, list[str]] = {}
        for v in verbetes[lingua]:
            c = chave(v["p"])
            if not c:
                continue
            grupos.setdefault(c, []).append({k: x for k, x in v.items() if x})
            if " " in c:
                lista = expressoes.setdefault(c.split(" ")[0], [])
                if v["p"] not in lista:
                    lista.append(v["p"])
        tabela = {}
        for c, grupo in grupos.items():
            usada = max(0.0, min(8.0, max(frequencia(v["p"], lingua) for v in grupo)))
            tabela[c] = f"{round(usada * 10):02d}".encode() + _json(grupo)
            if lingua == "en":
                for v in grupo:
                    if v.get("n") and v.get("t"):
                        niveis.setdefault(v["n"], []).append((-frequencia(v["p"], lingua), v["p"]))
            for n in range(1, min(3, len(c)) + 1):
                comecos.setdefault(c[:n], []).append((-usada, grupo[0]["p"], lingua))
        tabelas[lingua] = tabela
        tabelas[f"expr_{lingua}"] = {k: _json(x) for k, x in expressoes.items()}
    tabelas["sugestoes"] = {k: _json([[p, lingua] for _, p, lingua in sorted(x)[:SUGESTOES]]) for k, x in comecos.items()}
    tabelas["niveis"] = {n: _json([p for _, p in sorted(x)]) for n, x in niveis.items()}
    tabelas["frases"] = {str(i): f"{en}\t{pt}".encode("utf-8") for i, (en, pt) in enumerate(frases)}
    for coluna, lingua in enumerate(LINGUAS):
        memoria: dict[str, list[str]] = {}
        for i, par in enumerate(frases):
            memoria.setdefault(chave_de_frase(par[coluna]), []).append(str(i))
        tabelas[f"memoria_{lingua}"] = {k: " ".join(x).encode() for k, x in memoria.items() if k}
    gravar(caminho, {nome: _ordenada(t) for nome, t in tabelas.items()})
    return {nome: len(t) for nome, t in tabelas.items()}
