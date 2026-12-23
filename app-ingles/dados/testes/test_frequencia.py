import gzip
import os
import struct
import tempfile
import unittest

from dados.fontes.frequencia import gravar_frequencias, impressao, ler_wordfreq, restaurar_acentos


class FrequenciaTest(unittest.TestCase):
    def test_le_o_formato_do_wordfreq(self):
        # [{"format": "cB", "version": 1}, [], ["the"], ["você", "of"]]: a posição é a frequência.
        bruto = b"\x94\x82\xa6format\xa2cB\xa7version\x01\x90\x91\xa3the\x92" + b"\xa5voc\xc3\xaa" + b"\xa2of"
        with tempfile.TemporaryDirectory() as p:
            caminho = os.path.join(p, "l.gz")
            with gzip.open(caminho, "wb") as f:
                f.write(bruto)
            lidas = ler_wordfreq(caminho)
        self.assertEqual(set(lidas), {"the", "você", "of"})
        self.assertAlmostEqual(lidas["the"], 8.99)
        self.assertAlmostEqual(lidas["você"], 8.98)

    def test_grava_ordenado_e_com_uma_coluna_por_lingua(self):
        with tempfile.TemporaryDirectory() as p:
            caminho = os.path.join(p, "f.bin")
            gravar_frequencias(caminho, {"en": {"the": 7.73, "no": 6.0}, "pt": {"no": 7.0}})
            dados = open(caminho, "rb").read()
        n, colunas = struct.unpack_from(">II", dados)
        self.assertEqual((n, colunas), (2, 2))
        chaves = struct.unpack_from(">2i", dados, 8)
        self.assertEqual(list(chaves), sorted([impressao("the"), impressao("no")]))
        i = chaves.index(impressao("no"))
        self.assertEqual([dados[16 + i], dados[18 + i]], [180, 210])
        i = chaves.index(impressao("the"))
        self.assertEqual([dados[16 + i], dados[18 + i]], [232, 0])

    def test_acento_volta_so_quando_a_forma_sem_acento_e_rara(self):
        freq = {"você": 6.5, "voce": 4.0, "está": 6.5, "esta": 6.3, "nao": 3.4, "não": 7.1, "ate": 3.9, "até": 6.3, "avó": 4.5, "avô": 4.4}
        self.assertEqual(restaurar_acentos(freq), {"voce": "você", "nao": "não", "ate": "até"})


if __name__ == "__main__":
    unittest.main()
