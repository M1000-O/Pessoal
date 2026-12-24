"""Pronúncia em alfabeto fonético: ipa-dict (MIT), americana e britânica."""


def _forte(som: str) -> int:
    """Quantas vogais vêm antes da sílaba forte."""
    return sum(c in "aeiouæɑɒɔəɛɜɝɚɪʊʌɐ" for c in som.split("ˈ")[0]) if "ˈ" in som else -1


def ler(caminho: str) -> dict[str, str]:
    """Palavra → pronúncia. Ficam duas só quando a sílaba forte muda, como em "record"."""
    lidas = {}
    with open(caminho, encoding="utf-8") as f:
        for linha in f:
            palavra, _, sons = linha.rstrip("\n").partition("\t")
            variantes = [s.strip() for s in sons.split(",") if s.strip()]
            if not variantes:
                continue
            # A fala rápida engole letras ("tweni"); quem está aprendendo precisa da forma cheia.
            cheias = [v for v in variantes if "nt" in v] if "nt" in palavra.replace("'", "") else []
            primeira = (cheias or variantes)[0]
            outra = next((v for v in variantes if _forte(v) != _forte(primeira) and "ˈ" in v and "ˈ" in primeira), None)
            lidas[palavra] = f"{primeira}, {outra}" if outra else primeira
    return lidas
