"""Um dicionário pequeno, escrito à mão, para os testes do app."""

FRASES = [
    ("She turned down the offer.", "Ela recusou a oferta."),
    ("I saw him yesterday.", "Eu o vi ontem."),
    ("How are you doing?", "Como você está?"),
    ("Turn right at the corner.", "Vire à direita na esquina."),
    ("Don't give up!", "Não desista!"),
    ("I look forward to seeing you.", "Estou ansioso para te ver."),
]


def _v(p, t="", us="", uk="", n="", s=(), f=(), y=(), x=(), e=(), de=()):
    """t: "s luz 9; a leve 8" (classe, tradução, votos)."""
    traducoes = [[c.split(" ")[0], " ".join(c.split(" ")[1:-1]), int(c.split(" ")[-1])] for c in t.split("; ") if c]
    return dict(p=p, us=us, uk=uk, n=n, t=traducoes, s=[list(i) for i in s], f=[list(i) for i in f], y=list(y), x=list(x), e=list(e), de=[list(i) for i in de])


EN = [
    _v("go", "v ir 9; v partir 4; v sair 3", us="/ˈɡoʊ/", uk="/ɡˈəʊ/", n="A1", f=[("passado", "went"), ("particípio", "gone")]),
    _v("went", us="/ˈwɛnt/", uk="/wˈɛnt/", de=[("go", "passado")]),
    _v("turn", "v virar 8; v girar 6; s vez 5; s volta 3", us="/ˈtɝn/", n="A1", x=["turn down"]),
    _v("turned", us="/ˈtɝnd/", de=[("turn", "passado"), ("turn", "particípio")]),
    _v("turn down", "v recusar 6; v rejeitar 4; v abaixar 3", s=[("v", "refuse to accept", ["recusar", "rejeitar"], [])], e=[0]),
    _v("right", "a certo 9; s direita 8; s direito 7; r bem 3; s razão 2", us="/ˈɹaɪt/", n="A1", e=[3]),
    _v("saw", us="/ˈsɔ/", de=[("see", "passado")]),
    _v("saw", "s serra 7; v serrar 4", us="/ˈsɔ/", n="B2"),
    _v("see", "v ver 9; v enxergar 5; v entender 3", us="/ˈsi/", n="A1", f=[("passado", "saw"), ("particípio", "seen")], e=[1]),
    _v("offer", "s oferta 8; v oferecer 8", us="/ˈɔfɝ/", n="A2"),
    _v("light", "s luz 9; a leve 8; a claro 7; v acender 4", us="/ˈɫaɪt/", n="A1", s=[("s", "what makes it possible to see", ["luz"], []), ("a", "not heavy", ["leve"], [])]),
    _v("load", "s carga 8; v carregar 8", us="/ˈɫoʊd/", n="B1"),
    _v("loads", de=[("load", "plural"), ("load", "3ª pessoa")], us="/ˈɫoʊdz/"),
    _v("driver", "s motorista 9; s condutor 3", us="/ˈdɹaɪvɝ/", n="A1"),
    _v("drivers", us="/ˈdɹaɪvɝz/", de=[("driver", "plural")]),
    _v("look", "v olhar 9; v parecer 6; s aparência 4", us="/ˈɫʊk/", n="A1", x=["look forward to"]),
    _v("looking", us="/ˈɫʊkɪŋ/", de=[("look", "gerúndio")]),
    _v("look forward to", "v esperar ansiosamente 5; v estar ansioso para 4", e=[5]),
    _v("give", "v dar 9; v entregar 3", us="/ˈɡɪv/", n="A1"),
    _v("gave", us="/ˈɡeɪv/", de=[("give", "passado")]),
    _v("give up", "v desistir 9; v abandonar 4", e=[4]),
    _v("by the way", "x a propósito 8; x aliás 3"),
    _v("make up one's mind", "v decidir-se 5; v se decidir 4"),
    _v("make", "v fazer 9", us="/ˈmeɪk/", n="A1"),
    _v("made", us="/ˈmeɪd/", de=[("make", "passado"), ("make", "particípio")]),
    _v("take on", "v assumir 5; v contratar 3"),
    _v("take", "v pegar 7; v levar 7; v tomar 5", us="/ˈteɪk/", n="A1"),
    _v("polish", "v polir 7; s esmalte 4", us="/ˈpɑɫɪʃ/", n="B2"),
    _v("Polish", "a polonês 8; s polonês 6", us="/ˈpoʊɫɪʃ/"),
    _v("good", "a bom 9; s bem 3", us="/ˈɡʊd/", n="A1"),
    _v("better", us="/ˈbɛtɝ/", de=[("good", "comparativo")]),
    _v("well-known", "a conhecido 7; a famoso 5"),
    _v("the", "d o 9; d a 9", us="/ˈðə/, /ði/", n="A1"),
    _v("to", "e para 9; e a 8", us="/ˈtu/", n="A1"),
    _v("i", "p eu 9", us="/ˈaɪ/", n="A1"),
    _v("apple", "s maçã 9", us="/ˈæpəɫ/", n="A1"),
    _v("water", "s água 9; v regar 4", us="/ˈwɔtɝ/", uk="/wˈɔːtɐ/", n="A1"),
    _v("yesterday", "r ontem 9", us="/ˈjɛstɝˌdeɪ/", n="A1"),
    _v("him", "p ele 7; p o 5; p lhe 3", us="/ˈhɪm/", n="A1"),
]
PT = [
    _v("você", "p you 9"),
    _v("avó", "s grandmother 9; s grandma 5"),
    _v("avô", "s grandfather 9; s grandpa 5"),
    _v("ver", "v see 9; v watch 6; v look 3"),
    _v("vi", de=[("ver", "passado")]),
    _v("viu", de=[("ver", "passado")]),
    _v("direita", "s right 9; s right side 2"),
    _v("direita", de=[("direito", "feminino")]),
    _v("direito", "s right 8; s law 7; a right 5"),
    _v("caminhão", "s truck 9; s lorry 5"),
    _v("caminhões", de=[("caminhão", "plural")]),
    _v("carga", "s load 8; s cargo 7; s freight 6"),
    _v("ir", "v go 9"),
    _v("foi", de=[("ir", "passado"), ("ser", "passado")]),
    _v("ser", "v be 9"),
    _v("recusar", "v refuse 8; v decline 6; v turn down 4"),
    _v("recusou", de=[("recusar", "passado")]),
    _v("quebrar um galho", "v help out 3"),
    _v("virar", "v turn 8"),
    _v("virou", de=[("virar", "passado")]),
    _v("desistir", "v give up 8; v quit 6"),
    _v("desista", de=[("desistir", "ordem")]),
]
USO = {
    "go": 6.2, "went": 5.7, "turn": 5.4, "right": 6.0, "saw": 5.5, "see": 6.1, "give": 5.7, "the": 7.7, "to": 7.4, "i": 7.1, "water": 5.6, "well-known": 4.0, "good": 6.0, "make": 5.9, "take": 5.9,
    "driver": 4.9, "drivers": 4.6, "look": 5.8, "você": 6.7, "ver": 5.9, "ir": 5.8, "direito": 5.6, "direita": 5.1, "caminhão": 4.4, "carga": 4.7, "turn down": 3.6, "take on": 3.9, "turned": 5.0,
}


def uso(palavra: str, lingua: str) -> float:
    return USO.get(palavra, 3.0)
