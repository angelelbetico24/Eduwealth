"""Genera el documento Word del Proyecto III con el formato del «Documento de Análisis y Diseño v2».

Uso:
    python generar_word.py <plantilla v2.docx> <salida.docx>

Toma de la plantilla la portada (con el logo), el encabezado, el pie, los estilos y las viñetas, y
sustituye el cuerpo por los informes de esta carpeta (0-… a 6-…), numerados como los entregables
del enunciado (1 a 7). Después hay que abrirlo en Word y actualizar el índice (lo hace el paso con
Word por COM descrito en CLAUDE.md, o a mano: clic derecho en el índice > Actualizar campos).
"""
import re
import struct
import sys
import zipfile
from pathlib import Path
from xml.sax.saxutils import escape

CARPETA = Path(__file__).resolve().parent
ARCHIVOS = ['0-codigo-fuente.md', '1-casos-prueba.md', '2-cobertura.md', '3-calidad-depuracion.md',
            '4-auditoria-seguridad.md', '5-registro-ia.md', '6-ejecucion-readme.md']
APAISADO = {'5-registro-ia.md'}          # como el registro de IA de la v2
TITULO = 'Proyecto Integral III: Pruebas y detección de errores'

ANCHO_VERTICAL = 9026                     # 11909 − 2 × 1440
ANCHO_APAISADO = 16834 - 2 * 1080
MONO = '<w:rFonts w:ascii="Roboto Mono" w:hAnsi="Roboto Mono" w:cs="Roboto Mono" w:eastAsia="Roboto Mono" />'
BORDE_TABLA = ''.join(f'<w:{b} w:val="single" w:sz="6" w:space="0" w:color="c4c7c5" />'
                      for b in ('top', 'left', 'bottom', 'right', 'insideH', 'insideV'))
SECT_VERTICAL = ('<w:sectPr><w:headerReference r:id="rId20" w:type="default" /><w:footerReference r:id="rId21" '
                 'w:type="default" /><w:type w:val="nextPage" /><w:pgSz w:h="16834" w:w="11909" w:orient="portrait" />'
                 '<w:pgMar w:bottom="1440" w:top="1440" w:left="1440" w:right="1440" w:header="720" w:footer="720" />'
                 '{num}</w:sectPr>')
SECT_APAISADO = ('<w:sectPr><w:headerReference r:id="rId20" w:type="default" /><w:footerReference r:id="rId21" '
                 'w:type="default" /><w:type w:val="nextPage" /><w:pgSz w:h="11909" w:w="16834" w:orient="landscape" />'
                 '<w:pgMar w:bottom="1080" w:top="1260" w:left="1080" w:right="1080" w:header="720" w:footer="720" />'
                 '</w:sectPr>')

imagenes = []        # (rId, ruta, nombre)
marcador = [9000]


# ---------------------------------------------------------------- renumeración (0-6 → 1-7)

def renumerar(texto):
    """Pasa las referencias «n.m» y «apartado n» de los informes a la numeración del documento."""
    texto = re.sub(r'(?<![\d.,])\b([0-6])\.(\d)\b(?!\d|\.\d)', lambda m: f'{int(m[1]) + 1}.{m[2]}', texto)
    return re.sub(r'\bapartado ([0-6])\b(?![.\d])', lambda m: f'apartado {int(m[1]) + 1}', texto)


def renumerar_fuera_de_codigo(texto):
    partes = re.split(r'(`[^`]*`)', texto)
    return ''.join(p if p.startswith('`') else renumerar(p) for p in partes)


# ---------------------------------------------------------------- texto en línea

def run(texto, negrita=False, cursiva=False, codigo=False, tam=None, color=None):
    rpr = ''
    if codigo:
        rpr += MONO + '<w:color w:val="188038" />'
    if negrita:
        rpr += '<w:b w:val="1" /><w:bCs w:val="1" />'
    if cursiva:
        rpr += '<w:i w:val="1" /><w:iCs w:val="1" />'
    if color and not codigo:
        rpr += f'<w:color w:val="{color}" />'
    if tam:
        t = tam - 2 if codigo else tam
        rpr += f'<w:sz w:val="{t}" /><w:szCs w:val="{t}" />'
    return f'<w:r><w:rPr>{rpr}</w:rPr><w:t xml:space="preserve">{escape(texto)}</w:t></w:r>'


