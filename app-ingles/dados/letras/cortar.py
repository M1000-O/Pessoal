import io, sys
from fontTools.ttLib import TTFont
from fontTools import subset
from fontTools.varLib import instancer
origem, destino, *eixos = sys.argv[1:]
f = TTFont(origem)
if eixos:
    f = instancer.instantiateVariableFont(f, {e.split("=")[0]: (float(e.split("=")[1]) if ":" not in e else tuple(map(float, e.split("=")[1].split(":")))) for e in eixos})
    b = io.BytesIO(); f.save(b); b.seek(0); f = TTFont(b)
faixas = [(0x20,0x7E),(0xA0,0x17F),(0x192,0x192),(0x1CD,0x1DC),(0x218,0x21B),(0x250,0x2AF),(0x2B0,0x2FF),(0x300,0x36F),(0x3B8,0x3B8),(0x3B2,0x3B2),(0x3C7,0x3C7),(0x1E00,0x1EFF),(0x2010,0x2027),(0x202F,0x203A),(0x2044,0x2044),(0x20AC,0x20AC),(0x2122,0x2122),(0x2190,0x2199),(0x2212,0x2212),(0x00D7,0x00D7),(0x2260,0x2265),(0x25CF,0x25CF),(0x2713,0x2714)]
quer = {c for a,b in faixas for c in range(a,b+1)}
tem = set(f.getBestCmap())
print(origem, "faltam do IPA:", " ".join(chr(c) for c in map(ord, "ɑæʌɛəɝɚɪʊɔɒɜɐθðʃʒŋɹɾɡɫʔˈˌː") if c not in tem) or "nada")
o = subset.Options(); o.layout_features = ["kern","liga","calt","ccmp","mark","mkmk","locl","tnum"]; o.name_IDs = ["*"]; o.notdef_outline = True; o.hinting = False
s = subset.Subsetter(o); s.populate(unicodes=quer & tem); s.subset(f); f.save(destino)
