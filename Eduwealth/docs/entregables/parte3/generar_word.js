// Genera EduWealth-Proyecto-III.docx a partir de los Markdown de esta carpeta.
// Uso (en una carpeta con «npm install docx»): node generar_word.js <esta carpeta> <salida.docx>
// Después, abrirlo en Word y actualizar el índice (clic derecho > Actualizar campos).
const fs = require('fs');
const path = require('path');
const {
  Document, Packer, Paragraph, TextRun, HeadingLevel, Table, TableRow, TableCell, WidthType,
  ShadingType, BorderStyle, AlignmentType, ImageRun, LevelFormat, Header, Footer, PageNumber,
  TableOfContents, PageBreak, TableLayoutType,
} = require('docx');

const [, , carpeta, salida] = process.argv;
const ARCHIVOS = ['1-casos-prueba.md', '2-cobertura.md', '3-calidad-depuracion.md',
  '4-auditoria-seguridad.md', '5-registro-ia.md'];

const FUENTE = 'Calibri';
const MONO = 'Consolas';
const ANCHO = 11906 - 2 * 1134; // A4 con márgenes de 2 cm
const AZUL = '1F3864';
const GRIS_CABECERA = 'D9E2F3';
const BORDE = { style: BorderStyle.SINGLE, size: 4, color: '8EA9DB' };
const BORDES = { top: BORDE, bottom: BORDE, left: BORDE, right: BORDE };

// ---------------------------------------------------------------- texto en línea
function runs(texto, base = {}) {
  const res = [];
  // **negrita**, `código`, *cursiva*
  const re = /(\*\*[^*]+\*\*|`[^`]+`|\*[^*\s][^*]*\*)/g;
  let ultimo = 0, m;
  const limpiar = (t) => t.replace(/\\\|/g, '|');
  while ((m = re.exec(texto)) !== null) {
    if (m.index > ultimo) res.push(new TextRun({ text: limpiar(texto.slice(ultimo, m.index)), ...base }));
    const t = m[0];
    if (t.startsWith('**')) res.push(...runs(t.slice(2, -2), { ...base, bold: true }));
    else if (t.startsWith('`')) res.push(new TextRun({ text: limpiar(t.slice(1, -1)), ...base, font: MONO, size: base.size ? base.size - 2 : 19, color: '833C0B' }));
    else res.push(new TextRun({ text: limpiar(t.slice(1, -1)), ...base, italics: true }));
    ultimo = m.index + t.length;
  }
  if (ultimo < texto.length) res.push(new TextRun({ text: limpiar(texto.slice(ultimo)), ...base }));
  return res;
}

// enlaces [texto](url) → texto
const sinEnlaces = (t) => t.replace(/\[([^\]]+)\]\([^)]+\)/g, '$1');

// ---------------------------------------------------------------- tablas
function celdasDe(linea) {
  const s = linea.trim().replace(/^\|/, '').replace(/\|$/, '');
  const celdas = [];
  let actual = '';
  for (let i = 0; i < s.length; i++) {
    if (s[i] === '\\' && s[i + 1] === '|') { actual += '\\|'; i++; continue; }
    if (s[i] === '|') { celdas.push(actual.trim()); actual = ''; continue; }
    actual += s[i];
  }
  celdas.push(actual.trim());
  return celdas;
}

function tabla(filas) {
  const cab = celdasDe(filas[0]);
  const cuerpo = filas.slice(2).map(celdasDe);
  const n = cab.length;
  // Ancho proporcional a la longitud del texto, con mínimo y máximo
  // Peso = longitud media del texto de la columna (las columnas largas no se comen a las demás)
  const suma = Array(n).fill(0);
  cuerpo.forEach((f) => f.forEach((c, i) => { suma[i] += Math.min(c.length, 120); }));
  const pesos = suma.map((s, i) => Math.max(Math.sqrt(s / Math.max(cuerpo.length, 1)) * 10, cab[i].length * 2.2, 28));
  const total = pesos.reduce((a, b) => a + b, 0);
  const anchos = pesos.map((p) => Math.floor((p / total) * ANCHO));
  anchos[n - 1] += ANCHO - anchos.reduce((a, b) => a + b, 0);
  const tam = n >= 6 ? 16 : 18; // 8 o 9 pt
  const fila = (celdas, cabecera) => new TableRow({
    tableHeader: cabecera,
    cantSplit: true,
    children: celdas.map((c, i) => new TableCell({
      width: { size: anchos[i], type: WidthType.DXA },
      borders: BORDES,
      shading: cabecera ? { type: ShadingType.CLEAR, color: 'auto', fill: GRIS_CABECERA } : undefined,
      margins: { top: 50, bottom: 50, left: 80, right: 80 },
      children: [new Paragraph({ spacing: { before: 0, after: 0 }, children: runs(sinEnlaces(c), { size: tam, bold: cabecera || undefined }) })],
    })),
  });
  return new Table({
    width: { size: ANCHO, type: WidthType.DXA },
    layout: TableLayoutType.FIXED,
    columnWidths: anchos,
    rows: [fila(cab, true), ...cuerpo.map((f) => fila(f, false))],
  });
}