def runs(texto, tam=None, negrita=False, cursiva=False, color=None):
    texto = re.sub(r'\[([^\]]+)\]\([^)]+\)', r'\1', texto).replace('\\|', '|')
    salida = []
    for trozo in re.split(r'(\*\*[^*]+\*\*|`[^`]+`|(?<![\w*])\*[^*\s][^*]*\*(?![\w*]))', texto):
        if not trozo:
            continue
        if trozo.startswith('**'):
            salida.append(runs(trozo[2:-2], tam, True, cursiva, color))
        elif trozo.startswith('`'):
            salida.append(run(trozo[1:-1], negrita, cursiva, True, tam or 20))
        elif trozo.startswith('*') and trozo.endswith('*') and len(trozo) > 2:
            salida.append(run(trozo[1:-1], negrita, True, False, tam, color))
        else:
            salida.append(run(trozo, negrita, cursiva, False, tam, color))
    return ''.join(salida)


# ---------------------------------------------------------------- bloques

def parrafo(contenido, despues=120):
    return f'<w:p><w:pPr><w:spacing w:after="{despues}" /></w:pPr>{contenido}</w:p>'


def marca():
    marcador[0] += 1
    n = marcador[0]
    return f'<w:bookmarkStart w:id="{n}" w:name="_p3_{n}" /><w:bookmarkEnd w:id="{n}" />'


def titulo(nivel, texto, salto=True):
    if nivel == 1:
        brk = '<w:pageBreakBefore w:val="1" />' if salto else ''
        return (f'<w:p><w:pPr><w:pStyle w:val="Heading2" />{brk}<w:spacing w:after="80" w:before="0" '
                f'w:lineRule="auto" /><w:outlineLvl w:val="0" /><w:rPr><w:b w:val="1" /><w:bCs w:val="1" /><w:sz w:val="34" />'
                f'<w:szCs w:val="34" /></w:rPr></w:pPr>{marca()}{runs(texto)}</w:p>')
    if nivel == 2:
        return (f'<w:p><w:pPr><w:pStyle w:val="Heading3" /><w:spacing w:before="240" w:lineRule="auto" /><w:outlineLvl w:val="1" />'
                f'<w:rPr><w:b w:val="1" /><w:bCs w:val="1" /><w:color w:val="000000" /><w:sz w:val="26" />'
                f'<w:szCs w:val="26" /></w:rPr></w:pPr>{marca()}{runs(texto)}</w:p>')
    return (f'<w:p><w:pPr><w:pStyle w:val="Heading4" /><w:spacing w:after="40" w:before="240" w:lineRule="auto" />'
            f'<w:rPr><w:b w:val="1" /><w:bCs w:val="1" /><w:color w:val="000000" /><w:sz w:val="22" />'
            f'<w:szCs w:val="22" /></w:rPr></w:pPr>{marca()}{runs(texto, 22, True, color="000000")}</w:p>')


def vineta(texto, nivel=0):
    izq = 720 + 720 * nivel
    return (f'<w:p><w:pPr><w:numPr><w:ilvl w:val="{nivel}" /><w:numId w:val="28" /></w:numPr>'
            f'<w:spacing w:after="0" /><w:ind w:left="{izq}" w:hanging="360" /></w:pPr>{runs(texto)}</w:p>')


def bloque_codigo(lineas):
    cuerpo = '<w:br />'.join(f'<w:t xml:space="preserve">{escape(l)}</w:t>' for l in lineas)
    return ('<w:p><w:pPr><w:keepLines w:val="1" /><w:pBdr>'
            + ''.join(f'<w:{b} w:val="single" w:sz="4" w:space="4" w:color="cbd5e1" />'
                      for b in ('top', 'left', 'bottom', 'right'))
            + '</w:pBdr><w:shd w:val="clear" w:color="auto" w:fill="f8fafc" /><w:spacing w:before="80" '
              'w:after="160" w:line="240" w:lineRule="auto" /></w:pPr><w:r><w:rPr>' + MONO
            + f'<w:color w:val="1e293b" /><w:sz w:val="16" /><w:szCs w:val="16" /></w:rPr>{cuerpo}</w:r></w:p>')


