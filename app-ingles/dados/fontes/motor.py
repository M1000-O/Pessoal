"""A opinião do próprio tradutor do app sobre cada palavra: sozinha e dentro de uma frase curta."""

import re
from collections import Counter
from typing import Iterable

_FRASES = {
    "en": {"s": "This is the {}.", "v": "I want to {}.", "a": "It is very {}."},
    "pt": {"s": "Este é o {}.", "v": "Eu quero {}.", "a": "É muito {}."},
}
_RESPOSTAS = {
    "en": {
        "": r"(.+)",
        "s": r"(?:est[ea]s?|ess[ea]s?|isto|isso|aquel[ea]s?|aqui) (?:é|são|está|estão) (?:(?:o|a|os|as) )?(.+)",
        "v": r"(?:eu )?quero (?!que )(.+)",
        "a": r"(?:(?:isso|isto|el[ea]) )?(?:é|está|fica) muito (.+)",
    },
    "pt": {
        "": r"(?:the |to )?(.+)",
        "s": r"(?:this|that|it|here)(?:'s| is) (?:(?:the|a|an|my) )?(.+)",
        "v": r"i (?:want|wanna|would like) (?:to )?(.+)",
        "a": r"(?:it|this|that|he|she)(?:'s| is) (?:very|really|so|too|quite) (?:much )?(.+)",
    },
}


def perguntas(palavras: Iterable[tuple[str, Iterable[str]]], de: str) -> list[tuple[str, str, str]]:
    """(palavra, classe, texto a traduzir); a classe vazia é a palavra sozinha."""
    feitas = []
    for palavra, classes in palavras:
        feitas.append((palavra, "", palavra))
        feitas += [(palavra, c, _FRASES[de][c].format(palavra)) for c in classes if c in _FRASES[de]]
    return feitas


def resposta(de: str, classe: str, saida: str) -> str | None:
    achada = re.fullmatch(_RESPOSTAS[de][classe], saida.strip().rstrip(" .!?"), re.I)
    return achada[1].strip() if achada else None


def _soltas(texto: str) -> Counter:
    t = texto.lower().replace("’", "'")
    for curta, inteira in (("n't", " not"), ("'re", " are"), ("'m", " am"), ("'ll", " will"), ("'ve", " have"), ("'s", " is")):
        t = t.replace(curta, inteira)
    return Counter(re.findall(r"[a-z]+", t))


def combina(original: str, volta: str) -> bool:
    """Se a frase traduzida e trazida de volta diz o mesmo: pega a maior parte dos exemplos mal traduzidos."""
    a, b = _soltas(original), _soltas(volta)
    iguais = sum((a & b).values())
    return bool(iguais) and 2 * iguais / (sum(a.values()) + sum(b.values())) >= 0.8
