"""Converte os ícones Lucide (SVG, licença ISC) nos desenhos que o Android usa.

Uso: python3 -m dados.icones PASTA_DO_LUCIDE_STATIC
"""

import re
import sys
import xml.etree.ElementTree as ET

DESTINO = "app/src/main/res/drawable"
ICONES = {
    "ouvir": "volume-2", "devagar": "turtle", "falar": "mic", "repetir": "speech", "copiar": "copy", "colar": "clipboard-paste", "salvar": "bookmark", "salvo": "bookmark-check", "traduzir": "languages",
    "dicionario": "book-open", "treinar": "dumbbell", "ajustes": "settings", "buscar": "search", "fechar": "x", "seguinte": "chevron-right", "abrir": "chevron-down",
    "trocar": "arrow-left-right", "parar": "square", "certo": "check", "sequencia": "flame", "comecar": "play", "apagar": "trash-2", "desfazer": "undo-2",
    "de_novo": "refresh-cw", "expressao": "sparkles", "escrever": "pen-line", "tela": "scan-text", "palavra": "pointer", "privacidade": "shield-check", "trazer": "upload",
    "guardar": "download", "abrir_fora": "external-link", "info": "info", "dica": "lightbulb", "mais": "plus", "menos": "minus", "voltar": "arrow-left", "aviso": "circle-alert",
    "letra_menor": "a-arrow-down", "letra_maior": "a-arrow-up",
}


def _numero(x: float) -> str:
    return f"{x:.3f}".rstrip("0").rstrip(".")


def caminho(elemento: ET.Element) -> str:
    """O desenho de um elemento do SVG escrito como um caminho só."""
    tipo = elemento.tag.split("}")[-1]
    v = {k: float(x) for k, x in elemento.attrib.items() if re.fullmatch(r"-?[\d.]+", x)}
    n = _numero
    if tipo == "path":
        return elemento.attrib["d"]
    if tipo == "circle":
        x, y, r = v["cx"], v["cy"], v["r"]
        return f"M{n(x - r)} {n(y)}a{n(r)} {n(r)} 0 1 0 {n(2 * r)} 0a{n(r)} {n(r)} 0 1 0 {n(-2 * r)} 0"
    if tipo == "line":
        return f"M{n(v['x1'])} {n(v['y1'])}L{n(v['x2'])} {n(v['y2'])}"
    if tipo in ("polyline", "polygon"):
        p = elemento.attrib["points"].replace(",", " ").split()
        return "M" + "L".join(f"{a} {b}" for a, b in zip(p[::2], p[1::2])) + ("Z" if tipo == "polygon" else "")
    if tipo == "rect":
        x, y, w, h, r = v.get("x", 0), v.get("y", 0), v["width"], v["height"], v.get("rx", v.get("ry", 0))
        arco = lambda dx, dy: f"a{n(r)} {n(r)} 0 0 1 {n(dx)} {n(dy)}" if r else ""
        return f"M{n(x + r)} {n(y)}h{n(w - 2 * r)}{arco(r, r)}v{n(h - 2 * r)}{arco(-r, r)}h{n(-(w - 2 * r))}{arco(-r, -r)}v{n(-(h - 2 * r))}{arco(r, -r)}Z"
    raise ValueError(f"elemento desconhecido: {tipo}")


def desenho(svg: str) -> str:
    raiz = ET.fromstring(svg)
    linhas = "".join(
        f'    <path android:pathData="{caminho(e)}" android:strokeColor="#FF000000" android:strokeWidth="2" android:strokeLineCap="round" android:strokeLineJoin="round" />\n' for e in raiz
    )
    return f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">\n{linhas}</vector>\n'


def principal(pasta: str) -> None:
    for nome, original in ICONES.items():
        with open(f"{pasta}/icons/{original}.svg", encoding="utf-8") as f:
            texto = desenho(f.read())
        with open(f"{DESTINO}/ic_{nome}.xml", "w", encoding="utf-8") as f:
            f.write(texto)
    print(len(ICONES), "ícones")


if __name__ == "__main__":
    principal(sys.argv[1])
