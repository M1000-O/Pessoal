"""Arquivo compacto do dicionário: tabelas ordenadas, em blocos comprimidos.

O app lê este arquivo direto, sem descompactar no aparelho. O leitor em Kotlin é o
ArquivoDeTabelas.kt; o formato é este, com números em little-endian:

    cabeçalho  "INGLES1\\n", u64 tamanho total do arquivo, u32 quantas tabelas
    tabela     u16 + nome, u32 registros, u32 blocos, u64 início do índice, u32 tamanho
    bloco      deflate de vários registros: u16 + chave, u32 + valor
    índice     deflate, por bloco: u16 + primeira chave, u64 início, u32 comprimido, u32 aberto
"""

import struct
import zlib
from typing import Iterable, Iterator

MARCA = b"INGLES1\n"
BLOCO = 64 * 1024


def _comprimir(dados: bytes) -> bytes:
    c = zlib.compressobj(9, zlib.DEFLATED, -15, 9)
    return c.compress(dados) + c.flush()


def _abrir(dados: bytes) -> bytes:
    return zlib.decompress(dados, -15)


def _texto(t: str) -> bytes:
    b = t.encode("utf-8")
    return struct.pack("<H", len(b)) + b


def gravar(caminho: str, tabelas: dict[str, Iterable[tuple[str, bytes]]]) -> None:
    """Grava as tabelas. As chaves de cada uma precisam vir em ordem crescente, sem repetir."""
    resumo = []
    with open(caminho, "wb") as f:
        f.write(b"\0" * (len(MARCA) + 12 + sum(len(_texto(n)) + 20 for n in tabelas)))
        for nome, registros in tabelas.items():
            blocos, atual, primeira, anterior, total = [], bytearray(), b"", None, 0

            def fechar():
                if atual:
                    c = _comprimir(bytes(atual))
                    blocos.append((primeira, f.tell(), len(c), len(atual)))
                    f.write(c)
                    atual.clear()

            for chave, valor in registros:
                b = chave.encode("utf-8")
                if anterior is not None and b <= anterior:
                    raise ValueError(f"chave {'repetida' if b == anterior else 'fora de ordem'} em {nome}: {chave!r}")
                anterior = b
                if not atual:
                    primeira = b
                atual += struct.pack("<H", len(b)) + b + struct.pack("<I", len(valor)) + valor
                total += 1
                if len(atual) >= BLOCO:
                    fechar()
            fechar()
            indice = _comprimir(b"".join(
                struct.pack("<H", len(p)) + p + struct.pack("<QII", ini, comp, aberto) for p, ini, comp, aberto in blocos))
            resumo.append((nome, total, len(blocos), f.tell(), len(indice)))
            f.write(indice)
        tamanho = f.tell()
        f.seek(0)
        f.write(MARCA + struct.pack("<QI", tamanho, len(resumo)))
        for nome, total, blocos, inicio, comp in resumo:
            f.write(_texto(nome) + struct.pack("<IIQI", total, blocos, inicio, comp))


class Leitor:
    """Leitura simples, usada para conferir o que foi gravado."""

    def __init__(self, caminho: str):
        self._dados = open(caminho, "rb").read()
        if not self._dados.startswith(MARCA):
            raise ValueError("não é um arquivo de tabelas")
        tamanho, quantas = struct.unpack_from("<QI", self._dados, len(MARCA))
        if tamanho != len(self._dados):
            raise ValueError("arquivo incompleto")
        self._tabelas, p = {}, len(MARCA) + 12
        for _ in range(quantas):
            n, = struct.unpack_from("<H", self._dados, p)
            nome = self._dados[p + 2:p + 2 + n].decode()
            self._tabelas[nome] = struct.unpack_from("<IIQI", self._dados, p + 2 + n)
            p += 2 + n + 20

    def total(self, nome: str) -> int:
        return self._tabelas[nome][0]

    def percorrer(self, nome: str) -> Iterator[tuple[str, bytes]]:
        _, blocos, inicio, comp = self._tabelas[nome]
        indice, p = _abrir(self._dados[inicio:inicio + comp]) if blocos else b"", 0
        for _ in range(blocos):
            n, = struct.unpack_from("<H", indice, p)
            ini, c, _aberto = struct.unpack_from("<QII", indice, p + 2 + n)
            p += 2 + n + 16
            bloco, q = _abrir(self._dados[ini:ini + c]), 0
            while q < len(bloco):
                k, = struct.unpack_from("<H", bloco, q)
                chave = bloco[q + 2:q + 2 + k].decode()
                v, = struct.unpack_from("<I", bloco, q + 2 + k)
                q += 6 + k
                yield chave, bloco[q:q + v]
                q += v
