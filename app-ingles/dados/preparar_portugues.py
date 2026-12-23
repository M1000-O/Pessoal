"""Prepara as listas de verbos que o app usa para deixar a tradução com jeito brasileiro.

Uso: python3 -m dados.preparar_portugues PASTA_DO_OPENWORDNET_PT LISTA_LARGE_PT_DO_WORDFREQ PASTA_DO_CEFRJ

Grava em app/src/main/assets/portugues/:
    tu.tsv             gostas, gosta, tempo (I, S ou F), de 0 (certa) a 2 (pode ser outra palavra)
    imperativos.tsv    clica, clique
    infinitivos.txt    verbos, um por linha
    adjetivos.txt      adjetivos que mudam com o gênero (novo, nova)
    verbos_en.txt      verbos do inglês, para reconhecer uma ordem ("Click here")
    conjugacoes.tsv    verbo e todas as formas, só dos verbos citados nas listas curadas
"""

import csv
import os
import re
import sys

from dados.conjugar import TEMPOS, conjugar
from dados.fontes.frequencia import ler_wordfreq

DESTINO = "app/src/main/assets/portugues"
CURADORIA = "app/src/main/assets/curadoria"
# Formas de "tu" que são outra palavra só no papel: numa frase com "you", são o verbo.
CERTAS = set(
    "és estás tens vens vais dás vês lês ris pões fazes dizes trazes sabes podes queres deves vives comes bebes conheces pareces esqueces mereces "
    "precisas gostas achas pensas ficas moras acabas trabalhas estudas lembras acreditas entendes percebes "
    "ouves sentes dormes perdes consegues segues pedes preferes abres corres escreves respondes vendes aprendes compreendes encontras "
    "ganhas odeias apetece vês chegas sais compreendes preocupas divertes sejas estejas "
    "tenhas venhas vás dês vejas leias faças digas tragas saibas possas queiras ponhas durmas mintas sintas sigas ouças percas esqueças".split()
)
# Palavras muito usadas que por acaso têm a mesma escrita de uma forma de "tu".
NUNCA = set(
    "eles deles eras mares pares lugares bares ares lares seres teres poderes deveres prazeres saberes sabores mulheres colheres talheres fins dias vias "
    "mais pais demais sais reis leis partes cortes apenas depois pois seis dois ambas antes menos vezes meses países ires vires feres veres deres este "
    "neste deste teste oeste leste sudeste nordeste noroeste sudoeste peste veste celeste agreste triste existe contraste desgaste haste traste "
    "guindaste arraste engaste embaste conste assiste insiste consiste resiste persiste desiste suas duas tuas nossas vossas elas delas nelas estas "
    "essas aquelas outras muitas poucas todas mesmas próprias várias contas compras férias famílias notícias histórias ideias palavras pessoas coisas "
    "horas semanas desses esses nesses destes nestes".split()
)


# Verbos que o app procura mesmo sem estarem nas listas: "continua a tentar" vira "continua tentando".
SEMPRE_CONJUGADOS = set("estar andar ficar continuar ter ir vir ser poder querer dever conseguir saber precisar haver costumar acabar rir ver ouvir sentir encontrar deixar passar gastar perder".split())


def verbos_do_openwordnet(pasta: str) -> set[str]:
    texto = open(f"{pasta}/data/own-pt-words.ttl", encoding="utf-8").read()
    achados = re.findall(r'owns:lemma "([^" ]+)"@pt ;\s+owns:pos "v"', texto)
    return {v.lower() for v in achados if re.fullmatch(r"[a-záâãéêíóôõúç]+(?:ar|er|ir|or|ôr)", v.lower())}


def nomes_do_openwordnet(pasta: str, classes: str) -> set[str]:
    texto = open(f"{pasta}/data/own-pt-words.ttl", encoding="utf-8").read()
    return {n.lower() for n in re.findall(rf'owns:lemma "([^" ]+)"@pt ;\s+owns:pos "[{classes}]"', texto)}


def parece_verbo(verbo: str, freq: dict[str, float]) -> bool:
    """"popular" e "escolar" terminam como verbo, mas ninguém escreve "populou"."""
    try:
        c = conjugar(verbo)
    except ValueError:
        return False
    formas = [c["pres"][2], c["perf"][2], c["imperf"][2], c["subj"][2], c["perf"][5], c["ger"]]
    return sum(freq.get(f, 0) > 0 for f in formas) >= 4


def parece_nome(forma: str, nomes: set[str]) -> bool:
    """"estranhas", "notas", "melhores": plural de um nome ou adjetivo que existe."""
    return any(n in nomes for n in (forma[:-1], forma[:-2], forma[:-2] + "o" if forma.endswith("as") else forma))


