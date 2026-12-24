import unittest

from dados.fontes.proposta import Proposta
from dados.fontes.wordnet import Sentido
from dados.ingles import Formas
from dados.montar import Bases, montar
from dados.portugues import Portugues

USO_EN = {"go": 6.2, "went": 5.7, "going": 6.0, "goes": 5.2, "gone": 5.4, "load": 4.6, "loads": 4.2, "bus": 4.9, "saw": 5.5, "see": 6.1, "seen": 5.6, "materials": 4.6, "material": 4.8, "light": 5.3, "give": 5.7, "gave": 5.2, "phone": 5.2, "up": 6.4, "truck": 4.7, "burden": 4.2, "they": 6.6, "quickly": 5.2}
USO_PT = {"ir": 5.8, "foi": 6.3, "partir": 5.0, "carga": 4.7, "cargas": 4.0, "carregar": 4.3, "peso": 5.0, "ônibus": 4.7, "autocarro": 3.6, "serra": 4.6, "ver": 5.9, "viu": 5.1, "material": 5.1, "materiais": 4.8, "luz": 5.3, "leve": 4.7,
          "desistir": 4.4, "abandonar": 4.4, "telefone": 5.0, "telefones": 4.0, "caminhão": 4.4, "caminhões": 4.0, "celular": 5.0, "a": 7.4, "de": 7.6, "que": 7.4, "costas": 4.9, "costa": 5.0, "telemóvel": 3.5, "desistiram": 3.6, "lançamento": 5.0, "lançar": 4.6, "escrita": 4.6, "escrito": 4.8, "escrever": 5.0, "dado": 4.8, "dados": 5.3, "dar": 5.8, "peru": 4.6, "chegar": 5.4, "ao": 6.6, "redor": 4.6, "nova": 5.8, "novo": 5.8, "matéria": 5, "mesa": 5.0}


def sentido(classe, definicao, traducoes=(), uso=0, sinonimos=(), exemplos=(), nome=False):
    return Sentido(classe, definicao, list(traducoes), list(exemplos), list(sinonimos), uso, "", nome, "")


