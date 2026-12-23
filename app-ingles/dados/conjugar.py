"""Conjugação dos verbos do português.

Serve para trocar "tu gostas" por "você gosta" na saída do tradutor e para reconhecer
expressões com o verbo em qualquer forma ("pisou na bola", "pisar na bola").

Cada tempo é uma lista de seis pessoas: eu, tu, você/ele, nós, vós, vocês/eles.
"""

TEMPOS = ("pres", "imperf", "perf", "mqp", "fut", "cond", "subj", "subj_imperf", "subj_fut", "inf_p")

_FINAIS = {
    "ar": dict(pres="o as a amos ais am", imperf="ava avas ava ávamos áveis avam", perf="ei aste ou amos astes aram",
               mqp="ara aras ara áramos áreis aram", subj="e es e emos eis em", subj_imperf="asse asses asse ássemos ásseis assem",
               subj_fut="ar ares ar armos ardes arem", ger="ando", part="ado"),
    "er": dict(pres="o es e emos eis em", imperf="ia ias ia íamos íeis iam", perf="i este eu emos estes eram",
               mqp="era eras era êramos êreis eram", subj="a as a amos ais am", subj_imperf="esse esses esse êssemos êsseis essem",
               subj_fut="er eres er ermos erdes erem", ger="endo", part="ido"),
    "ir": dict(pres="o es e imos is em", imperf="ia ias ia íamos íeis iam", perf="i iste iu imos istes iram",
               mqp="ira iras ira íramos íreis iram", subj="a as a amos ais am", subj_imperf="isse isses isse íssemos ísseis issem",
               subj_fut="ir ires ir irmos irdes irem", ger="indo", part="ido"),
}
_FUT = "ei ás á emos eis ão".split()
_COND = "ia ias ia íamos íeis iam".split()
_INF = " es  mos des em".split(" ")

# Verbos em -ir cuja vogal muda: "sinto" mas "sente"; "durmo" mas "dorme"; "subo" mas "sobe".
_E_I = "sentir mentir desmentir consentir ressentir pressentir vestir investir revestir despir seguir conseguir perseguir prosseguir servir repetir competir " \
       "preferir sugerir ferir referir inserir digerir transferir conferir interferir aderir diferir deferir proferir inferir ingerir divertir advertir " \
       "refletir".split()
_O_U = "dormir cobrir descobrir encobrir recobrir engolir tossir".split()
_U_O = "subir fugir sumir consumir sacudir acudir cuspir bulir".split()
_E_I_TODO = "prevenir agredir progredir regredir transgredir denegrir".split()
_EIO = "odiar mediar intermediar remediar incendiar ansiar".split()

