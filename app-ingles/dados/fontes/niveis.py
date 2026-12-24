"""Nível de cada palavra em inglês, de A1 a C2: CEFR-J 1.5 e Octanove 1.0 (Open Language Profiles)."""

import csv


def ler(caminhos: list[str]) -> dict[str, str]:
    """Palavra → o nível mais fácil em que ela aparece. As listas vêm da mais confiável para a menos."""
    todos: dict[str, str] = {}
    for caminho in caminhos:
        desta: dict[str, str] = {}
        with open(caminho, encoding="utf-8", newline="") as f:
            for linha in csv.DictReader(f):
                for palavra in linha["headword"].split("/"):
                    if palavra := palavra.strip():
                        desta[palavra] = min(desta.get(palavra, "C2"), linha["CEFR"].strip())
        todos = {**desta, **todos}
    return todos
