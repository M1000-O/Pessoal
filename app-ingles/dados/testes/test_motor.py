import unittest

from dados.fontes import motor


class TestMotor(unittest.TestCase):
    def test_pergunta_a_palavra_sozinha_e_em_uma_frase_da_classe(self):
        self.assertEqual(
            [("load", "", "load"), ("load", "s", "This is the load."), ("load", "v", "I want to load.")], motor.perguntas([("load", ["s", "v"])], "en")
        )
        self.assertEqual([("carregar", "", "carregar"), ("carregar", "v", "Eu quero carregar.")], motor.perguntas([("carregar", ["v"])], "pt"))

    def test_tira_a_resposta_de_dentro_da_frase(self):
        casos = {
            ("en", "s", "Esta é a carga."): "carga",
            ("en", "s", "Este é o motorista."): "motorista",
            ("en", "v", "Eu quero carregar."): "carregar",
            ("en", "v", "Quero desistir."): "desistir",
            ("en", "a", "É muito leve."): "leve",
            ("en", "", "Carga."): "Carga",
            ("en", "a", "Isso não faz sentido."): None,
            ("pt", "v", "I want to give up."): "give up",
            ("pt", "a", "It's very light."): "light",
            ("pt", "s", "This is the load."): "load",
        }
        for (de, classe, saida), esperada in casos.items():
            self.assertEqual(esperada, motor.resposta(de, classe, saida), saida)

    def test_exemplo_so_vale_se_voltar_quase_igual(self):
        self.assertTrue(motor.combina("the police laid the blame on the driver", "The police put the blame on the driver"))
        self.assertTrue(motor.combina("it's cold", "It is cold."))
        self.assertFalse(motor.combina("This factory turns out saws", "This factory just finishes saws"))
        self.assertFalse(motor.combina("he was running for dear life", "He was running for the dear life of a woman"))


if __name__ == "__main__":
    unittest.main()
