import os
import tempfile
import unittest

from dados.tabelas import Leitor, gravar


class TabelasTest(unittest.TestCase):
    def setUp(self):
        self.pasta = tempfile.TemporaryDirectory()
        self.caminho = os.path.join(self.pasta.name, "t.bin")
        self.addCleanup(self.pasta.cleanup)

    def test_acha_tudo_que_gravou(self):
        linhas = [(f"chave {i:06d}", f"valor {i}".encode()) for i in range(50_000)]
        gravar(self.caminho, {"en": linhas, "vazia": []})
        leitor = Leitor(self.caminho)
        self.assertEqual(leitor.total("en"), 50_000)
        self.assertEqual(leitor.total("vazia"), 0)
        self.assertEqual(dict(leitor.percorrer("en")), dict(linhas))

    def test_recusa_chave_fora_de_ordem(self):
        with self.assertRaisesRegex(ValueError, "fora de ordem"):
            gravar(self.caminho, {"en": [("b", b"1"), ("a", b"2")]})

    def test_recusa_chave_repetida(self):
        with self.assertRaisesRegex(ValueError, "repetida"):
            gravar(self.caminho, {"en": [("a", b"1"), ("a", b"2")]})

    def test_registro_maior_que_um_bloco(self):
        grande = os.urandom(200_000)
        gravar(self.caminho, {"en": [("a", b"1"), ("b", grande), ("c", b"3")]})
        self.assertEqual(dict(Leitor(self.caminho).percorrer("en")), {"a": b"1", "b": grande, "c": b"3"})


if __name__ == "__main__":
    unittest.main()