class TestMontar(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        p = lambda en, classe, pt, fonte, peso=1.0, marcas=(): Proposta(en, classe, pt, fonte, peso, frozenset(marcas))
        cls.bases = Bases(
            propostas=[
                p("load", "s", "peso", "freedict"), p("load", "s", "carga", "freedict", 0.7), p("load", "s", "carga", "openwordnet-pt"), p("load", "s", "carga", "motor"), p("load", "", "carregar", "freedict"),
                p("bus", "s", "autocarro", "wikcionario", 1.0, ["portugal"]), p("bus", "s", "ônibus", "wikcionario", 0.6),
                p("go", "v", "ir", "freedict"), p("go", "v", "partir", "freedict", 0.6), p("saw", "s", "serra", "freedict"), p("see", "v", "ver", "freedict"),
                p("materials", "s", "materiais", "motor"), p("material", "s", "material", "freedict"), p("light", "s", "luz", "freedict"), p("light", "a", "leve", "freedict", 0.7),
                p("give up", "v", "desistir", "openwordnet-pt"), p("phone", "s", "telemóvel", "freedict"), p("xyzzy", "s", "conductor", "openwordnet-pt"), p("truck", "s", "caminhão", "freedict"),
                p("back", "s", "costas", "freedict"), p("coast", "s", "costa", "freedict"),
                p("throw", "s", "lançamento", "motor"), p("throw", "s", "lançamento", "motor-frase"), p("throw", "s", "lançamento", "freedict"), p("throw", "s", "lançamento", "freedict-pt"), p("throw", "v", "lançar", "freedict"), p("throw", "v", "lançar", "motor-frase"),
                p("truck", "v", "a carga", "motor-frase"), p("truck", "s", "carro de carga", "motor-frase"),
                p("writing", "s", "escrita", "freedict"), p("write", "s", "escrita", "motor-pt-frase"), p("write", "s", "escrita", "motor-pt"), p("write", "s", "escrita", "motor"), p("table saw", "s", "serra de mesa", "freedict"), p("across", "r", "de um lado a outro", "freedict"), p("write", "v", "escrever", "freedict"), p("data", "s", "dado", "freedict"), p("given", "a", "dado", "freedict", 0.5), p("give", "v", "dar", "freedict"), p("data", "s", "dados", "freedict"),
                p("Peru", "s", "Peru", "openwordnet-pt"), p("turkey", "s", "Peru", "openwordnet-pt"), p("get around", "v", "chegar ao redor", "motor-frase"), p("new", "a", "nova", "motor", 0.9), p("new", "a", "novo", "freedict"),
            ],
            sentidos={
                "load": [sentido("s", "weight to be borne", ["carga"], 9, ["burden"]), sentido("v", "fill with a load", ["carregar"], 3)], "go": [sentido("v", "change location", ["ir"], 50)],
                "saw": [sentido("s", "hand tool", ["serra"], 0)], "see": [sentido("v", "perceive by sight", ["ver"], 80)], "light": [sentido("s", "what makes vision possible", ["luz"], 9), sentido("a", "not heavy", ["leve"], 4)],
                "give up": [sentido("v", "stop trying", ["desistir"], 5)], "burden": [sentido("s", "weight to be borne", [], 2, ["load"])], "give": [sentido("v", "transfer possession", [], 60)],
                "throw": [sentido("s", "the act of throwing", ["lançamento"], 2), sentido("v", "propel through the air", ["lançar"], 40)], "write": [sentido("v", "produce a text", [], 30)], "new": [sentido("a", "not of long duration", [], 30)],
                "Peru": [sentido("s", "a republic in South America", ["Peru"], 3, nome=True)], "turkey": [sentido("s", "large bird", ["Peru"], 2)], "get around": [sentido("v", "avoid", [], 1)],
            },
            americana={"load": "/ˈɫoʊd/", "went": "/ˈwɛnt/"}, britanica={"load": "/lˈəʊd/"}, niveis={"load": "A2", "go": "A1"},
            frases=[("The truck is carrying a heavy load.", "O caminhão leva uma carga pesada."), ("Nothing here.", "Nada aqui.")], exemplos=[("they gave up quickly", "eles desistiram rápido")],
            basicas_en=[("across", "e", ["através de"]), ("across", "r", ["de um lado a outro"]), ("go", "v", ["ir"]), ("the", "d", ["o", "a"])], basicas_pt=[("o", "d", ["the"])], escolhidas=[],
            uso_en=USO_EN, uso_pt=USO_PT,
            formas_en=Formas(lambda q: USO_EN.get(q, 0.0), {}),
            portugues=Portugues(lambda q: USO_PT.get(q, 0.0), lambda q: q in USO_PT, "telemóvel/telemóveis | celular/celulares"),
            classes_pt={"carga": {"s"}, "peso": {"s"}, "carregar": {"v"}, "ir": {"v"}, "ver": {"v"}, "material": {"s"}, "caminhão": {"s"}, "costas": {"s"}, "costa": {"s"}, "materiais": {"s"}, "desistir": {"v"}, "telefone": {"s"}, "lançamento": {"s"}, "lançar": {"v"}, "escrita": {"s"}, "escrever": {"v"}, "dado": {"s", "a"}, "dar": {"v"}, "novo": {"a"}, "peru": {"s"}},
        )
        cls.verbetes, cls.frases, cls.humanas = montar(cls.bases)

    def en(self, palavra):
        return [v for v in self.verbetes["en"] if v["p"] == palavra]

    def pt(self, palavra):
        return [v for v in self.verbetes["pt"] if v["p"] == palavra]

    def test_traducao_que_mais_bases_dao_vem_primeiro(self):
        self.assertEqual(["carga", "peso"], [t for c, t, _ in self.en("load")[0]["t"] if c == "s"])
        votos = {t: v for _, t, v in self.en("load")[0]["t"]}
        self.assertGreater(votos["carga"], votos["peso"])

    def test_palavra_de_portugal_vem_depois_ou_vira_a_do_brasil(self):
        self.assertEqual("ônibus", self.en("bus")[0]["t"][0][1])
        self.assertEqual(["celular"], [t for _, t, _ in self.en("phone")[0]["t"]])

    def test_forma_aponta_para_a_palavra_de_que_veio(self):
        self.assertEqual([["go", "passado"]], self.en("went")[0]["de"])
        self.assertEqual("/ˈwɛnt/", self.en("went")[0]["us"])
        self.assertEqual([["ir", "passado"]], self.pt("foi")[0]["de"])
        self.assertIn(["passado", "went"], self.en("go")[0]["f"])

    def test_saw_e_antes_o_passado_de_see_do_que_a_serra(self):
        primeira, segunda = self.en("saw")
        self.assertEqual([["see", "passado"]], primeira["de"])
        self.assertEqual("serra", segunda["t"][0][1])

    def test_plural_nao_vira_palavra_a_parte(self):
        self.assertEqual([{"p": "materials", "de": [["material", "plural"]]}], [{k: v for k, v in x.items() if v} for x in self.en("materials")])
        self.assertEqual([["material", "plural"]], self.pt("materiais")[0]["de"])
        self.assertEqual(1, len(self.pt("materiais")))

    def test_plural_com_outro_sentido_continua_sendo_palavra(self):
        self.assertEqual(["back"], [t for v in self.pt("costas") for _, t, _ in v.get("t", [])])

    def test_o_que_nao_e_portugues_fica_de_fora(self):
        self.assertEqual([], self.en("xyzzy"))

    def test_nenhum_verbete_vazio(self):
        for lingua in ("en", "pt"):
            for v in self.verbetes[lingua]:
                self.assertTrue(v.get("t") or v.get("s") or v.get("de"), v)

    def test_classe_que_a_base_nao_diz_e_descoberta(self):
        self.assertIn(["v", "carregar"], [[c, t] for c, t, _ in self.en("load")[0]["t"]])

    def test_sentidos_sinonimos_expressoes_e_nivel(self):
        load = self.en("load")[0]
        self.assertEqual(["s", "weight to be borne", ["carga"], []], load["s"][0])
        self.assertEqual((["burden"], "A2", "/ˈɫoʊd/", "/lˈəʊd/"), (load["y"], load["n"], load["us"], load["uk"]))
        self.assertEqual(["give up"], self.en("give")[0]["x"])

    def test_exemplos_existem_e_tem_a_palavra(self):
        self.assertEqual([0], self.en("load")[0]["e"])
        self.assertEqual("they gave up quickly", self.frases[self.en("give up")[0]["e"][0]][0])
        for lingua in ("en", "pt"):
            for v in self.verbetes[lingua]:
                for i in v.get("e", []):
                    self.assertTrue(0 <= i < len(self.frases))
        self.assertEqual(2, self.humanas, "só as traduzidas por gente servem de tradução pronta")

    def test_a_classe_mais_usada_da_palavra_vem_antes(self):
        self.assertEqual(["lançar", "lançamento"], [t for _, t, _ in self.en("throw")[0]["t"]])

    def test_nome_que_vem_de_verbo_continua_sendo_palavra(self):
        self.assertEqual("writing", self.pt("escrita")[0]["t"][0][1])
        self.assertEqual([["dado", "plural"]], self.pt("dados")[0]["de"])
        self.assertEqual(["data"], [v["t"][0][1] for v in self.pt("dado") if v.get("t")], "não some por ser também particípio de dar")

    def test_maiuscula_so_em_nome_proprio(self):
        self.assertEqual("Peru", self.en("Peru")[0]["t"][0][1])
        self.assertEqual("peru", self.en("turkey")[0]["t"][0][1])

    def test_expressao_em_portugues_que_so_o_motor_disse_nao_vira_verbete(self):
        self.assertEqual("chegar ao redor", self.en("get around")[0]["t"][0][1])
        self.assertEqual([], self.pt("chegar ao redor"))

    def test_feminino_nao_repete_o_masculino(self):
        self.assertEqual(["novo"], [t for _, t, _ in self.en("new")[0]["t"]])

    def test_expressao_fica_na_palavra_que_ela_tem(self):
        self.assertEqual(["table saw"], [e for v in self.en("saw") for e in v.get("x", [])])
        self.assertEqual([], self.en("see")[0].get("x", []), "o saw de table saw é a serra")

    def test_escrita_traz_writing_e_nao_so_write(self):
        self.assertEqual("writing", self.pt("escrita")[0]["t"][0][1])

    def test_motor_nao_da_classe_que_a_palavra_nao_tem(self):
        self.assertEqual({"v"}, {c for c, _, _ in self.en("write")[0]["t"]}, "write não é substantivo")

    def test_verbo_se_traduz_por_verbo(self):
        self.assertEqual(["caminhão"], [t for _, t, _ in self.en("truck")[0]["t"] if t != "carro de carga"])

    def test_ordem_das_linhas_da_lista_vale(self):
        self.assertEqual(["através de", "de um lado a outro"], [t for _, t, _ in self.en("across")[0]["t"]])

    def test_palavra_basica_escolhida_a_mao(self):
        self.assertEqual([["d", "o"], ["d", "a"]], [[c, t] for c, t, _ in self.en("the")[0]["t"]])
        self.assertEqual("the", self.pt("o")[0]["t"][0][1])


if __name__ == "__main__":
    unittest.main()