# Só o que foge da regra; o resto vem dos radicais do perfeito e do presente.
_IRREGULARES = {
    "ser": dict(pres="sou és é somos sois são", imperf="era eras era éramos éreis eram", perf="fui foste foi fomos fostes foram", perf_r="fo",
                subj="seja sejas seja sejamos sejais sejam", imp_tu="sê"),
    "ir": dict(pres="vou vais vai vamos ides vão", imperf="ia ias ia íamos íeis iam", perf="fui foste foi fomos fostes foram", perf_r="fo",
               subj="vá vás vá vamos vades vão", imp_tu="vai"),
    "estar": dict(pres="estou estás está estamos estais estão", perf="estive estiveste esteve estivemos estivestes estiveram", perf_r="estive",
                  subj="esteja estejas esteja estejamos estejais estejam", imp_tu="está"),
    "ter": dict(pres="tenho tens tem temos tendes têm", imperf="tinha tinhas tinha tínhamos tínheis tinham",
                perf="tive tiveste teve tivemos tivestes tiveram", perf_r="tive", subj="tenha tenhas tenha tenhamos tenhais tenham", imp_tu="tem"),
    "vir": dict(pres="venho vens vem vimos vindes vêm", imperf="vinha vinhas vinha vínhamos vínheis vinham",
                perf="vim vieste veio viemos viestes vieram", perf_r="vie", subj="venha venhas venha venhamos venhais venham", imp_tu="vem", ger="vindo", part="vindo"),
    "pôr": dict(pres="ponho pões põe pomos pondes põem", imperf="punha punhas punha púnhamos púnheis punham",
                perf="pus puseste pôs pusemos pusestes puseram", perf_r="puse", subj="ponha ponhas ponha ponhamos ponhais ponham", imp_tu="põe",
                ger="pondo", part="posto"),
    "haver": dict(pres="hei hás há havemos haveis hão", perf="houve houveste houve houvemos houvestes houveram", perf_r="houve",
                  subj="haja hajas haja hajamos hajais hajam", imp_tu="há"),
    "dar": dict(pres="dou dás dá damos dais dão", perf="dei deste deu demos destes deram", perf_r="de", subj="dê dês dê demos deis deem", imp_tu="dá"),
    "fazer": dict(pres="faço fazes faz fazemos fazeis fazem", perf="fiz fizeste fez fizemos fizestes fizeram", perf_r="fize", fut_r="far",
                  subj="faça faças faça façamos façais façam", imp_tu="faz", part="feito"),
    "dizer": dict(pres="digo dizes diz dizemos dizeis dizem", perf="disse disseste disse dissemos dissestes disseram", perf_r="disse", fut_r="dir",
                  subj="diga digas diga digamos digais digam", imp_tu="diz", part="dito"),
    "trazer": dict(pres="trago trazes traz trazemos trazeis trazem", perf="trouxe trouxeste trouxe trouxemos trouxestes trouxeram", perf_r="trouxe",
                   fut_r="trar", subj="traga tragas traga tragamos tragais tragam", imp_tu="traz"),
    "poder": dict(pres="posso podes pode podemos podeis podem", perf="pude pudeste pôde pudemos pudestes puderam", perf_r="pude",
                  subj="possa possas possa possamos possais possam"),
    "querer": dict(pres="quero queres quer queremos quereis querem", perf="quis quiseste quis quisemos quisestes quiseram", perf_r="quise",
                   subj="queira queiras queira queiramos queirais queiram", imp_tu="quer"),
    "saber": dict(pres="sei sabes sabe sabemos sabeis sabem", perf="soube soubeste soube soubemos soubestes souberam", perf_r="soube",
                  subj="saiba saibas saiba saibamos saibais saibam"),
    "caber": dict(pres="caibo cabes cabe cabemos cabeis cabem", perf="coube coubeste coube coubemos coubestes couberam", perf_r="coube",
                  subj="caiba caibas caiba caibamos caibais caibam"),
    "ver": dict(pres="vejo vês vê vemos vedes veem", perf="vi viste viu vimos vistes viram", perf_r="vi",
                subj="veja vejas veja vejamos vejais vejam", imp_tu="vê", part="visto"),
    "ler": dict(pres="leio lês lê lemos ledes leem", subj="leia leias leia leiamos leiais leiam", imp_tu="lê"),
    "crer": dict(pres="creio crês crê cremos credes creem", subj="creia creias creia creiamos creiais creiam", imp_tu="crê"),
    "rir": dict(pres="rio ris ri rimos rides riem", subj="ria rias ria riamos riais riam", imp_tu="ri"),
    "pedir": dict(pres="peço pedes pede pedimos pedis pedem", subj="peça peças peça peçamos peçais peçam"),
    "medir": dict(pres="meço medes mede medimos medis medem", subj="meça meças meça meçamos meçais meçam"),
    "ouvir": dict(pres="ouço ouves ouve ouvimos ouvis ouvem", subj="ouça ouças ouça ouçamos ouçais ouçam"),
    "perder": dict(pres="perco perdes perde perdemos perdeis perdem", subj="perca percas perca percamos percais percam"),
    "valer": dict(pres="valho vales vale valemos valeis valem", subj="valha valhas valha valhamos valhais valham"),
    "requerer": dict(pres="requeiro requeres requer requeremos requereis requerem", subj="requeira requeiras requeira requeiramos requeirais requeiram"),
}
_PREFIXOS = {
    "ter": "man con ob de re entre sus abs".split(), "pôr": "com pro su dis ex im o re de contra pressu trans justa recom decom sobre inter indis predis".split(),
    "vir": "con inter pro sobre ad".split(), "fazer": "des re satis".split(), "dizer": "contra des mal ben".split(), "ver": "pre re ante entre".split(),
    "ler": "re".split(), "crer": "des".split(), "rir": "sor".split(), "pedir": "des im ex".split(), "ouvir": [], "valer": "equi pre".split(),
}
_PARTICIPIOS = {"abrir": "aberto", "reabrir": "reaberto", "entreabrir": "entreaberto", "cobrir": "coberto", "descobrir": "descoberto", "encobrir": "encoberto", "escrever": "escrito",
                "descrever": "descrito", "inscrever": "inscrito", "prescrever": "prescrito", "reescrever": "reescrito", "subscrever": "subscrito", "transcrever": "transcrito",
                "ganhar": "ganho", "gastar": "gasto", "pagar": "pago"}
