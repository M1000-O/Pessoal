"""Open English WordNet (CC BY 4.0) e OpenWordnet-PT (CC BY 4.0).

O primeiro diz os sentidos de cada palavra em inglês; o segundo, como se diz cada sentido em
português. Os dois usam números diferentes para o mesmo sentido, e o que os liga é a chave
que cada par de palavra e sentido tem no WordNet ("load%1:06:00::").
"""

import glob
import os
import re
from collections import defaultdict
from dataclasses import dataclass, field
from multiprocessing import Pool
from typing import Iterator

import yaml

from dados.fontes.proposta import Proposta, pela_ordem

# "e" são os nomes próprios.
CLASSES = {"n": "s", "v": "v", "a": "a", "s": "a", "r": "r", "e": "s"}


@dataclass
class Sentido:
    classe: str
    definicao: str
    traducoes: list[str]
    exemplos: list[str]
    sinonimos: list[str]
    """Quantas vezes o sentido apareceu nos textos que o WordNet contou."""
    uso: int
    numero: str
    nome_proprio: bool
    """O assunto do sentido no WordNet: "noun.person", "noun.location", "verb.motion"..."""
    area: str


@dataclass
class Rede:
    sentidos: dict[str, list[Sentido]] = field(default_factory=dict)

    def propostas(self) -> Iterator[Proposta]:
        for palavra, sentidos in self.sentidos.items():
            ordem = defaultdict(int)
            for s in sentidos:
                for i, traducao in enumerate(s.traducoes):
                    yield Proposta(palavra, s.classe, traducao, "openwordnet-pt", pela_ordem(ordem[s.classe]) * pela_ordem(i) ** 0.5)
                ordem[s.classe] += 1


def _abrir(caminho: str):
    with open(caminho, "rb") as f:
        # O leitor "Base" deixa tudo como texto; os outros leem "no" como falso e "1900" como número.
        return os.path.basename(caminho), yaml.load(f, Loader=getattr(yaml, "CBaseLoader", yaml.BaseLoader))


def _portugues(pasta: str) -> tuple[dict[str, tuple[str, int]], dict[str, list[str]]]:
    """Chave do sentido em inglês → (número do sentido, uso), e número do sentido → palavras em português."""
    chaves = {}
    with open(os.path.join(pasta, "own-en-wordsenses.ttl"), encoding="utf-8") as f:
        numero = chave = None
        for linha in f:
            if m := re.match(r"own-en:wordsense-(\d+-\w)-\d+ a owns:WordSense", linha):
                numero = m[1]
            elif m := re.match(r'\s+owns:senseKey "(.+)"', linha):
                chave = m[1]
            elif m := re.match(r'\s+owns:tagCount "(\d+)"', linha):
                chaves[chave] = (numero, int(m[1]))
    lemas, palavras = {}, defaultdict(list)
    with open(os.path.join(pasta, "own-pt-words.ttl"), encoding="utf-8") as f:
        ligacoes = []
        for linha in f:
            if m := re.match(r"own-pt:wordsense-(\d+-\w)-\d+ owns:word (own-pt:word-.+-\w) \.", linha):
                ligacoes.append((m[1], m[2]))
            elif m := re.match(r"(own-pt:word-.+-\w) a owns:Word", linha):
                palavra = m[1]
            elif m := re.match(r'\s+owns:lemma "(.+)"@pt', linha):
                lemas[palavra] = m[1]
    for numero, palavra in ligacoes:
        # O nome da palavra já é ela mesma, com traço baixo no lugar do espaço.
        palavras[numero].append(lemas.get(palavra) or palavra.removeprefix("own-pt:word-")[:-2].replace("_", " "))
    return chaves, palavras


def ler(pasta_en: str, pasta_pt: str) -> Rede:
    chaves, portugues = _portugues(pasta_pt)
    with Pool() as pool:
        arquivos = pool.map(_abrir, sorted(glob.glob(os.path.join(pasta_en, "*.yaml"))))
    entradas, grupos, areas = {}, {}, {}
    for nome, conteudo in arquivos:
        if nome.startswith("entries-"):
            entradas.update(conteudo)
        elif nome != "frames.yaml":
            grupos.update(conteudo)
            areas.update(dict.fromkeys(conteudo, nome.removesuffix(".yaml")))
    # Os grupos novos do inglês não têm número antigo; nos outros, qualquer palavra do grupo serve de ligação.
    numero_antigo = {}
    for classes in entradas.values():
        for dados in classes.values():
            for s in dados["sense"]:
                if s["id"] in chaves:
                    numero_antigo.setdefault(s["synset"], chaves[s["id"]][0])
    rede = Rede()
    for palavra, classes in entradas.items():
        for classe, dados in classes.items():
            for s in dados["sense"]:
                g = grupos[s["synset"]]
                exemplos = [e if isinstance(e, str) else e["text"] for e in g.get("example", [])]
                rede.sentidos.setdefault(palavra, []).append(Sentido(
                    CLASSES[classe[0]], g["definition"][0], list(dict.fromkeys(portugues.get(numero_antigo.get(s["synset"]), []))), exemplos,
                    [m for m in g["members"] if m != palavra], chaves.get(s["id"], ("", 0))[1], s["synset"], classe[0] == "e", areas[s["synset"]],
                ))
    return rede
