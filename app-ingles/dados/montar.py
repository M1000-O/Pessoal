"""Junta todas as bases em um dicionário só.

Cada tradução ganha pontos de cada base que a dá, da opinião do tradutor, das frases em que ela
aparece e do quanto é usada no dia a dia. A de mais pontos vem primeiro, então o que várias bases
confirmam fica na frente do que só uma diz.
"""

import re
from collections import Counter, defaultdict
from dataclasses import dataclass, field

from dados.fontes.proposta import Proposta, pela_ordem
from dados.fontes.wordnet import Sentido
from dados.ingles import Formas
from dados.portugues import Portugues

# Quanto vale cada base para quem procura a palavra em inglês e para quem procura em português.
PESOS = {
    "en": {"curadoria-en": 12, "curadoria-pt": 1, "wikcionario": 1.2, "wikcionario-pt": 0.8, "openwordnet-pt": 1.0, "freedict": 0.8, "freedict-pt": 0.5, "motor": 0.7, "motor-frase": 0.8, "motor-pt": 0.4, "motor-pt-frase": 0.4, "motor-igual": 0.3},
    "pt": {"curadoria-pt": 12, "curadoria-en": 1, "wikcionario": 0.8, "wikcionario-pt": 1.2, "openwordnet-pt": 0.7, "freedict": 0.5, "freedict-pt": 0.9, "motor": 0.4, "motor-frase": 0.4, "motor-pt": 0.9, "motor-pt-frase": 0.9, "motor-igual": 0.3},
}
USO, OPINIOES, FRASES = 0.5, 0.3, 1.5
# A tradução de uma classe em que a palavra quase não aparece vale até esta parte a menos: "throw" é antes "lançar" que "lançamento".
CLASSE = 0.45
SO_DE_PORTUGAL = 0.5
MAXIMO_DE_TRADUCOES, MAXIMO_DE_SENTIDOS, MAXIMO_DE_EXPRESSOES, MAXIMO_DE_EXEMPLOS = 12, 8, 30, 4
# Quanto do uso de uma palavra cai em cada forma: serve para saber se "saw" é antes "viu" ou "serra".
PARTE_DO_USO = {"passado": 0.35, "particípio": 0.25, "gerúndio": 0.15, "3ª pessoa": 0.15, "presente": 0.3, "plural": 0.3, "comparativo": 0.1, "superlativo": 0.1}
_TAXONOMIA = re.compile(r"^(genus|family|order|class|suborder|subfamily|superfamily|phylum|division|tribe|subclass|superorder|subphylum|kingdom|subgenus|subkingdom) ")
_LIGACAO = set("a an the to of in on at by for from with and or as is be it one's someone something somebody one up down out off over away".split())
_INFINITIVO = re.compile(r"^(não |se |ser |estar )*[^\W\d_]*([aeio]r|ôr)(-(se|lo|la|los|las|lhe))?( |$)")
_PALAVRA = re.compile(r"[^\W\d_]+(?:['’-][^\W\d_]+)*")


@dataclass
class Bases:
    propostas: list[Proposta]
    """Palavra em inglês → sentidos do WordNet."""
    sentidos: dict[str, list[Sentido]]
    americana: dict[str, str]
    britanica: dict[str, str]
    niveis: dict[str, str]
    """Pares traduzidos por gente: servem de exemplo e de tradução pronta."""
    frases: list[tuple[str, str]]
    """Pares traduzidos pelo motor: só entram como exemplo de palavra que não tem outro."""
    exemplos: list[tuple[str, str]]
    basicas_en: list[tuple[str, str, list[str]]]
    basicas_pt: list[tuple[str, str, list[str]]]
    """Traduções escolhidas à mão para palavras que as bases traduzem mal."""
    escolhidas: list[tuple[str, str, list[str]]]
    uso_en: dict[str, float]
    uso_pt: dict[str, float]
    formas_en: Formas
    portugues: Portugues
    """Palavra em português → classes que ela pode ter."""
    classes_pt: dict[str, set[str]]
    """Pares de telas de apps: só servem de tradução pronta."""
    telas: list[tuple[str, str]] = field(default_factory=list)