_SEM_ACENTO = str.maketrans("áâãéêíóôõú", "aaaeeiooou")


def _antes_de(radical: str, final: str, classe: str) -> str:
    """Ajusta a última consoante para o som não mudar: fic+e = fique, dirig+o = dirijo."""
    suave = final[0] in "eéêií"
    if classe == "ar" and suave:
        for de, para in (("ç", "c"), ("gu", "gu"), ("qu", "qu"), ("c", "qu"), ("g", "gu")):
            if radical.endswith(de):
                return radical[:-len(de)] + para
    if classe != "ar" and not suave:
        for de, para in (("gu", "g"), ("c", "ç"), ("g", "j")):
            if radical.endswith(de):
                return radical[:-len(de)] + para
    return radical


def _regular(verbo: str) -> dict:
    classe, radical = verbo[-2:], verbo[:-2]
    f = _FINAIS[classe]
    c = {t: [_antes_de(radical, x, classe) + x for x in f[t].split()] for t in ("pres", "imperf", "perf", "mqp", "subj", "subj_imperf", "subj_fut")}
    c["ger"], c["part"] = radical + f["ger"], radical + f["part"]

    def trocar(tempo, pessoas, de, para):
        for i in pessoas:
            corte = c[tempo][i].rindex(de, 0, len(radical))
            c[tempo][i] = c[tempo][i][:corte] + para + c[tempo][i][corte + len(de):]

    todos, fortes = range(6), (1, 2, 5)
    if verbo in _E_I or any(verbo.endswith(v) for v in _E_I if len(v) > 6):
        trocar("pres", [0], "e", "i"), trocar("subj", todos, "e", "i")
    elif verbo in _O_U:
        trocar("pres", [0], "o", "u"), trocar("subj", todos, "o", "u")
    elif verbo in _U_O:
        trocar("pres", fortes, "u", "o")
    elif verbo in _E_I_TODO:
        trocar("pres", (0, 1, 2, 5), "e", "i"), trocar("subj", todos, "e", "i")
    if verbo.endswith("ear"):
        for t, ps in (("pres", (0, 1, 2, 5)), ("subj", (0, 1, 2, 5))):
            for i in ps:
                c[t][i] = radical + "i" + c[t][i][len(radical):]
    if verbo in _EIO:
        for t in ("pres", "subj"):
            for i in (0, 1, 2, 5):
                c[t][i] = radical[:-1] + "ei" + c[t][i][len(radical):]
    if verbo.endswith("zir") or verbo.endswith("zer"):
        c["pres"][2] = radical
    if classe == "ir" and radical[-1:] in "au" and not radical.endswith(("gu", "qu")):
        _hiato(c, radical)
        if verbo in ("construir", "destruir", "reconstruir"):
            c["pres"][1:3], c["pres"][5] = [radical[:-1] + "óis", radical[:-1] + "ói"], radical[:-1] + "oem"
    if verbo.endswith("oer"):
        c["pres"][1:3] = [radical[:-1] + "óis", radical[:-1] + "ói"]
    return c


