"""A mesma conta de Chave.kt: as duas têm de dar resultados iguais."""

import unicodedata

_TROCAS = {**dict.fromkeys("’‘ʼ`´′", "'"), **dict.fromkeys("“”„«»″", '"'), **dict.fromkeys("‐‑‒–−", "-")}


def chave(texto: str) -> str:
    aberto = unicodedata.normalize("NFD", texto.lower())
    limpo = "".join(_TROCAS.get(c, " " if c.isspace() else c) for c in aberto if unicodedata.category(c) != "Mn")
    return " ".join(limpo.split())