def cita(lineas):
    salida = []
    for l in lineas:
        item = re.match(r'^- (.*)$', l)
        texto = ('• ' + item[1]) if item else l
        salida.append('<w:p><w:pPr><w:pBdr><w:left w:val="single" w:sz="12" w:space="8" w:color="94a3b8" />'
                      '</w:pBdr><w:shd w:val="clear" w:color="auto" w:fill="f8fafc" /><w:spacing w:after="40" />'
                      f'<w:ind w:left="{720 if item else 360}" /></w:pPr>{runs(texto, 20)}</w:p>')
    return ''.join(salida) + parrafo('', 60)


def celdas(linea):
    s = linea.strip().strip('|')
    partes, actual, i = [], '', 0
    while i < len(s):
        if s[i] == '\\' and i + 1 < len(s) and s[i + 1] == '|':
            actual += '\\|'
            i += 2
            continue
        if s[i] == '|':
            partes.append(actual.strip())
            actual = ''
        else:
            actual += s[i]
        i += 1
    partes.append(actual.strip())
    return partes


def tabla(filas, ancho_total):
    cab, cuerpo = celdas(filas[0]), [celdas(f) for f in filas[2:]]
    n = len(cab)
    medias = [sum(min(len(f[i]) if i < len(f) else 0, 120) for f in cuerpo) / max(len(cuerpo), 1) for i in range(n)]
    pesos = [max(m ** 0.5 * 10, len(cab[i]) * 2.2, 28) for i, m in enumerate(medias)]
    anchos = [int(p / sum(pesos) * ancho_total) for p in pesos]
    anchos[-1] += ancho_total - sum(anchos)

    def celda(texto, i, cabecera):
        sombra = '<w:shd w:val="clear" w:color="auto" w:fill="e2e8f0" />' if cabecera else ''
        return (f'<w:tc><w:tcPr><w:tcW w:w="{anchos[i]}" w:type="dxa" />{sombra}</w:tcPr><w:p><w:pPr>'
                f'<w:spacing w:after="0" w:line="240" w:lineRule="auto" /></w:pPr>{runs(texto, 18, cabecera)}</w:p></w:tc>')

    def fila(valores, cabecera):
        trpr = '<w:cantSplit w:val="1" />' + ('<w:tblHeader w:val="1" />' if cabecera else '')
        valores = (valores + [''] * n)[:n]
        return f'<w:tr><w:trPr>{trpr}</w:trPr>' + ''.join(celda(v, i, cabecera) for i, v in enumerate(valores)) + '</w:tr>'

    return (f'<w:tbl><w:tblPr><w:tblW w:w="{ancho_total}" w:type="dxa" /><w:tblBorders>{BORDE_TABLA}</w:tblBorders>'
            '<w:tblLayout w:type="fixed" /><w:tblCellMar><w:top w:w="60" w:type="dxa" /><w:left w:w="90" w:type="dxa" />'
            '<w:bottom w:w="60" w:type="dxa" /><w:right w:w="90" w:type="dxa" /></w:tblCellMar></w:tblPr><w:tblGrid>'
            + ''.join(f'<w:gridCol w:w="{a}" />' for a in anchos) + '</w:tblGrid>'
            + fila(cab, True) + ''.join(fila(f, False) for f in cuerpo) + '</w:tbl>' + parrafo('', 60))


