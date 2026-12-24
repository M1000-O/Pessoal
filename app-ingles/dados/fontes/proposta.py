"""O que toda base de tradução devolve: "esta palavra em inglês pode ser esta em português"."""

from dataclasses import dataclass


@dataclass(frozen=True)
class Proposta:
    en: str
    """A mesma sigla de Classe, em Verbete.kt; vazia quando a base não diz."""
    classe: str
    pt: str
    fonte: str
    """1 para a primeira tradução do primeiro sentido; as seguintes valem menos."""
    peso: float = 1.0
    """"portugal", "antigo", "raro", "gíria"..."""
    marcas: frozenset[str] = frozenset()


def pela_ordem(posicao: int) -> float:
    """Quanto vale a tradução que está em [posicao] na lista de uma base: 1, 0,71, 0,58, 0,5..."""
    return (posicao + 1) ** -0.5
