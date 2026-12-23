import unittest

from dados.preparar_portugues import adjetivos_variaveis, formas_de_tu, imperativos, parece_verbo, verbos_citados, verbos_do_ingles


class PrepararPortuguesTest(unittest.TestCase):
    def test_formas_de_tu(self):
        tabela = formas_de_tu(["gostar", "comer", "ter", "mostrar"], nomes={"mostra", "gosto"})
        self.assertEqual(tabela["gostas"], ("gosta", "I", 0))  # conferida à mão
        self.assertEqual(tabela["tens"], ("tem", "I", 0))
        self.assertEqual(tabela["tenhas"], ("tenha", "S", 0))
        self.assertEqual(tabela["gostaste"], ("gostou", "I", 1))
        self.assertEqual(tabela["comias"], ("comia", "I", 1))
        self.assertEqual(tabela["mostras"], ("mostra", "I", 2))  # também é plural de "mostra"
        self.assertEqual(tabela["gostares"], ("gostar", "F", 2))

    def test_plural_de_nome_ou_adjetivo_fica_marcado_como_duvidoso(self):
        nomes = {"estranho", "melhor", "militar", "nota", "olhar", "livraria", "corte", "mulher"}
        tabela = formas_de_tu(["estranhar", "melhorar", "militar", "notar", "olhar", "livrar", "cortar"], nomes)
        for forma in ("estranhas", "melhores", "militares", "notas", "olhares", "livrarias"):
            self.assertEqual(tabela[forma][2], 2, forma)
        self.assertNotIn("cortes", tabela)

    def test_subjuntivo_de_verbo_em_ar_sempre_e_duvidoso(self):
        # "não fixes isso" é verbo, mas "fixes" e "cases" também são outras coisas.
        tabela = formas_de_tu(["fixar", "gostar"], nomes=set())
        self.assertEqual(tabela["fixes"][2], 2)
        self.assertEqual(tabela["gostes"][2], 2)

    def test_infinitivo_de_tu_so_vale_com_outra_pista(self):
        tabela = formas_de_tu(["ir", "poder"], nomes={"poder"})
        self.assertEqual(tabela["ires"], ("ir", "F", 2))
        self.assertEqual(tabela["poderes"], ("poder", "F", 2))  # "para poderes sair", "os poderes"

    def test_imperativos(self):
        tabela = imperativos(["clicar", "seguir", "fazer", "ver", "pôr"])
        self.assertEqual(tabela, {"clica": "clique", "segue": "siga", "faz": "faça", "vê": "veja", "põe": "ponha"})

    def test_adjetivo_terminado_em_ar_nao_e_verbo(self):
        freq = {"falar": 6, "falou": 6, "fala": 6, "falando": 5.5, "falava": 5, "fale": 5, "falaram": 5, "popular": 5, "popula": 1.2}
        self.assertTrue(parece_verbo("falar", freq))
        self.assertFalse(parece_verbo("popular", freq))

    def test_adjetivos_que_mudam_com_o_genero(self):
        freq = {"novo": 6, "nova": 6, "partido": 5, "partida": 5, "momento": 6, "carro": 6, "carra": 0.5}
        self.assertEqual(adjetivos_variaveis({"novo", "partido", "grande", "carro"}, freq), ["novo", "partido"])

    def test_verbos_do_ingles(self):
        linhas = ["headword,pos,CEFR,x", "click,verb,A2,", "click,noun,A2,", "a.m./A.M.,adverb,A1,", "co-operate/cooperate,verb,B1,", "table,noun,A1,", "go,verb,A1,"]
        self.assertEqual(verbos_do_ingles(linhas), {"click", "co-operate", "cooperate", "go"})

    def test_verbos_citados(self):
        texto = "# {nota} | x\n{pisar} na bola | {cometer} um erro | to mess up\n{pôr} | {colocar}\n"
        self.assertEqual(verbos_citados(texto), {"pisar", "cometer", "pôr", "colocar"})


if __name__ == "__main__":
    unittest.main()