def imagen(texto_alt, ruta):
    datos = ruta.read_bytes()
    ancho, alto = struct.unpack('>II', datos[16:24])
    rid = f'rIdP3{len(imagenes) + 1}'
    nombre = f'p3_{len(imagenes) + 1}.png'
    imagenes.append((rid, ruta, nombre))
    cx = 5450000
    cy = int(cx * alto / ancho)
    n = 8000 + len(imagenes)
    dibujo = (f'<w:drawing><wp:inline distB="114300" distT="114300" distL="114300" distR="114300"><wp:extent cx="{cx}" '
              f'cy="{cy}" /><wp:effectExtent b="0" l="0" r="0" t="0" /><wp:docPr id="{n}" name="{nombre}" '
              f'descr="{escape(texto_alt)}" /><a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">'
              f'<pic:pic><pic:nvPicPr><pic:cNvPr id="0" name="{nombre}" /><pic:cNvPicPr preferRelativeResize="0" />'
              f'</pic:nvPicPr><pic:blipFill><a:blip r:embed="{rid}" /><a:srcRect b="0" l="0" r="0" t="0" /><a:stretch>'
              f'<a:fillRect /></a:stretch></pic:blipFill><pic:spPr><a:xfrm><a:off x="0" y="0" /><a:ext cx="{cx}" cy="{cy}" />'
              f'</a:xfrm><a:prstGeom prst="rect" /><a:ln /></pic:spPr></pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing>')
    return ('<w:p><w:pPr><w:keepNext w:val="1" /><w:spacing w:before="60" w:after="40" /><w:jc w:val="center" /></w:pPr>'
            f'<w:r><w:rPr />{dibujo}</w:r></w:p>'
            '<w:p><w:pPr><w:spacing w:after="200" /><w:jc w:val="center" /></w:pPr>'
            + run(texto_alt, cursiva=True, tam=18, color='475569') + '</w:p>')


def convertir(md, ancho, primero_tras_seccion):
    salida = []
    lineas = md.replace('\r\n', '\n').split('\n')
    i = 0
    titulo_puesto = False
    while i < len(lineas):
        l = lineas[i]
        if not l.strip():
            i += 1
            continue
        if l.startswith('```'):
            bloque = []
            i += 1
            while not lineas[i].startswith('```'):
                bloque.append(lineas[i])
                i += 1
            i += 1
            salida.append(bloque_codigo(bloque))
            continue
        if l.lstrip().startswith('|'):
            filas = []
            while i < len(lineas) and lineas[i].lstrip().startswith('|'):
                filas.append(renumerar_fuera_de_codigo(lineas[i]))
                i += 1
            salida.append(tabla(filas, ancho))
            continue
        m = re.match(r'^!\[([^\]]*)\]\(([^)]+)\)', l)
        if m:
            salida.append(imagen(m[1], CARPETA / m[2]))
            i += 1
            continue
        m = re.match(r'^(#{1,3}) (.*)$', l)
        if m:
            nivel = len(m[1])
            texto = renumerar_fuera_de_codigo(m[2])
            if nivel == 1:
                texto = re.sub(r'^(\d+)\.', lambda n: f'{int(n[1]) + 1}.', m[2])
            if nivel == 2:
                texto = re.sub(r'^(\d+\.\d+)\s', r'\1. ', texto)  # «2.1 Texto» → «2.1. Texto», como la v2
            salida.append(titulo(nivel, texto, salto=not (primero_tras_seccion and not titulo_puesto)))
            titulo_puesto = True
            i += 1
            continue
        if l.startswith('>'):
            bloque = []
            while i < len(lineas) and lineas[i].startswith('>'):
                bloque.append(renumerar_fuera_de_codigo(lineas[i].lstrip('>').strip()))
                i += 1
            salida.append(cita(bloque))
            continue
        m = re.match(r'^(\s*)- (.*)$', l)
        if m:
            salida.append(vineta(renumerar_fuera_de_codigo(m[2]), 1 if len(m[1]) >= 2 else 0))
            i += 1
            continue
        partes = [l]
        i += 1
        while i < len(lineas) and lineas[i].strip() and not re.match(r'^(#|\||```|!\[|>|\s*- )', lineas[i]):
            partes.append(lineas[i])
            i += 1
        salida.append(parrafo(runs(renumerar_fuera_de_codigo(' '.join(partes)))))
    return ''.join(salida)


# ---------------------------------------------------------------- montaje

