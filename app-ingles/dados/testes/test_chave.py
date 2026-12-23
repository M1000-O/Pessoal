import os
import unittest

from dados.chave import chave


class ChaveTest(unittest.TestCase):
    def test_mesmos_casos_do_kotlin(self):
        casos = open(os.path.join(os.path.dirname(__file__), "chaves.tsv"), encoding="utf-8").read().splitlines()
        self.assertEqual(len(casos), 10)
        for linha in casos:
            texto, esperado = linha.split("\t")
            self.assertEqual(chave(texto), esperado, texto)


if __name__ == "__main__":
    unittest.main()