def _hiato(c: dict, r: str) -> None:
    """cair, sair, contribuir: o "i" leva acento quando fica sozinho na sílaba."""
    a = r.endswith("a")
    c["pres"] = [r + x for x in (("io is i ímos ís em" if a else "o is i ímos ís em").split())]
    c["imperf"] = [r + x for x in "ía ías ía íamos íeis íam".split()]
    c["perf"] = [r + x for x in "í íste iu ímos ístes íram".split()]
    c["mqp"] = [r + x for x in "íra íras íra íramos íreis íram".split()]
    if a:
        c["subj"] = [r + "i" + x for x in "a as a amos ais am".split()]
    c["subj_imperf"] = [r + x for x in "ísse ísses ísse íssemos ísseis íssem".split()]
    c["subj_fut"] = [r + x for x in "ir íres ir irmos irdes írem".split()]
    c["part"] = r + "ído"


def _do_perfeito(r: str, c: dict) -> None:
    """mais-que-perfeito, imperfeito e futuro do subjuntivo saem do perfeito: tive → tivera, tivesse, tiver."""
    base, vogal = (r[:-1], r[-1]) if r[-1] in "eio" else (r, "")
    fechada = {"e": "ê", "i": "í", "o": "ô"}[vogal]
    if vogal == "e" and r not in ("de",):
        fechada = "é"
    c["mqp"] = [base + (fechada if i in (3, 4) else vogal) + x for i, x in enumerate("ra ras ra ramos reis ram".split())]
    c["subj_imperf"] = [base + (fechada if i in (3, 4) else vogal) + x for i, x in enumerate("sse sses sse ssemos sseis ssem".split())]
    c["subj_fut"] = [r + x for x in "r res r rmos rdes rem".split()]


def _irregular(base: str, prefixo: str) -> dict:
    dados = _IRREGULARES[base]
    c = _regular("por" if base == "pôr" else base) if base not in ("pôr", "ir") else {}
    if base == "ir":
        c = {"ger": "indo", "part": "ido"}
    for t in ("pres", "imperf", "perf", "subj"):
        if t in dados:
            c[t] = dados[t].split()
    for t in ("ger", "part"):
        if t in dados:
            c[t] = dados[t]
    if "perf_r" in dados:
        _do_perfeito(dados["perf_r"], c)
    if prefixo:
        c = {t: [prefixo + x for x in v] if isinstance(v, list) else prefixo + v for t, v in c.items()}
        if base in ("ter", "vir"):  # tens → manténs, tem → mantém
            c["pres"][1:3] = [prefixo + dados["pres"].split()[1].replace("e", "é"), prefixo + dados["pres"].split()[2].replace("e", "é")]
        if base == "pôr":
            c["perf"][2] = prefixo + "pôs"
    return c


def conjugar(verbo: str) -> dict:
    base, prefixo = verbo, ""
    if verbo not in _IRREGULARES:
        for b, prefixos in _PREFIXOS.items():
            final = "por" if b == "pôr" else b
            if verbo.endswith(final) and verbo[:-len(final)] in prefixos:
                base, prefixo = b, verbo[:-len(final)]
    dados = _IRREGULARES.get(base)
    if dados is None and verbo[-2:] not in _FINAIS:
        raise ValueError(f"não é um verbo no infinitivo: {verbo}")
    c = _irregular(base, prefixo) if dados else _regular(verbo)
    infinitivo = verbo.translate(_SEM_ACENTO) if base == "pôr" else verbo
    raiz = prefixo + dados["fut_r"] if dados and "fut_r" in dados else infinitivo
    c["fut"], c["cond"] = [raiz + x for x in _FUT], [raiz + x for x in _COND]
    if infinitivo.endswith("air") or verbo.endswith("uir") and not verbo.endswith(("guir", "quir")):
        c["inf_p"] = list(c["subj_fut"])
    else:
        c["inf_p"] = [verbo if not x else infinitivo + x for x in _INF]
    c["imp_tu"] = prefixo + dados["imp_tu"] if dados and "imp_tu" in dados else c["pres"][2]
    if prefixo and base in ("ter", "vir"):
        c["imp_tu"] = c["pres"][2]
    c["part"] = _PARTICIPIOS.get(verbo, c["part"])
    c["inf"] = verbo
    return c
