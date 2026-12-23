"""Grava app/src/test/resources/tabelas-amostra.bin, lido pelo ArquivoDeTabelasTest.kt.

É a prova de que o Kotlin lê o que o Python grava. Rode de novo se o formato mudar:
    python3 -m dados.testes.gravar_amostra
"""

from dados.tabelas import gravar

DESTINO = "app/src/test/resources/tabelas-amostra.bin"

if __name__ == "__main__":
    gravar(DESTINO, {
        "muitas": ((f"chave {i:06d}", f"valor {i}".encode()) for i in range(50_000)),
        "acentos": [(k, k.encode()) for k in sorted(["avó", "avô", "cão", "zebra", "água", "ação"], key=str.encode)],
        "vazia": [],
    })
