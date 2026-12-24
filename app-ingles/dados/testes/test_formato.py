import json
import os
import tempfile
import unittest

from dados.chave import chave_de_frase
from dados.formato import gravar_dicionario
from dados.tabelas import Leitor
from dados.testes import amostra


class FormatoTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.pasta = tempfile.TemporaryDirectory()
        caminho = os.path.join(cls.pasta.name, "d.bin")
        gravar_dicionario(caminho, {"en": amostra.EN, "pt": amostra.PT}, amostra.FRASES, amostra.uso)
        leitor = Leitor(caminho)
        cls.t = {nome: dict(leitor.percorrer(nome)) for nome in ("en", "pt", "expr_en", "sugestoes", "niveis", "frases", "memoria_en")}
        cls.addClassCleanup(cls.pasta.cleanup)

    def test_verbetes_de_mesma_chave_ficam_juntos_e_na_ordem(self):
        valor = self.t["pt"]["avo"]
        self.assertEqual([v["p"] for v in json.loads(valor[2:])], ["avó", "avô"])
        self.assertEqual(self.t["en"]["go"][:2], b"62")

    def test_parte_vazia_nao_e_gravada(self):
        self.assertEqual(json.loads(self.t["en"]["went"][2:]), [{"p": "went", "us": "/ˈwɛnt/", "uk": "/wˈɛnt/", "de": [["go", "passado"]]}])

    def test_expressoes_pela_primeira_palavra(self):
        self.assertEqual(json.loads(self.t["expr_en"]["make"]), ["make up one's mind"])

    def test_sugestoes_mais_usadas_primeiro(self):
        self.assertEqual(json.loads(self.t["sugestoes"]["w"])[:3], [["went", "en"], ["water", "en"], ["well-known", "en"]])
        self.assertEqual(json.loads(self.t["sugestoes"]["vo"]), [["você", "pt"]])

    def test_palavras_por_nivel_mais_usadas_primeiro(self):
        self.assertEqual(json.loads(self.t["niveis"]["A1"])[:4], ["the", "to", "i", "go"])
        self.assertEqual(json.loads(self.t["niveis"]["B2"]), ["saw", "polish"])

    def test_frases_e_memoria(self):
        self.assertEqual(self.t["frases"]["1"].decode(), "I saw him yesterday.\tEu o vi ontem.")
        self.assertEqual(self.t["memoria_en"]["how are you doing"], b"2")

    def test_chave_de_frase(self):
        self.assertEqual(chave_de_frase("  “Yes, I do!”  "), "yes i do")
        self.assertEqual(chave_de_frase("Don’t give up…"), "don't give up")


if __name__ == "__main__":
    unittest.main()
