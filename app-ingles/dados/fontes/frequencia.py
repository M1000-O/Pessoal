"""Quais palavras são mais usadas em cada língua (listas do wordfreq, CC BY-SA 4.0).

O app usa isso para reconhecer o idioma de um texto, ordenar sentidos, medir a
dificuldade de uma palavra e devolver acentos esquecidos ("voce" vira "você").
"""

import gzip
import struct
import unicodedata

LINGUAS = ("en", "pt", "es", "fr", "de", "it")


def _msgpack(d: bytes, p: int):
    """Só o pedaço do formato msgpack que as listas usam: textos, listas, mapas e números curtos."""
    t = d[p]
    p += 1
    if t < 0x80:
        return t, p
    if 0xA0 <= t < 0xC0 or t in (0xD9, 0xDA):
        n = t & 0x1F if t < 0xC0 else d[p] if t == 0xD9 else struct.unpack_from(">H", d, p)[0]
        p += 0 if t < 0xC0 else 1 if t == 0xD9 else 2
        return d[p:p + n].decode("utf-8"), p + n
    if 0x90 <= t < 0xA0 or t in (0xDC, 0xDD):
        n = t & 0x0F if t < 0xA0 else struct.unpack_from(">H" if t == 0xDC else ">I", d, p)[0]
        p += 0 if t < 0xA0 else 2 if t == 0xDC else 4
        itens = []
        for _ in range(n):
            item, p = _msgpack(d, p)
            itens.append(item)
        return itens, p
    if 0x80 <= t < 0x90:
        mapa = {}
        for _ in range(t & 0x0F):
            k, p = _msgpack(d, p)
            mapa[k], p = _msgpack(d, p)
        return mapa, p
    raise ValueError(f"byte inesperado na lista de frequência: {t:#x}")


def ler_wordfreq(caminho: str) -> dict[str, float]:
    """Devolve palavra → escala Zipf (7 é "the", 3 é rara, 1 é raríssima)."""
    with gzip.open(caminho, "rb") as f:
        faixas, _ = _msgpack(f.read(), 0)
    return {p: 9 - i / 100 for i, faixa in enumerate(faixas[1:]) for p in faixa}


def impressao(palavra: str) -> int:
    """FNV-1a de 32 bits com sinal, igual ao Frequencias.kt."""
    h = 0x811C9DC5
    for b in palavra.encode("utf-8"):
        h = (h ^ b) * 0x01000193 & 0xFFFFFFFF
    return h - (1 << 32) if h >= 1 << 31 else h


def gravar_frequencias(caminho: str, listas: dict[str, dict[str, float]]) -> int:
    """Grava: quantas palavras, quantas línguas, impressões em ordem e uma coluna por língua (Zipf × 30)."""
    linhas: dict[int, list[int]] = {}
    for coluna, freq in enumerate(listas.values()):
        for palavra, zipf in freq.items():
            linha = linhas.setdefault(impressao(palavra), [0] * len(listas))
            linha[coluna] = max(linha[coluna], min(255, round(zipf * 30)))
    ordem = sorted(linhas)
    with open(caminho, "wb") as f:
        f.write(struct.pack(">II", len(ordem), len(listas)))
        f.write(struct.pack(f">{len(ordem)}i", *ordem))
        for coluna in range(len(listas)):
            f.write(bytes(linhas[h][coluna] for h in ordem))
    return len(ordem)


def sem_acento(p: str) -> str:
    return "".join(c for c in unicodedata.normalize("NFD", p) if unicodedata.category(c) != "Mn")


def restaurar_acentos(freq: dict[str, float], folga: float = 1.4) -> dict[str, str]:
    """Forma sem acento → forma certa, só quando não há dúvida: a sem acento é bem mais
    rara e não existem duas formas acentuadas parecidas em uso ("avó" e "avô")."""
    formas: dict[str, list[tuple[float, str]]] = {}
    for palavra, zipf in freq.items():
        limpa = sem_acento(palavra)
        if limpa != palavra and zipf >= 2.5:
            formas.setdefault(limpa, []).append((zipf, palavra))
    certas = {}
    for limpa, opcoes in formas.items():
        opcoes.sort(reverse=True)
        zipf, certa = opcoes[0]
        rival = max(freq.get(limpa, 0), opcoes[1][0] if len(opcoes) > 1 else 0)
        if zipf - rival >= folga and (limpa in freq or zipf >= 3.5):
            certas[limpa] = certa
    return certas
