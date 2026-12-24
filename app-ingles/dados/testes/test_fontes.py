import gzip
import os
import tempfile
import unittest

from dados.fontes import freedict, niveis, pronuncia, telas, wordnet
from dados.fontes.proposta import Proposta


class TestFontes(unittest.TestCase):
    def setUp(self):
        self._pasta = tempfile.TemporaryDirectory()
        self.addCleanup(self._pasta.cleanup)

    def gravar(self, nome: str, texto: str) -> str:
        caminho = os.path.join(self._pasta.name, nome)
        os.makedirs(os.path.dirname(caminho), exist_ok=True)
        with open(caminho, "w", encoding="utf-8") as f:
            f.write(texto)
        return caminho

    def test_freedict_do_ingles_para_o_portugues(self):
        caminho = os.path.join(self._pasta.name, "a.dict.dz")
        with gzip.open(caminho, "wt", encoding="utf-8") as f:
            f.write("\nThe Project:\n\n  Texto da capa.\n\n"
                    "load /loud/ <s> <vt>\n1. carga, carregamento\n2. carregar\nabandoned /ɐbˈandənd/ <adj>\nabandonado\nrun up /rʌnʌp/\nalçar, içar\n")
        lidas = list(freedict.ler(caminho, "en"))
        self.assertEqual(
            [("load", "", "carga"), ("load", "", "carregamento"), ("load", "", "carregar"), ("abandoned", "a", "abandonado"), ("run up", "", "alçar"), ("run up", "", "içar")],
            [(p.en, p.classe, p.pt) for p in lidas],
        )
        self.assertGreater(lidas[0].peso, lidas[2].peso, "o que vem antes vale mais")

    def test_freedict_do_portugues_para_o_ingles(self):
        caminho = os.path.join(self._pasta.name, "b.dict.dz")
        with gzip.open(caminho, "wt", encoding="utf-8") as f:
            f.write("motorista /mˌutuɾˈiʃtɐ/\n1. motorist\n2. conductor, driver\n")
        self.assertEqual([("motorist", "motorista"), ("conductor", "motorista"), ("driver", "motorista")], [(p.en, p.pt) for p in freedict.ler(caminho, "pt")])

    def test_wordnet_junta_o_ingles_e_o_portugues_pelo_sentido(self):
        self.gravar("yaml/entries-l.yaml", "load:\n  n:\n    pronunciation:\n    - value: ləʊd\n    sense:\n    - id: 'load%1:06:00::'\n      synset: 03684787-n\n"
                    "  v:\n    sense:\n    - id: 'load%2:35:00::'\n      synset: 01493444-v\nburden:\n  n:\n    sense:\n    - id: 'burden%1:06:01::'\n      synset: 03684787-n\n")
        self.gravar("yaml/noun.artifact.yaml", "03684787-n:\n  definition:\n  - weight to be borne or conveyed\n  example:\n  - the truck carried a heavy load\n  ili: i1\n  members:\n  - burden\n  - load\n  partOfSpeech: n\n")
        self.gravar("yaml/verb.contact.yaml", "01493444-v:\n  definition:\n  - fill or place a load on\n  members:\n  - load\n  partOfSpeech: v\n")
        self.gravar("own/own-en-wordsenses.ttl",
                    'own-en:synset-03679986-n owns:containsWordSense own-en:wordsense-03679986-n-1 .\n\n'
                    'own-en:wordsense-03679986-n-1 a owns:WordSense ;\n    rdfs:label "load"@en ;\n    owns:senseKey "load%1:06:00::" ;\n    owns:senseNumber "1" ;\n    owns:tagCount "12"^^xsd:nonNegativeInteger ;\n    owns:wordNumber "1" .\n')
        self.gravar("own/own-pt-words.ttl", 'own-pt:word-carga-n a owns:Word ;\n    owns:lemma "carga"@pt ;\n    owns:pos "n" .\n\n'
                    'own-pt:wordsense-03679986-n-1 owns:word own-pt:word-carga-n .\n\nown-pt:wordsense-03679986-n-2 owns:word own-pt:word-carregamento-n .\n')
        rede = wordnet.ler(os.path.join(self._pasta.name, "yaml"), os.path.join(self._pasta.name, "own"))
        nome, verbo = rede.sentidos["load"]
        self.assertEqual(("s", "weight to be borne or conveyed", ["carga", "carregamento"], ["the truck carried a heavy load"], 12), (nome.classe, nome.definicao, nome.traducoes, nome.exemplos, nome.uso))
        self.assertEqual(["burden"], nome.sinonimos)
        self.assertEqual(("v", []), (verbo.classe, verbo.traducoes))
        self.assertFalse(nome.nome_proprio)
        self.assertEqual({("load", "s", "carga"), ("load", "s", "carregamento"), ("burden", "s", "carga"), ("burden", "s", "carregamento")}, {(p.en, p.classe, p.pt) for p in rede.propostas()})

    def test_wordnet_le_as_palavras_que_parecem_outra_coisa(self):
        self.gravar("yaml/entries-n.yaml", "no:\n  r:\n    sense:\n    - id: 'no%4:02:00::'\n      synset: 00025000-r\n1900:\n  n:\n    sense:\n    - id: 'x'\n      synset: 00025001-n\n")
        self.gravar("yaml/entries-L-name.yaml", "London:\n  e:\n    sense:\n    - id: 'london%1:15:00::'\n      synset: 08890000-e\n")
        self.gravar("yaml/adv.all.yaml", "00025000-r:\n  definition:\n  - not in any degree\n  members:\n  - no\n00025001-n:\n  definition:\n  - a year\n  members:\n  - 1900\n")
        self.gravar("yaml/name.location.yaml", "08890000-e:\n  definition:\n  - the capital of the United Kingdom\n  members:\n  - London\n")
        self.gravar("own/own-en-wordsenses.ttl", "")
        self.gravar("own/own-pt-words.ttl", "")
        rede = wordnet.ler(os.path.join(self._pasta.name, "yaml"), os.path.join(self._pasta.name, "own"))
        self.assertEqual({"no", "1900", "London"}, set(rede.sentidos))
        self.assertEqual(("s", True), (rede.sentidos["London"][0].classe, rede.sentidos["London"][0].nome_proprio))

    def test_pronuncia_fica_com_a_variante_que_combina_com_a_escrita(self):
        caminho = self.gravar("en_US.txt", "twenty\t/ˈtwɛni/, /ˈtwɛnti/\nrecord\t/ˈɹɛkɝd/, /ɹɪˈkɔɹd/\nload\t/ˈɫoʊd/\ndon't\t/ˈdoʊn/, /ˈdoʊnt/\n")
        lidas = pronuncia.ler(caminho)
        self.assertEqual("/ˈtwɛnti/", lidas["twenty"])
        self.assertEqual("/ˈɹɛkɝd/, /ɹɪˈkɔɹd/", lidas["record"], "nome e verbo mudam a sílaba forte: ficam as duas")
        self.assertEqual("/ˈɫoʊd/", lidas["load"])
        self.assertEqual("/ˈdoʊnt/", lidas["don't"])

    def test_textos_de_tela_em_pares(self):
        en = self.gravar("app/res/values/strings.xml", """<?xml version="1.0"?><resources xmlns:xliff="urn:oasis:names:tc:xliff:document:1.2">
            <string name="a">Don\\'t ask again</string><string name="b">Save &amp; exit</string><string name="c">Call <xliff:g id="x">%1$s</xliff:g></string>
            <string name="d" translatable="false">Wi-Fi Direct</string><string name="e">"Sign in"</string><string name="f">Line one\\nline two</string>
            <string name="g">OK</string><string name="h">Only here</string><plurals name="p"><item quantity="one">%d day</item></plurals><string name="i">Edit photo…</string></resources>""")
        self.gravar("app/res/values-pt-rBR/strings.xml", """<resources><string name="a">Não perguntar novamente</string><string name="b">Salvar e sair</string><string name="c">Ligar para %1$s</string>
            <string name="d">Wi-Fi Direct</string><string name="e">Fazer login</string><string name="f">Linha um\\nlinha dois</string><string name="g">OK</string><string name="i">Editar foto…</string></resources>""")
        self.assertEqual([("Don't ask again", "Não perguntar novamente"), ("Save & exit", "Salvar e sair"), ("Sign in", "Fazer login"), ("Edit photo", "Editar foto")], list(telas.ler(en)))

    def test_texto_de_tela_fica_com_a_traducao_que_mais_apps_usam(self):
        apps = [[("Sign in", "Fazer login"), ("Turn off", "Desativar")], [("Sign in", "Entrar"), ("Turn off", "Desligar")], [("sign in", "Entrar")], [("Turn off", "Desativar")]]
        self.assertEqual([("Sign in", "Entrar"), ("Turn off", "Desativar")], telas.escolher(apps))

    def test_nivel_e_o_mais_facil_da_palavra(self):
        a = self.gravar("a.csv", "headword,pos,CEFR,CoreInventory 1,CoreInventory 2,Threshold\nload,noun,B1,,,\nload,verb,B2,,,\na.m./A.M./am/AM,adverb,A1,,,\n")
        b = self.gravar("b.csv", "headword,pos,CEFR,notes\ncloak,noun,C1,\nload,noun,C1,\n")
        self.assertEqual({"load": "B1", "a.m.": "A1", "A.M.": "A1", "am": "A1", "AM": "A1", "cloak": "C1"}, niveis.ler([a, b]))


if __name__ == "__main__":
    unittest.main()