def formas_de_tu(verbos: list[str], nomes: set[str]) -> dict[str, tuple[str, str, int]]:
    """Forma de "tu" → (forma de "você", tempo, dúvida).

    Dúvida 0: conferida à mão. 1: não parece outra palavra. 2: só com outra pista por perto.
    """
    tabela: dict[str, tuple[str, str, int]] = {}
    for verbo in verbos:
        c = conjugar(verbo)
        for tempo in TEMPOS:
            tu, voce = c[tempo][1], c[tempo][2]
            marca = "S" if tempo == "subj" else "F" if tempo in ("subj_fut", "inf_p") else "I"
            if tu == voce or tu in tabela or tempo == "mqp" or (tu in NUNCA and marca != "F"):
                continue
            duvida = 0 if tu in CERTAS else 2 if marca != "I" or parece_nome(tu, nomes) else 1
            tabela[tu] = (voce, marca, duvida)
    return tabela


def imperativos(verbos: list[str]) -> dict[str, str]:
    tabela: dict[str, str] = {}
    for verbo in verbos:
        c = conjugar(verbo)
        if c["imp_tu"] != c["subj"][2]:
            tabela.setdefault(c["imp_tu"], c["subj"][2])
    return tabela


def adjetivos_variaveis(adjetivos: set[str], freq: dict[str, float]) -> list[str]:
    return sorted(a for a in adjetivos if a.endswith("o") and freq.get(a, 0) >= 2.5 and freq.get(a[:-1] + "a", 0) >= 2.0)


def verbos_do_ingles(linhas: list[str]) -> set[str]:
    achados: set[str] = set()
    for palavra, classe, *_ in csv.reader(linhas):
        if classe.endswith("verb") and classe not in ("adverb", "modal auxiliary"):
            achados.update(p for p in palavra.lower().split("/") if re.fullmatch(r"[a-z-]+", p))
    return achados


def verbos_citados(texto: str) -> set[str]:
    """Os verbos entre chaves das listas curadas, que o app precisa saber conjugar."""
    return {v for linha in texto.splitlines() if not linha.startswith("#") for v in re.findall(r"\{([^}]+)\}", linha)}


def principal(pasta: str, lista: str, niveis: str) -> None:
    os.makedirs(DESTINO, exist_ok=True)
    freq = ler_wordfreq(lista)
    verbos = sorted((v for v in verbos_do_openwordnet(pasta) | {"pôr", "ir"} if freq.get(v, 0) >= 2.3 and parece_verbo(v, freq)), key=lambda v: -freq[v])
    nomes = {n for n in nomes_do_openwordnet(pasta, "na") if freq.get(n, 0) >= 3.0}
    with open(f"{DESTINO}/infinitivos.txt", "w", encoding="utf-8") as f:
        f.write("\n".join(sorted(verbos)) + "\n")
    with open(f"{DESTINO}/adjetivos.txt", "w", encoding="utf-8") as f:
        f.write("\n".join(adjetivos_variaveis(nomes_do_openwordnet(pasta, "a"), freq)) + "\n")
    ingles = set(
        "be do have let get swipe tap scroll toggle log sign unlock install uninstall subscribe unsubscribe upload download paste refresh restart "
        "reset retry resume mute unmute zoom reboot redeem verify enable disable".split()
    )
    for arquivo in ("cefrj-vocabulary-profile-1.5.csv", "octanove-vocabulary-profile-c1c2-1.0.csv"):
        ingles |= verbos_do_ingles(open(f"{niveis}/{arquivo}", encoding="utf-8").read().splitlines())
    with open(f"{DESTINO}/verbos_en.txt", "w", encoding="utf-8") as f:
        f.write("\n".join(sorted(ingles)) + "\n")
    comuns = [v for v in verbos if freq[v] >= 3.0]
    with open(f"{DESTINO}/tu.tsv", "w", encoding="utf-8") as f:
        for tu, (voce, marca, duvida) in sorted(formas_de_tu(comuns, nomes).items()):
            f.write(f"{tu}\t{voce}\t{marca}\t{duvida}\n")
    with open(f"{DESTINO}/imperativos.tsv", "w", encoding="utf-8") as f:
        for de, para in sorted(imperativos(comuns).items()):
            f.write(f"{de}\t{para}\n")
    citados = sorted(set().union(*(verbos_citados(open(f"{CURADORIA}/{a}.txt", encoding="utf-8").read()) for a in ("expressoes_pt", "brasileiro"))) | SEMPRE_CONJUGADOS)
    with open(f"{DESTINO}/conjugacoes.tsv", "w", encoding="utf-8") as f:
        for v in citados:
            c = conjugar(v)
            f.write("\t".join([v] + [" ".join(c[t]) for t in TEMPOS] + [c["imp_tu"], c["ger"], c["part"]]) + "\n")
    print(len(verbos), "verbos;", len(comuns), "com formas de tu;", len(citados), "nas listas curadas")


if __name__ == "__main__":
    principal(*sys.argv[1:4])
