import unittest

from dados.portugues import Portugues

USO = {p: 4.0 for p in (
    "carga cargas ideia voo frequente ônibus telefone caminhão caminhões mão mãos pão pães papel papéis fácil fáceis barril barris inglês inglesa ingleses inglesas bom homem homens país países "
    "novo nova novos novas verde verdes motor motores natal língua lingua secretaria secretária camiões londres abrir abriu abre abra abrindo aberto fato carregar carrega carregou carregue carregando carregado virar vira virou mesa segunda-feira de mão que"
).split()}


class TestPortugues(unittest.TestCase):
    def setUp(self):
        self.pt = Portugues(lambda p: USO.get(p, 0.0), lambda p: p in USO and p not in ("camiões", "londres", "lingua") or p == "Londres", acentos={"lingua": "língua", "secretaria": "secretária"}, de_portugal="telemóvel/telemóveis | celular/celulares\nfacto/factos | fato/fatos\nfato/fatos | terno/ternos | | suit\n{carregar em} | {tocar em}\n")

    def test_limpa_o_que_as_bases_escrevem_em_volta(self):
        self.assertEqual("carga", self.pt.limpar("a carga (peso)", "s"))
        self.assertEqual("abrir mão de", self.pt.limpar("abrir mão de", "v"))
        self.assertEqual("segunda-feira", self.pt.limpar("Segunda-feira", "s"))
        self.assertEqual("Londres", self.pt.limpar("Londres", "s"))
        self.assertEqual("novo motor", self.pt.limpar("Novo Motor", "s"))
        self.assertEqual("Novo Motor", self.pt.limpar("Novo Motor", "s", nome=True))
        self.assertEqual("Natal", self.pt.limpar("Natal", "s"), "data comemorativa tem maiúscula")
        self.assertIsNone(self.pt.limpar("conductor", "s"), "não é português")
        self.assertEqual("língua inglesa", self.pt.limpar("Lingua inglesa", "s"), "acento esquecido")
        self.assertEqual("secretaria", self.pt.limpar("secretaria", "s"), "as duas existem: fica a que veio")
        self.assertEqual("camiões", self.pt.limpar("Camiões", "s"), "o corretor não conhece, mas se usa em Portugal")
        self.assertIsNone(self.pt.limpar("", "s"))

    def test_escrita_antiga_vira_a_de_hoje(self):
        self.assertEqual(["ideia", "voo", "frequente"], [self.pt.limpar(p, "s") for p in ("idéia", "vôo", "freqüente")])

    def test_palavra_de_portugal_vira_a_do_brasil(self):
        self.assertEqual(("celular", True), self.pt.brasileira("telemóvel", "phone"))
        self.assertEqual(("fato", True), self.pt.brasileira("facto", "fact"))
        self.assertEqual(("terno", True), self.pt.brasileira("fato", "suit"))
        self.assertEqual(("fato", False), self.pt.brasileira("fato", "fact"))

    def test_plural_e_feminino(self):
        for p, plural in {"caminhão": "caminhões", "mão": "mãos", "pão": "pães", "papel": "papéis", "fácil": "fáceis", "barril": "barris", "homem": "homens", "país": "países", "motor": "motores", "carga": "cargas"}.items():
            self.assertEqual([("plural", plural)], self.pt.formas(p, {"s"}), p)
        self.assertEqual([("plural", "novos"), ("feminino", "nova"), ("feminino plural", "novas")], self.pt.formas("novo", {"a"}))
        self.assertEqual([("plural", "ingleses"), ("feminino", "inglesa"), ("feminino plural", "inglesas")], self.pt.formas("inglês", {"a"}))
        self.assertEqual([("plural", "verdes")], self.pt.formas("verde", {"a"}))

    def test_verbos(self):
        formas = self.pt.formas("abrir", {"v"})
        self.assertIn(("passado", "abriu"), formas)
        self.assertIn(("presente", "abre"), formas)
        self.assertIn(("ordem", "abra"), formas)
        self.assertIn(("gerúndio", "abrindo"), formas)
        self.assertIn(("particípio", "aberto"), formas)
        self.assertNotIn("abrirdes", [f for _, f in formas], "só as que alguém usa")
        self.assertEqual(len(formas), len({f for _, f in formas}), "cada escrita aparece uma vez")


if __name__ == "__main__":
    unittest.main()