@dataclass
class _Par:
    fontes: dict[str, float] = field(default_factory=dict)
    portugal: bool = False


def ler_basicas(caminho: str) -> list[tuple[str, str, list[str]]]:
    with open(caminho, encoding="utf-8") as f:
        linhas = [[c.strip() for c in linha.split(" | ")] for linha in f if linha.strip() and not linha.startswith("#")]
    return [(palavra, classe, [t.strip() for t in traducoes.split(";")]) for palavra, classe, traducoes in linhas]


def uso_de(uso: dict[str, float], texto: str) -> float:
    """Quanto se usa uma palavra ou expressão; a expressão vale menos que a sua palavra mais rara."""
    notas = [uso.get(p, 0.0) for p in _PALAVRA.findall(texto.lower().replace("’", "'"))]
    return max(0.0, min(notas) - 0.6 * (len(notas) - 1)) if notas else 0.0


def montar(bases: Bases) -> tuple[dict[str, list[dict]], list[tuple[str, str]], int]:
    """Devolve os verbetes de cada língua, as frases que eles citam e quantas delas foram traduzidas por gente."""
    return _Montagem(bases).fazer()


class _Montagem:
    def __init__(self, bases: Bases):
        self.b = bases
        self.classes_en: dict[str, Counter] = defaultdict(Counter)
        for palavra, sentidos in bases.sentidos.items():
            for s in sentidos:
                self.classes_en[palavra][s.classe] += 1 + s.uso
        self.basicas = {"en": {p for p, _, _ in bases.basicas_en}, "pt": {p for p, _, _ in bases.basicas_pt}}
        for palavra, classe, _ in bases.basicas_en:
            self.classes_en[palavra][classe] += 1
        self.pares: dict[tuple[str, str, str], _Par] = {}
        for p in bases.propostas:
            self._somar(p)
        self._somar_basicas()
        self.de: dict[str, dict[str, list[tuple[str, str, _Par]]]] = {"en": defaultdict(list), "pt": defaultdict(list)}
        for (en, classe, pt), par in self.pares.items():
            self.de["en"][en].append((classe, pt, par))
            # "chegar ao redor", que só o motor disse, não é expressão que alguém procure em português.
            if "(" not in pt and (" " not in pt or any(not f.startswith("motor") for f in par.fontes)):
                self.de["pt"][pt].append((classe, en, par))
        self.proprias: dict[tuple[str, str], bool] = {}
        self.a_mao: dict[str, dict[str, set[tuple[str, str]]]] = {"en": defaultdict(set), "pt": defaultdict(set)}
        for lingua, lista in (("en", bases.basicas_en + bases.escolhidas), ("pt", bases.basicas_pt)):
            for palavra, classe, traducoes in lista:
                self.a_mao[lingua][palavra] |= {(classe, t) for t in traducoes}
        self.formas: dict[str, dict[str, list[tuple[str, str]]]] = {"en": {}, "pt": {}}
        self.origens: dict[str, dict[str, list[tuple[str, str]]]] = {"en": defaultdict(list), "pt": defaultdict(list)}
        self._flexionar()
        self._ler_frases()
        self.pontuadas = {lingua: {p: self._ordenar(lingua, p) for p in self.de[lingua]} for lingua in ("en", "pt")}

    # --- Juntar o que as bases dizem ---

    def _certa(self, ingles: str) -> str:
        """"English", "english" e "ENGLISH" são a mesma: vale a escrita que o WordNet conhece."""
        en = re.sub(r"\s+", " ", ingles.replace("_", " ").replace("’", "'")).strip(" .,;:!?")
        return en if en in self.classes_en else en.lower() if en.lower() in self.classes_en or not en[:1].isupper() else en

    def _somar(self, p: Proposta) -> None:
        en = self._certa(p.en.removeprefix("to ") if p.classe in ("v", "") else p.en)
        sentidos = self.b.sentidos.get(en, ())
        pt = self.b.portugues.limpar(p.pt, p.classe, nome=all(s.nome_proprio for s in sentidos) if sentidos else en[:1].isupper() and en not in self.classes_en)
        if not en or len(en) > 60 or pt is None or _TAXONOMIA.match(en):
            return
        if p.classe == "v" and not _INFINITIVO.match(pt) or p.classe and p.fonte.startswith("motor") and p.classe not in self.classes_en.get(en, p.classe):
            return
        pt, trocada = self.b.portugues.brasileira(pt, en)
        par = self.pares.setdefault((en, p.classe or self._classe(en, pt), pt), _Par())
        par.fontes[p.fonte] = max(par.fontes.get(p.fonte, 0.0), p.peso)
        par.portugal = "portugal" in p.marcas and not trocada or par.portugal

    def _somar_basicas(self) -> None:
        # A ordem escolhida à mão manda: primeiro a das linhas da palavra, depois a de cada linha.
        linhas: Counter = Counter()
        for palavra, classe, traducoes in self.b.basicas_en + self.b.escolhidas:
            for i, pt in enumerate(traducoes):
                self.pares.setdefault((palavra, classe, pt), _Par()).fontes["curadoria-en"] = max(0.3, 1 - 0.3 * linhas[palavra] - 0.06 * i)
            linhas[palavra] += 1
        linhas.clear()
        for palavra, classe, traducoes in self.b.basicas_pt:
            for i, en in enumerate(traducoes):
                self.pares.setdefault((en if en == "I" else self._certa(en), classe, palavra), _Par()).fontes["curadoria-pt"] = max(0.3, 1 - 0.3 * linhas[palavra] - 0.06 * i)
            linhas[palavra] += 1

    def _classe(self, en: str, pt: str) -> str:
        """A classe de um par, quando a base não diz: a que serve para as duas palavras."""
        ingles, primeira = self.classes_en.get(en, Counter()), pt.split(" ")[0].removesuffix("-se")
        if "v" in self.b.classes_pt.get(primeira, ()) and ("v" in ingles or not ingles) and "s" not in self.b.classes_pt.get(pt, ()):
            return "v"
        juntas = self.b.classes_pt.get(pt, set()) & set(ingles)
        if juntas:
            return max(juntas, key=lambda c: (ingles[c], c))
        if pt.endswith("mente"):
            return "r"
        if "a" in ingles and re.search(r"([aei]d|[oa]s)[oa]$|vel$|nte$", primeira):
            return "a"
        outras = [c for c in ingles if c != "v" or "v" in self.b.classes_pt.get(primeira, ())]
        if outras:
            return max(outras, key=lambda c: (ingles[c], c))
        portuguesas = self.b.classes_pt.get(pt, set())
        return next(iter(portuguesas)) if len(portuguesas) == 1 else "o"

    # --- Formas: plural, passado, feminino ---

    def _flexionar(self) -> None:
        for en in list(self.de["en"]) + [p for p in self.b.sentidos if p not in self.de["en"]]:
            if " " in en or not en.islower() and en != "I":
                continue
            classes = {c for c, _, _ in self.de["en"].get(en, ())} | set(self.classes_en.get(en, ()))
            if classes & {"p", "d", "e", "c"} and "v" not in classes or len(en) < 2:
                continue
            usadas = [(tipo, f) for tipo, f in self.b.formas_en.de(en, classes) if tipo not in ("plural", "3ª pessoa", "comparativo", "superlativo") or self.b.uso_en.get(f, 0) <= self.b.uso_en.get(en, 0) + 1.2]
            self._guardar_formas("en", en, usadas)
        for pt in list(self.de["pt"]):
            if " " in pt or not pt.islower() or len(pt) < 2:
                continue
            classes = {c for c, _, _ in self.de["pt"][pt]} | self.b.classes_pt.get(pt, set())
            if classes & {"p", "d", "e", "c"} and "v" not in classes:
                continue
            self._guardar_formas("pt", pt, self.b.portugues.formas(pt, classes))

    def _guardar_formas(self, lingua: str, palavra: str, formas: list[tuple[str, str]]) -> None:
        if formas:
            self.formas[lingua][palavra] = formas
        for tipo, forma in formas:
            self.origens[lingua][forma].append((palavra, tipo))

    def bases_de(self, palavra: str, lingua: str) -> set[str]:
        return {palavra} | {origem for origem, _ in self.origens[lingua].get(palavra, ())}

    # --- Frases ---

    def _ler_frases(self) -> None:
        self.frases = list(self.b.frases) + list(self.b.telas) + list(self.b.exemplos)
        self.de_telas = range(len(self.b.frases), len(self.b.frases) + len(self.b.telas))
        self.lemas = {"en": [], "pt": []}
        self.onde: dict[str, dict[str, list[int]]] = {"en": defaultdict(list), "pt": defaultdict(list)}
        for i, par in enumerate(self.frases):
            for lingua, texto in zip(("en", "pt"), par):
                palavras = _PALAVRA.findall(texto.lower().replace("’", "'")) if i not in self.de_telas else []
                lemas = set().union(*(self.bases_de(p, lingua) for p in palavras)) if palavras else set()
                self.lemas[lingua].append(lemas)
                for lema in lemas:
                    self.onde[lingua][lema].append(i)

    def _nas_frases(self, en: str, pt: str) -> float:
        """Em que parte das frases com a palavra em inglês a tradução é esta."""
        ids = self.onde["en"].get(en, ())
        if not ids or " " in en or " " in pt:
            return 0.0
        amostra = ids[:: max(1, len(ids) // 1500)]
        return sum(pt in self.lemas["pt"][i] for i in amostra) / (len(amostra) + 3)

    # --- Ordenar ---

    def _pontos(self, lingua: str, en: str, classe: str, pt: str, par: _Par) -> float:
        pesos = PESOS[lingua]
        alvo, uso = (pt, self.b.uso_pt) if lingua == "en" else (en, self.b.uso_en)
        # Em "turn down" o motor vai ao pé da letra ("virar para baixo"): vale menos que as bases.
        motor = 0.4 if " " in en else 1.0
        pontos = sum(pesos.get(fonte, 1.0) * peso * (motor if fonte.startswith("motor") else 1.0) for fonte, peso in par.fontes.items())
        pontos += USO * min(uso_de(uso, alvo), 6) / 6 + OPINIOES * len({f.split("-")[0] for f in par.fontes}) + FRASES * self._nas_frases(en, pt)
        if lingua == "en" and (classes := self.classes_en.get(en)) and classe in classes:
            pontos *= 1 - CLASSE + CLASSE * classes[classe] / max(classes.values())
        return pontos * SO_DE_PORTUGAL if par.portugal else pontos

    def _ordenar(self, lingua: str, palavra: str) -> list[tuple[str, str, int, float]]:
        """(classe, tradução, votos, pontos), a melhor primeiro e sem repetir a mesma tradução em outra classe parecida."""
        notas = []
        for classe, outra, par in self.de[lingua][palavra]:
            en, pt = (palavra, outra) if lingua == "en" else (outra, palavra)
            if lingua == "pt" and set(par.fontes) == {"openwordnet-pt"} and self.b.uso_en.get(en.lower(), 0) < 1 and " " not in en:
                continue
            votos = len(set(par.fontes) - {"motor-igual"}) + (self._nas_frases(en, pt) > 0.1)
            notas.append((classe, outra, max(1, votos), self._pontos(lingua, en, classe, pt, par)))
        notas.sort(key=lambda n: (-n[3], n[1]))
        melhor = notas[0][3] if notas else 0
        alvo = "pt" if lingua == "en" else "en"
        todas = {(c, t) for c, t, _, _ in notas}
        com_classe = sum(c != "o" for c, _, _, _ in notas)
        vistas: set[tuple[str, str]] = set()
        escolhidas = []
        for n in notas:
            if (n[0], n[1].lower()) in vistas or n[0] == "o" and com_classe >= 2:
                continue
            # "nova" ao lado de "novo" e "provérbios" ao lado de "provérbio" não dizem nada a mais.
            if any((n[0], origem) in todas and origem != n[1] and tipo in ("plural", "feminino", "feminino plural") for origem, tipo in self.origens[alvo].get(n[1], ())) and (n[0], n[1]) not in self.a_mao[lingua].get(palavra, ()):
                continue
            vistas.add((n[0], n[1].lower()))
            if len(escolhidas) < 3 or n[3] >= melhor * 0.22:
                escolhidas.append(n)
        return escolhidas[:MAXIMO_DE_TRADUCOES]

    # --- Montar cada verbete ---

    def fazer(self) -> tuple[dict[str, list[dict]], list[tuple[str, str]], int]:
        self.usadas: dict[int, int] = {}
        verbetes = {"en": self._do_ingles(), "pt": self._do_portugues()}
        # As frases ficam na ordem em que estavam, e das do motor só ficam as citadas.
        humanas = len(self.b.frases) + len(self.b.telas)
        ficam = [i for i in range(len(self.frases)) if i < humanas or i in self.usadas]
        novo = {velho: i for i, velho in enumerate(ficam)}
        for lista in verbetes.values():
            for v in lista:
                if v.get("e"):
                    v["e"] = [novo[i] for i in v["e"]]
        return verbetes, [self.frases[i] for i in ficam], humanas

    def _propria(self, lingua: str, palavra: str) -> bool:
        """Falso quando a palavra é só o plural ou o passado de outra, sem sentido só dela."""
        if (lingua, palavra) not in self.proprias:
            self.proprias[lingua, palavra] = True  # segura as voltas: "visto" vem de "vestir", que...
            self.proprias[lingua, palavra] = self._tem_vida_propria(lingua, palavra)
        return self.proprias[lingua, palavra]

    def _tem_vida_propria(self, lingua: str, palavra: str) -> bool:
        origens = [(o, tipo) for o, tipo in self.origens[lingua].get(palavra, ()) if (self.pontuadas[lingua].get(o) or lingua == "en" and o in self.b.sentidos) and self._propria(lingua, o)]
        if not origens or palavra in self.basicas[lingua]:
            return True
        if lingua == "en":
            return palavra in self.b.sentidos or palavra in self.a_mao["en"]
        minhas = self.pontuadas["pt"].get(palavra)
        if not minhas:
            return False
        if minhas[0][0] == "s" and "s" in self.b.classes_pt.get(palavra, ()) and all(tipo != "plural" for _, tipo in origens):
            return True
        primeira = self.bases_de(minhas[0][1], "en")
        delas = set().union(*(self.bases_de(t, "en") for o, _ in origens for _, t, _, _ in self.pontuadas["pt"].get(o, [])[:6]))
        return not primeira & delas

    def _so_forma(self, palavra: str, lingua: str) -> dict:
        origens = sorted(self.origens[lingua][palavra], key=lambda o: -self._peso_da_forma(lingua, *o))
        return {"p": palavra, "de": [list(o) for o in dict.fromkeys(origens)][:4]}

    def _peso_da_forma(self, lingua: str, origem: str, tipo: str) -> float:
        usado = sum(s.uso for s in self.b.sentidos.get(origem, ())) if lingua == "en" else 10 ** max(0.0, self.b.uso_pt.get(origem, 0) - 3)
        return usado * PARTE_DO_USO.get(tipo, 0.1)

    def _com_som(self, v: dict) -> dict:
        for parte, sons in (("us", self.b.americana), ("uk", self.b.britanica)):
            if som := sons.get(v["p"].lower()):
                v[parte] = som
        return v

    def _do_ingles(self) -> list[dict]:
        verbetes = []
        expressoes = self._expressoes("en")
        palavras = dict.fromkeys([*self.de["en"], *self.b.sentidos, *self.origens["en"]])
        for p in palavras:
            proprio, forma = None, None
            if p in self.origens["en"]:
                forma = self._com_som(self._so_forma(p, "en"))
            if self._propria("en", p):
                traducoes, sentidos = self.pontuadas["en"].get(p, []), self._sentidos(p)
                if traducoes or sentidos and self._vale(p):
                    proprio = self._com_som({
                        "p": p, "n": self.b.niveis.get(p, ""), "t": [[c, t, v] for c, t, v, _ in traducoes], "s": sentidos,
                        "f": [[tipo, f] for tipo, f in self.formas["en"].get(p, []) if self.b.formas_en.de_uso(p, f)], "y": self._sinonimos(p),
                        "x": expressoes.get(p, []), "e": self._exemplos("en", p, [t for _, t, _, _ in traducoes[:4]]),
                    })
            uso_proprio = sum(s.uso for s in self.b.sentidos.get(p, ()))
            uso_da_forma = sum(self._peso_da_forma("en", *o) for o in self.origens["en"].get(p, ()))
            forma_antes = forma and p not in self.basicas["en"] and uso_da_forma >= uso_proprio
            verbetes += [v for v in ((forma, proprio) if forma_antes else (proprio, forma)) if v]
        return verbetes

    def _vale(self, p: str) -> bool:
        """Palavra que só o WordNet tem, sem tradução: fica se alguém a usa."""
        if _TAXONOMIA.match(p) or all(s.nome_proprio for s in self.b.sentidos[p]):
            return False
        return any(s.uso for s in self.b.sentidos[p]) or " " not in p and self.b.uso_en.get(p.lower(), 0) >= 1.0

    def _sentidos(self, p: str) -> list[list]:
        notas = {(c, t): n for c, t, _, n in self.pontuadas["en"].get(p, [])}
        por_classe = Counter()
        for s in self.b.sentidos.get(p, ()):
            por_classe[s.classe] += s.uso
        lista = []
        for s in sorted(self.b.sentidos.get(p, ()), key=lambda s: (-por_classe[s.classe], -s.uso))[:MAXIMO_DE_SENTIDOS]:
            limpas = [self.b.portugues.brasileira(t, p)[0] for t in (self.b.portugues.limpar(t, s.classe, nome=s.nome_proprio) for t in s.traducoes) if t]
            boas = sorted({t for t in limpas if (s.classe, t) in notas}, key=lambda t: -notas[s.classe, t])
            lista.append([s.classe, s.definicao, boas[:4], []])
        return lista

    def _sinonimos(self, p: str) -> list[str]:
        juntos = Counter()
        for i, s in enumerate(sorted(self.b.sentidos.get(p, ()), key=lambda s: -s.uso)[:4]):
            for sinonimo in s.sinonimos:
                if sinonimo != p and uso_de(self.b.uso_en, sinonimo) >= 2:
                    juntos[sinonimo] += pela_ordem(i)
        return [s for s, _ in juntos.most_common(8)]

    def _expressoes(self, lingua: str) -> dict[str, list[str]]:
        """Palavra → expressões traduzidas que têm a palavra, as mais comuns primeiro."""
        achadas = defaultdict(list)
        uso = self.b.uso_en if lingua == "en" else self.b.uso_pt
        for expressao, traducoes in self.pontuadas[lingua].items():
            if " " not in expressao or not traducoes:
                continue
            nota = traducoes[0][3] + uso_de(uso, expressao) / 2 + min(3, sum(s.uso for s in self.b.sentidos.get(expressao, ())) / 5)
            for palavra in {b for p in expressao.lower().split(" ") for b in ({p} if self._nome(lingua, p) else self.bases_de(p, lingua))}:
                if palavra not in _LIGACAO:
                    achadas[palavra].append((-nota, expressao))
        return {p: [e for _, e in sorted(lista)[:MAXIMO_DE_EXPRESSOES]] for p, lista in achadas.items()}

    def _nome(self, lingua: str, palavra: str) -> bool:
        """"saw" em "table saw" é a serra, e não o passado de see."""
        return palavra in self.b.sentidos if lingua == "en" else "s" in self.b.classes_pt.get(palavra, ())

    def _do_portugues(self) -> list[dict]:
        verbetes = []
        expressoes = self._expressoes("pt")
        for p in dict.fromkeys([*self.de["pt"], *self.origens["pt"]]):
            forma = self._so_forma(p, "pt") if p in self.origens["pt"] else None
            traducoes = self.pontuadas["pt"].get(p, []) if self._propria("pt", p) else []
            proprio = {
                "p": p, "t": [[c, t, v] for c, t, v, _ in traducoes], "f": [list(f) for f in self.formas["pt"].get(p, []) if f[0] in ("plural", "feminino")],
                "x": expressoes.get(p, []), "e": self._exemplos("pt", p, [t for _, t, _, _ in traducoes[:4]]),
            } if traducoes else None
            uso_da_forma = sum(self._peso_da_forma("pt", *o) for o in self.origens["pt"].get(p, ()))
            forma_antes = forma and proprio and p not in self.basicas["pt"] and uso_da_forma > 10 ** max(0.0, self.b.uso_pt.get(p, 0) - 3)
            verbetes += [v for v in ((forma, proprio) if forma_antes else (proprio, forma)) if v]
        return verbetes

    # --- Exemplos ---

    def _exemplos(self, lingua: str, palavra: str, traducoes: list[str]) -> list[int]:
        """Frases curtas e fáceis com a palavra, de preferência uma para cada tradução."""
        outra, uso = ("pt", self.b.uso_en) if lingua == "en" else ("en", self.b.uso_pt)
        partes = palavra.lower().split(" ")
        principal = max(partes, key=len)
        ids = self.onde[lingua].get(principal, ())
        notas = []
        for i in ids[:: max(1, len(ids) // 400)]:
            texto = self.frases[i][0 if lingua == "en" else 1]
            palavras = _PALAVRA.findall(texto.lower().replace("’", "'"))
            if len(partes) > 1 and not self._tem_expressao(partes, palavras, lingua):
                continue
            qual = next((n for n, t in enumerate(traducoes) if all(q in self.lemas[outra][i] for q in t.lower().split(" "))), None)
            dificil = min((uso.get(q, 0.0) for q in palavras if palavra not in self.bases_de(q, lingua)), default=5.0)
            nota = (3.0 if i < len(self.b.frases) else 0.0) - abs(len(palavras) - 7) * 0.15 - max(0.0, 4.0 - dificil) * 0.7 + (1.5 - 0.2 * qual if qual is not None else -1.5)
            notas.append((nota, -i, qual))
        escolhidas: list[int] = []
        ja = Counter()
        while notas and len(escolhidas) < MAXIMO_DE_EXEMPLOS:
            melhor = max(notas, key=lambda n: (n[0] - 1.2 * ja[n[2]], n[1]))
            if melhor[0] - 1.2 * ja[melhor[2]] < -1.5:
                break
            notas.remove(melhor)
            ja[melhor[2]] += 1
            escolhidas.append(-melhor[1])
            self.usadas[-melhor[1]] = 1
        return escolhidas

    def _tem_expressao(self, partes: list[str], palavras: list[str], lingua: str) -> bool:
        for i in range(len(palavras) - len(partes) + 1):
            if all(p in self.bases_de(palavras[i + j], lingua) for j, p in enumerate(partes)):
                return True
        return False
