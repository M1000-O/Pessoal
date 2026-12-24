import unittest

from dados.ingles import Formas

USO = {p: 4.0 for p in (
    "goes went gone going stops stopped stopping visits visited visiting makes made making is are am was were been being bing carries carried carrying lies lay lied lain lying "
    "rewrites rewrote rewritten rewriting children boxes knives information dogs bigger biggest faster fastest happier happiest better best owner potatoes panics panicked panicking welcomes saw sees seen seeing "
    "welcomed welcoming people quizzes admits admitted admitting"
).split()} | {"stoping": 1.0, "informations": 0.9, "visitted": 0.5}
EXCECOES = {
    "v": {"rewrote": {"rewrite"}, "rewritten": {"rewrite"}, "saw": {"see"}},
    "s": {"children": {"child"}, "knives": {"knife"}},
    "a": {"bigger": {"big"}, "biggest": {"big"}, "happier": {"happy"}, "happiest": {"happy"}, "better": {"good"}, "best": {"good"}},
}


class TestIngles(unittest.TestCase):
    def setUp(self):
        self.formas = Formas(lambda p: USO.get(p, 0.0), EXCECOES)

    def verbo(self, p):
        return dict(self.formas.de(p, {"v"}))

    def test_verbos_regulares(self):
        self.assertEqual([("3ª pessoa", "stops"), ("passado", "stopped"), ("particípio", "stopped"), ("gerúndio", "stopping")], self.formas.de("stop", {"v"}))
        self.assertEqual("visited", self.verbo("visit")["passado"], "a sílaba fraca não dobra a letra")
        self.assertEqual("admitted", self.verbo("admit")["passado"])
        self.assertEqual({"3ª pessoa": "carries", "passado": "carried", "particípio": "carried", "gerúndio": "carrying"}, self.verbo("carry"))
        self.assertEqual("panicking", self.verbo("panic")["gerúndio"])

    def test_verbos_irregulares(self):
        self.assertEqual({"3ª pessoa": "goes", "passado": "went", "particípio": "gone", "gerúndio": "going"}, self.verbo("go"))
        self.assertEqual("making", self.verbo("make")["gerúndio"])
        self.assertEqual([("passado", "lay"), ("passado", "lied"), ("particípio", "lain"), ("particípio", "lied"), ("gerúndio", "lying")], self.formas.de("lie", {"v"})[1:])

    def test_ser_tem_formas_proprias(self):
        self.assertEqual([("presente", "am"), ("presente", "is"), ("presente", "are"), ("passado", "was"), ("passado", "were"), ("particípio", "been"), ("gerúndio", "being")], self.formas.de("be", {"v"}))

    def test_derivado_segue_o_verbo_de_que_veio(self):
        self.assertEqual(("rewrote", "rewritten"), (self.verbo("rewrite")["passado"], self.verbo("rewrite")["particípio"]))
        self.assertEqual("welcomed", self.verbo("welcome")["passado"], "não é um derivado de come")

    def test_plural(self):
        for p, plural in {"dog": "dogs", "box": "boxes", "child": "children", "knife": "knives", "potato": "potatoes", "person": "people", "quiz": "quizzes"}.items():
            self.assertEqual([("plural", plural)], self.formas.de(p, {"s"}), p)
        self.assertEqual([], self.formas.de("zzyzx", {"s"}), "sem ninguém usando, não há forma")

    def test_passado_nao_vira_plural(self):
        self.assertEqual([("plural", "sees")], self.formas.de("see", {"s"}))

    def test_plural_raro_so_serve_para_achar_a_palavra(self):
        self.assertEqual([("plural", "informations")], self.formas.de("information", {"s"}))
        self.assertFalse(self.formas.de_uso("information", "informations"))
        self.assertTrue(self.formas.de_uso("dog", "dogs"))

    def test_comparativo(self):
        self.assertEqual([("comparativo", "bigger"), ("superlativo", "biggest")], self.formas.de("big", {"a"}))
        self.assertEqual([("comparativo", "faster"), ("superlativo", "fastest")], self.formas.de("fast", {"a"}))
        self.assertEqual([("comparativo", "better"), ("superlativo", "best")], self.formas.de("good", {"a"}))
        self.assertEqual([], self.formas.de("own", {"a"}), "owner não é mais own")


if __name__ == "__main__":
    unittest.main()