def main(plantilla, salida):
    zin = zipfile.ZipFile(plantilla)
    doc = zin.read('word/document.xml').decode('utf-8')
    inicio = doc.index('<w:body>') + len('<w:body>')
    cabecera_doc = doc[:inicio]

    # Portada de la plantilla: primer párrafo (título + logo); se cambia solo el texto del título
    fin_portada = doc.index('</w:p>', inicio) + len('</w:p>')
    portada = re.sub(r'(<w:t xml:space="preserve">)[^<]*(</w:t>)', lambda m: m[1] + escape(TITULO) + m[2],
                     doc[inicio:fin_portada], count=1)

    indice = ('<w:p><w:pPr><w:pStyle w:val="Heading1" /><w:pageBreakBefore w:val="1" /></w:pPr>'
              '<w:r><w:t>Índice</w:t></w:r></w:p>'
              '<w:p><w:pPr><w:tabs><w:tab w:val="right" w:leader="none" w:pos="9026" /></w:tabs></w:pPr>'
              '<w:r><w:fldChar w:fldCharType="begin" /></w:r><w:r><w:instrText xml:space="preserve"> TOC \\h \\u \\z '
              '\\o "1-3" </w:instrText></w:r><w:r><w:fldChar w:fldCharType="separate" /></w:r>'
              '<w:r><w:t>Actualiza el índice en Word.</w:t></w:r><w:r><w:fldChar w:fldCharType="end" /></w:r></w:p>')

    cuerpo = [portada, indice]
    seccion_vertical_abierta = True
    primera = True
    for nombre in ARCHIVOS:
        md = (CARPETA / nombre).read_text(encoding='utf-8')
        if nombre in APAISADO:
            num = '<w:pgNumType w:start="1" />' if primera else ''
            cuerpo.append(f'<w:p><w:pPr>{SECT_VERTICAL.format(num=num)}</w:pPr></w:p>')
            primera = False
            cuerpo.append(convertir(md, ANCHO_APAISADO, True))
            cuerpo.append(f'<w:p><w:pPr>{SECT_APAISADO}</w:pPr></w:p>')
            seccion_vertical_abierta = False
            continue
        cuerpo.append(convertir(md, ANCHO_VERTICAL, not seccion_vertical_abierta))
        seccion_vertical_abierta = True
    num = '<w:pgNumType w:start="1" />' if primera else ''
    cuerpo.append(SECT_VERTICAL.format(num=num).replace('<w:type w:val="nextPage" />', ''))

    nuevo_doc = cabecera_doc + ''.join(cuerpo) + '</w:body></w:document>'

    # Relaciones: se conservan las de estructura (estilos, encabezado, pie…) y el logo de la portada
    rels = zin.read('word/_rels/document.xml.rels').decode('utf-8')
    conservar = [r for r in re.findall(r'<Relationship [^>]*/>', rels)
                 if not re.search(r'/(image|hyperlink)"', r) or 'Id="rId6"' in r]
    conservar += [f'<Relationship Id="{rid}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" '
                  f'Target="media/{nombre}"/>' for rid, _, nombre in imagenes]
    nuevas_rels = rels[:rels.index('<Relationship ')] + ''.join(conservar) + '</Relationships>'
    logo = re.search(r'Id="rId6"[^>]*Target="([^"]+)"', rels)[1]

    with zipfile.ZipFile(salida, 'w', zipfile.ZIP_DEFLATED) as zout:
        for item in zin.infolist():
            if item.filename.endswith('/'):
                continue
            if item.filename.startswith('word/media/') and item.filename != f'word/{logo}':
                continue
            if item.filename == 'word/document.xml':
                zout.writestr(item.filename, nuevo_doc)
            elif item.filename == 'word/_rels/document.xml.rels':
                zout.writestr(item.filename, nuevas_rels)
            else:
                zout.writestr(item, zin.read(item.filename))
        for _, ruta, nombre in imagenes:
            zout.write(ruta, f'word/media/{nombre}')
    print('ok', salida, len(imagenes), 'imágenes')


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