// ---------------------------------------------------------------- bloques
function convertir(md, dir) {
  const out = [];
  const lineas = md.replace(/\r\n/g, '\n').split('\n');
  let i = 0;
  while (i < lineas.length) {
    const l = lineas[i];
    if (l.trim() === '') { i++; continue; }
    // código
    if (l.startsWith('```')) {
      const bloque = [];
      i++;
      while (i < lineas.length && !lineas[i].startsWith('```')) bloque.push(lineas[i++]);
      i++;
      bloque.forEach((b, k) => out.push(new Paragraph({
        shading: { type: ShadingType.CLEAR, color: 'auto', fill: 'F2F2F2' },
        spacing: { before: k === 0 ? 80 : 0, after: k === bloque.length - 1 ? 120 : 0 },
        indent: { left: 200 },
        children: [new TextRun({ text: b || ' ', font: MONO, size: 17 })],
      })));
      continue;
    }
    // tabla
    if (l.trim().startsWith('|')) {
      const filas = [];
      while (i < lineas.length && lineas[i].trim().startsWith('|')) filas.push(lineas[i++]);
      out.push(tabla(filas));
      out.push(new Paragraph({ spacing: { before: 0, after: 120 }, children: [] }));
      continue;
    }
    // imagen
    const img = l.match(/^!\[([^\]]*)\]\(([^)]+)\)/);
    if (img) {
      const ruta = path.join(dir, img[2]);
      const buf = fs.readFileSync(ruta);
      const w = buf.readUInt32BE(16), h = buf.readUInt32BE(20); // cabecera PNG
      const anchoPx = 620;
      out.push(new Paragraph({
        alignment: AlignmentType.CENTER, spacing: { before: 120, after: 40 },
        children: [new ImageRun({ type: 'png', data: buf, transformation: { width: anchoPx, height: Math.round(h * anchoPx / w) },
          altText: { title: img[1], description: img[1], name: img[1] } })],
      }));
      out.push(new Paragraph({ alignment: AlignmentType.CENTER, spacing: { after: 200 },
        children: [new TextRun({ text: img[1], italics: true, size: 18, color: '595959' })] }));
      i++;
      continue;
    }
    // títulos
    const h = l.match(/^(#{1,3}) (.*)$/);
    if (h) {
      const nivel = [HeadingLevel.HEADING_1, HeadingLevel.HEADING_2, HeadingLevel.HEADING_3][h[1].length - 1];
      out.push(new Paragraph({ heading: nivel, pageBreakBefore: h[1].length === 1, children: runs(h[2]) }));
      i++;
      continue;
    }
    // cita
    if (l.startsWith('>')) {
      while (i < lineas.length && lineas[i].startsWith('>')) {
        const t = lineas[i].replace(/^>\s?/, '');
        const item = t.match(/^- (.*)$/);
        out.push(new Paragraph({
          indent: { left: 400 }, spacing: { after: 40 },
          border: { left: { style: BorderStyle.SINGLE, size: 12, color: '8EA9DB', space: 8 } },
          children: runs((item ? '• ' : '') + (item ? item[1] : t), { italics: true, size: 20 }),
        }));
        i++;
      }
      out.push(new Paragraph({ spacing: { after: 80 }, children: [] }));
      continue;
    }
    // lista
    const li = l.match(/^(\s*)- (.*)$/);
    if (li) {
      out.push(new Paragraph({ numbering: { reference: 'vinetas', level: li[1].length >= 2 ? 1 : 0 },
        spacing: { after: 60 }, children: runs(sinEnlaces(li[2])) }));
      i++;
      continue;
    }
    // párrafo (une líneas seguidas)
    const partes = [l];
    i++;
    while (i < lineas.length && lineas[i].trim() !== '' && !/^(#|\||```|!\[|>|\s*- )/.test(lineas[i])) partes.push(lineas[i++]);
    out.push(new Paragraph({ spacing: { after: 120 }, children: runs(sinEnlaces(partes.join(' '))) }));
  }
  return out;
}

// ---------------------------------------------------------------- portada
const portada = [
  new Paragraph({ spacing: { before: 2600, after: 200 }, alignment: AlignmentType.CENTER,
    children: [new TextRun({ text: 'EduWealth', bold: true, size: 64, color: AZUL, font: FUENTE })] }),
  new Paragraph({ alignment: AlignmentType.CENTER, spacing: { after: 120 },
    children: [new TextRun({ text: 'Proyecto Integral III', size: 36, font: FUENTE })] }),
  new Paragraph({ alignment: AlignmentType.CENTER, spacing: { after: 800 },
    children: [new TextRun({ text: 'Pruebas y detección de errores', italics: true, size: 32, font: FUENTE })] }),
  new Paragraph({ alignment: AlignmentType.CENTER, spacing: { after: 80 },
    children: [new TextRun({ text: 'Ángel Muñoz López', size: 26 })] }),
  new Paragraph({ alignment: AlignmentType.CENTER, spacing: { after: 80 },
    children: [new TextRun({ text: 'DAIA · Curso 2026/27', size: 24 })] }),
  new Paragraph({ alignment: AlignmentType.CENTER, spacing: { after: 600 },
    children: [new TextRun({ text: 'Diciembre de 2026', size: 24 })] }),
  new Paragraph({ alignment: AlignmentType.LEFT, spacing: { before: 400, after: 80 },
    children: [new TextRun({ text: 'Contenido de la entrega (apartados 2 a 6 del enunciado)', bold: true, size: 22 })] }),
  ...[
    ['1. Estrategia y casos de prueba', 'Bloques 1 y 2: casos, JUnit 5, Mockito y prueba de integración'],
    ['2. Informe de cobertura', 'Bloque 2C: JaCoCo e interpretación'],
    ['3. Informe de calidad y depuración', 'Bloque 3: error controlado, mutaciones y SpotBugs'],
    ['4. Informe de auditoría de seguridad', 'Bloque 4: aspectos revisados, hallazgos y falsos positivos'],
    ['5. Registro de uso de IA', 'Intervenciones relevantes de esta entrega'],
  ].map(([a, b]) => new Paragraph({ numbering: { reference: 'vinetas', level: 0 }, spacing: { after: 40 },
    children: [new TextRun({ text: a, bold: true, size: 21 }), new TextRun({ text: ' — ' + b, size: 21 })] })),
  new Paragraph({ spacing: { before: 300 }, children: [new TextRun({ text:
    'El código, las pruebas y estos informes en Markdown están en el repositorio: Eduwealth/docs/entregables/parte3/. '
    + 'Los identificadores de commit permiten comprobar cada cambio en el historial de Git.', size: 20, color: '595959' })] }),
];

const indice = [
  new Paragraph({ pageBreakBefore: true, spacing: { after: 200 }, children: [new TextRun({ text: 'Índice', bold: true, size: 32, color: AZUL })] }),
  new TableOfContents('Índice', { hyperlink: true, headingStyleRange: '1-2' }),
];

const cuerpo = ARCHIVOS.flatMap((f) => convertir(fs.readFileSync(path.join(carpeta, f), 'utf8'), carpeta));

const doc = new Document({
  creator: 'Ángel Muñoz López',
  title: 'EduWealth · Proyecto Integral III: pruebas y detección de errores',
  features: { updateFields: true },
  styles: {
    default: { document: { run: { font: FUENTE, size: 21 }, paragraph: { spacing: { line: 264 } } } },
    paragraphStyles: [
      { id: 'Heading1', name: 'Heading 1', basedOn: 'Normal', next: 'Normal', quickFormat: true,
        run: { font: FUENTE, size: 32, bold: true, color: AZUL },
        paragraph: { spacing: { before: 0, after: 200 }, keepNext: true, outlineLevel: 0 } },
      { id: 'Heading2', name: 'Heading 2', basedOn: 'Normal', next: 'Normal', quickFormat: true,
        run: { font: FUENTE, size: 26, bold: true, color: AZUL },
        paragraph: { spacing: { before: 280, after: 120 }, keepNext: true, outlineLevel: 1 } },
      { id: 'Heading3', name: 'Heading 3', basedOn: 'Normal', next: 'Normal', quickFormat: true,
        run: { font: FUENTE, size: 22, bold: true, color: '2F5496' },
        paragraph: { spacing: { before: 200, after: 80 }, keepNext: true, outlineLevel: 2 } },
    ],
  },
  numbering: { config: [{ reference: 'vinetas', levels: [
    { level: 0, format: LevelFormat.BULLET, text: '•', alignment: AlignmentType.LEFT, style: { paragraph: { indent: { left: 360, hanging: 260 } } } },
    { level: 1, format: LevelFormat.BULLET, text: '◦', alignment: AlignmentType.LEFT, style: { paragraph: { indent: { left: 720, hanging: 260 } } } },
  ] }] },
  sections: [{
    properties: { page: { margin: { top: 1134, bottom: 1134, left: 1134, right: 1134 } }, titlePage: true },
    headers: { default: new Header({ children: [new Paragraph({ alignment: AlignmentType.RIGHT,
      children: [new TextRun({ text: 'EduWealth · Proyecto Integral III: pruebas y detección de errores', size: 16, color: '808080' })] })] }) },
    footers: { default: new Footer({ children: [new Paragraph({ alignment: AlignmentType.CENTER,
      children: [new TextRun({ children: [PageNumber.CURRENT], size: 18, color: '808080' })] })] }) },
    children: [...portada, ...indice, ...cuerpo],
  }],
});

Packer.toBuffer(doc).then((b) => { fs.writeFileSync(salida, b); console.log('ok', salida, b.length); });
