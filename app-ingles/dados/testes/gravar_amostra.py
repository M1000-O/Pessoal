"""Grava em app/src/test/resources/ os arquivos que os testes do Kotlin leem:
tabelas-amostra.bin (ArquivoDeTabelasTest.kt) e dicionario-amostra.bin (DicionarioTest.kt).

São a prova de que o Kotlin lê o que o Python grava. Rode de novo se o formato mudar:
    python3 -m dados.testes.gravar_amostra
"""

from dados.formato import gravar_dicionario
from dados.tabelas import gravar
from dados.testes import amostra

PASTA = "app/src/test/resources"

if __name__ == "__main__":
    gravar(f"{PASTA}/tabelas-amostra.bin", {
        "muitas": ((f"chave {i:06d}", f"valor {i}".encode()) for i in range(50_000)),
        "acentos": [(k, k.encode()) for k in sorted(["avó", "avô", "cão", "zebra", "água", "ação"], key=str.encode)],
        "vazia": [],
    })
    print(gravar_dicionario(f"{PASTA}/dicionario-amostra.bin", {"en": amostra.EN, "pt": amostra.PT}, amostra.FRASES, amostra.uso))
