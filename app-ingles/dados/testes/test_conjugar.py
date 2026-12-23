import unittest

from dados.conjugar import conjugar


class ConjugarTest(unittest.TestCase):
    def conferir(self, verbo, **formas):
        c = conjugar(verbo)
        for tempo, esperado in formas.items():
            self.assertEqual(" ".join(c[tempo]) if isinstance(c[tempo], list) else c[tempo], esperado, f"{verbo} {tempo}")

    def test_regulares(self):
        self.conferir("gostar", pres="gosto gostas gosta gostamos gostais gostam", perf="gostei gostaste gostou gostamos gostastes gostaram",
                      subj="goste gostes goste gostemos gosteis gostem", ger="gostando", part="gostado")
        self.conferir("comer", imperf="comia comias comia comíamos comíeis comiam", perf="comi comeste comeu comemos comestes comeram", part="comido")
        self.conferir("partir", pres="parto partes parte partimos partis partem", perf="parti partiste partiu partimos partistes partiram")

    def test_mudancas_de_escrita(self):
        self.conferir("ficar", subj="fique fiques fique fiquemos fiqueis fiquem", perf="fiquei ficaste ficou ficamos ficastes ficaram")
        self.conferir("pagar", subj="pague pagues pague paguemos pagueis paguem")
        self.conferir("começar", subj="comece comeces comece comecemos comeceis comecem")
        self.conferir("conhecer", pres="conheço conheces conhece conhecemos conheceis conhecem", subj="conheça conheças conheça conheçamos conheçais conheçam")
        self.conferir("dirigir", pres="dirijo diriges dirige dirigimos dirigis dirigem")
        self.conferir("seguir", pres="sigo segues segue seguimos seguis seguem", subj="siga sigas siga sigamos sigais sigam", imp_tu="segue")
        self.conferir("passear", pres="passeio passeias passeia passeamos passeais passeiam", perf="passeei passeaste passeou passeamos passeastes passearam")
        self.conferir("odiar", pres="odeio odeias odeia odiamos odiais odeiam")

    def test_vogal_que_muda(self):
        self.conferir("sentir", pres="sinto sentes sente sentimos sentis sentem", subj="sinta sintas sinta sintamos sintais sintam")
        self.conferir("dormir", pres="durmo dormes dorme dormimos dormis dormem")
        self.conferir("subir", pres="subo sobes sobe subimos subis sobem")
        self.conferir("cair", pres="caio cais cai caímos caís caem", perf="caí caíste caiu caímos caístes caíram", part="caído")
        self.conferir("contribuir", pres="contribuo contribuis contribui contribuímos contribuís contribuem", perf="contribuí contribuíste contribuiu contribuímos contribuístes contribuíram")
        self.conferir("destruir", pres="destruo destróis destrói destruímos destruís destroem")
        self.conferir("introduzir", pres="introduzo introduzes introduz introduzimos introduzis introduzem", subj="introduza introduzas introduza introduzamos introduzais introduzam")

    def test_irregulares(self):
        self.conferir("ter", pres="tenho tens tem temos tendes têm", perf="tive tiveste teve tivemos tivestes tiveram", subj_fut="tiver tiveres tiver tivermos tiverdes tiverem")
        self.conferir("manter", pres="mantenho manténs mantém mantemos mantendes mantêm", perf="mantive mantiveste manteve mantivemos mantivestes mantiveram")
        self.conferir("ser", pres="sou és é somos sois são", imperf="era eras era éramos éreis eram", perf="fui foste foi fomos fostes foram", subj="seja sejas seja sejamos sejais sejam")
        self.conferir("ir", pres="vou vais vai vamos ides vão", imperf="ia ias ia íamos íeis iam", ger="indo")
        self.conferir("fazer", pres="faço fazes faz fazemos fazeis fazem", perf="fiz fizeste fez fizemos fizestes fizeram", fut="farei farás fará faremos fareis farão", part="feito")
        self.conferir("pôr", pres="ponho pões põe pomos pondes põem", perf="pus puseste pôs pusemos pusestes puseram", ger="pondo", part="posto")
        self.conferir("propor", pres="proponho propões propõe propomos propondes propõem", inf_p="propor propores propor propormos propordes proporem")
        self.conferir("dizer", perf="disse disseste disse dissemos dissestes disseram", cond="diria dirias diria diríamos diríeis diriam", imp_tu="diz")
        self.conferir("ver", pres="vejo vês vê vemos vedes veem", subj_fut="vir vires vir virmos virdes virem", part="visto")
        self.conferir("vir", pres="venho vens vem vimos vindes vêm", perf="vim vieste veio viemos viestes vieram", ger="vindo", part="vindo")
        self.conferir("pedir", pres="peço pedes pede pedimos pedis pedem", subj="peça peças peça peçamos peçais peçam")
        self.conferir("ler", pres="leio lês lê lemos ledes leem", perf="li leste leu lemos lestes leram")
        self.conferir("poder", pres="posso podes pode podemos podeis podem", perf="pude pudeste pôde pudemos pudestes puderam")
        self.conferir("querer", pres="quero queres quer queremos quereis querem", perf="quis quiseste quis quisemos quisestes quiseram")


if __name__ == "__main__":
    unittest.main()
