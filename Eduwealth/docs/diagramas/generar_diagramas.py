"""Genera los diagramas de la v2 (SVG) a partir del script SQL y del código Java, sin dependencias.

Las tablas, columnas, claves, atributos, métodos y dependencias se leen de los archivos reales; aquí
solo se decide la posición y el estilo. Si falta o sobra algo, el programa se detiene con un error.

Uso (desde la carpeta que contiene pom.xml):  python docs/diagramas/generar_diagramas.py
"""
import re
from html import escape
from pathlib import Path

RAIZ = Path(__file__).resolve().parents[2]
JAVA = RAIZ / "src/main/java/com/eduwealth"
SALIDA = {"er": RAIZ / "docs/modelo-datos", "uml": RAIZ / "docs/arquitectura-clases", "cu": RAIZ / "docs/diagramas"}
FILA, CABECERA, FUENTE = 20, 30, 13

AZUL, CLARO, TEXTO, LINEA = "#0f172a", "#f8fafc", "#1e293b", "#475569"
COLORES = {"control": "#2563eb", "servicio": "#0f766e", "dao": "#7c3aed", "jdbc": "#6d28d9", "modelo": AZUL,
           "util": "#b45309", "enum": "#64748b", "nueva": "#15803d"}


def leer(ruta):
    return ruta.read_text(encoding="utf-8")


# ----------------------------------------------------------------------------------------- dibujo

class Lienzo:
    def __init__(self, ancho, alto, titulo):
        self.ancho, self.alto, self.titulo, self.partes, self.cajas = ancho, alto, titulo, [], {}
        self.partes.append(f'<rect width="{ancho}" height="{alto}" fill="#ffffff"/>')
        self.texto(ancho / 2, 32, titulo, 20, "bold", "middle", AZUL)

    def texto(self, x, y, t, tam=FUENTE, peso="normal", ancla="start", color=TEXTO, estilo="normal"):
        self.partes.append(f'<text x="{x}" y="{y}" font-size="{tam}" font-weight="{peso}" font-style="{estilo}" '
                           f'text-anchor="{ancla}" fill="{color}">{escape(t)}</text>')

    def caja(self, nombre, x, y, ancho, secciones, color, estereotipo=None, abstracta=False):
        """Caja con cabecera y secciones de filas (texto o (izquierda, derecha, negrita))."""
        cab = CABECERA + (14 if estereotipo else 0)
        alto = cab + sum(max(len(s), 0) * FILA + 8 for s in secciones)
        self.partes.append(f'<rect x="{x}" y="{y}" width="{ancho}" height="{alto}" rx="4" fill="{CLARO}" stroke="{color}" stroke-width="1.5"/>')
        self.partes.append(f'<path d="M{x} {y + cab} V{y + 4} Q{x} {y} {x + 4} {y} H{x + ancho - 4} Q{x + ancho} {y} {x + ancho} {y + 4} V{y + cab} Z" fill="{color}"/>')
        if estereotipo:
            self.texto(x + ancho / 2, y + 15, f"«{estereotipo}»", 11, "normal", "middle", "#ffffff")
        self.texto(x + ancho / 2, y + cab - 9, nombre, 14, "bold", "middle", "#ffffff", "italic" if abstracta else "normal")
        yy = y + cab
        for i, s in enumerate(secciones):
            if i:
                self.partes.append(f'<line x1="{x}" y1="{yy}" x2="{x + ancho}" y2="{yy}" stroke="{color}"/>')
            for j, f in enumerate(s):
                base = yy + 4 + j * FILA + 14
                izq, der, negrita = f if isinstance(f, tuple) else (f, "", False)
                assert len(izq) * 6.2 + len(der) * 6.2 + 18 <= ancho, (nombre, izq, der)
                self.texto(x + 9, base, izq, FUENTE, "bold" if negrita else "normal")
                if der:
                    self.texto(x + ancho - 9, base, der, 11, "normal", "end", LINEA)
            yy += len(s) * FILA + 8
        self.cajas[nombre] = (x, y, ancho, alto)
        return alto

    def borde(self, nombre, lado, pos):
        """Punto del borde de una caja; pos es la coordenada absoluta a lo largo de ese lado."""
        x, y, w, h = self.cajas[nombre]
        p = {"i": (x, pos), "d": (x + w, pos), "a": (pos, y), "b": (pos, y + h)}[lado]
        dentro = y <= pos <= y + h if lado in "id" else x <= pos <= x + w
        assert dentro, f"{nombre}: el punto {pos} queda fuera del lado {lado}"
        return p

    def linea(self, puntos, guion=False, color=LINEA, punta=None):
        d = "M" + " L".join(f"{a} {b}" for a, b in puntos)
        extra = ' stroke-dasharray="6 4"' if guion else ""
        fin = f' marker-end="url(#{punta})"' if punta else ""
        self.partes.append(f'<path d="{d}" fill="none" stroke="{color}" stroke-width="1.5"{extra}{fin}/>')

    def uno(self, p, lado):
        (x, y), s = p, {"i": -1, "d": 1, "a": -1, "b": 1}[lado]
        for k in (8, 13):
            a = [(x + s * k, y - 7), (x + s * k, y + 7)] if lado in "id" else [(x - 7, y + s * k), (x + 7, y + s * k)]
            self.linea(a)

    def muchos(self, p, lado):
        (x, y), s = p, {"i": -1, "d": 1, "a": -1, "b": 1}[lado]
        for k in (-8, 8):
            self.linea([(x + s * 14, y), (x, y + k)] if lado in "id" else [(x, y + s * 14), (x + k, y)])
        cx, cy = (x + s * 19, y) if lado in "id" else (x, y + s * 19)
        self.partes.append(f'<circle cx="{cx}" cy="{cy}" r="5" fill="#fff" stroke="{LINEA}" stroke-width="1.5"/>')

    def guardar(self, ruta):
        defs = ('<defs>'
                f'<marker id="abierta" markerWidth="12" markerHeight="10" refX="10" refY="5" orient="auto"><path d="M1 1 L10 5 L1 9" fill="none" stroke="{LINEA}" stroke-width="1.5"/></marker>'
                f'<marker id="herencia" markerWidth="16" markerHeight="14" refX="14" refY="7" orient="auto"><path d="M1 1 L14 7 L1 13 Z" fill="#fff" stroke="{LINEA}" stroke-width="1.3"/></marker>'
                '</defs>')
        ruta.parent.mkdir(parents=True, exist_ok=True)
        ruta.write_text(f'<svg xmlns="http://www.w3.org/2000/svg" width="{self.ancho}" height="{self.alto}" '
                        f'viewBox="0 0 {self.ancho} {self.alto}" font-family="Segoe UI, Arial, sans-serif">'
                        + defs + "\n".join(self.partes) + "</svg>\n", encoding="utf-8", newline="\n")
        print(f"{ruta.relative_to(RAIZ)}  {self.ancho}x{self.alto}")


# ----------------------------------------------------------------------------------------- entidad-relación

def tablas_sql():
    sql = leer(RAIZ / "docs/modelo-datos/script-base-datos.sql")
    tablas = {}
    for nombre, cuerpo in re.findall(r"CREATE TABLE (\w+) \((.*?)\n\) ENGINE", sql, re.S):
        fks = dict(re.findall(r"FOREIGN KEY \((\w+)\) REFERENCES (\w+)", cuerpo))
        unicas = [g.replace(" ", "").split(",") for g in re.findall(r"UNIQUE \(([^)]*)\)", cuerpo)]
        columnas = []
        for linea in cuerpo.splitlines():
            m = re.match(r"\s+(\w+) (INT|VARCHAR\(\d+\)|DECIMAL\([\d,]+\)|DATETIME|DATE|TEXT|BOOLEAN|CHAR\(1\)|ENUM|SET)(.*)", linea)
            if not m or m[1] in ("CONSTRAINT", "FOREIGN", "INDEX"):
                continue
            col, tipo, resto = m.groups()
            marca = "PK" if "PRIMARY KEY" in resto else "FK" if col in fks else "U" if "UNIQUE" in resto else ""
            columnas.append((col, tipo, marca))
        assert columnas[0][2] == "PK" and len(fks) == sum(c[2] == "FK" for c in columnas), nombre
        tablas[nombre] = (columnas, fks, unicas)
    return tablas


def diagrama_er():
    tablas = tablas_sql()
    pos = {"divisas": (40, 70), "activos": (40, 400), "brokers": (40, 690),
           "usuarios": (460, 70), "operaciones_simuladas": (460, 400), "posiciones_cartera": (460, 700),
           "progresos_lecciones": (900, 70), "presupuestos": (900, 320), "gastos": (900, 570),
           "lecciones": (1320, 70), "preguntas": (1320, 260), "categorias_gastos": (1320, 590)}
    assert set(pos) == set(tablas) and len(pos) == 12, set(pos) ^ set(tablas)
    l = Lienzo(1640, 1010, "Modelo entidad-relación de EduWealth (v2) · 12 tablas")
    for t, (x, y) in pos.items():
        cols = [((f"{m}  " if m in ("PK", "FK") else "") + c, tipo + (" · único" if m == "U" else ""), m == "PK")
                for c, tipo, m in tablas[t][0]]
        l.caja(t, x, y, 280, [cols[:1], cols[1:]], COLORES["modelo"] if t != "preguntas" else COLORES["nueva"])

    # (tabla «uno», lado, punto) → (tabla «muchos», lado, punto), pasando por los canales indicados
    rel = [("divisas", "d", 130, "usuarios", "i", 130, []), ("divisas", "b", 180, "activos", "a", 180, []),
           ("activos", "d", 470, "operaciones_simuladas", "i", 470, []),
           ("activos", "d", 560, "posiciones_cartera", "i", 760, [390]),
           ("usuarios", "b", 600, "operaciones_simuladas", "a", 600, []),
           ("usuarios", "d", 120, "progresos_lecciones", "i", 120, []),
           ("usuarios", "d", 170, "presupuestos", "i", 400, [850]),
           ("usuarios", "d", 215, "gastos", "i", 650, [815]),
           ("usuarios", "d", 260, "posiciones_cartera", "d", 770, [780]),
           ("lecciones", "i", 120, "progresos_lecciones", "d", 120, []),
           ("lecciones", "b", 1460, "preguntas", "a", 1460, []),
           ("categorias_gastos", "i", 625, "presupuestos", "d", 400, [1250]),
           ("categorias_gastos", "i", 660, "gastos", "d", 660, [])]
    dibujadas = sorted((r[3], r[0]) for r in rel)
    reales = sorted((t, d) for t, (_, fks, _) in tablas.items() for d in fks.values())
    assert dibujadas == reales, set(dibujadas) ^ set(reales)
    for a, la, pa, b, lb, pb, canal in rel:
        p, q = l.borde(a, la, pa), l.borde(b, lb, pb)
        medio = [(canal[0], p[1]), (canal[0], q[1])] if canal else []
        l.linea([p] + medio + [q])
        l.uno(p, la)
        l.muchos(q, lb)
    unicas = [f"{t} ({', '.join(u)})" for t, (_, _, us) in tablas.items() for u in us]
    l.texto(40, 965, "Únicas compuestas: " + "  ·  ".join(unicas), 12)
    l.texto(40, 990, "PK: clave primaria · FK: clave ajena · doble barra: uno · pata de gallo con círculo: cero o muchos. "
                     "En verde, la tabla nueva respecto a la v1.0 (C-01).", 12, color=LINEA)
    l.guardar(SALIDA["er"] / "esquema-er.svg")


# ----------------------------------------------------------------------------------------- clases

def clase(paquete, nombre):
    return leer(JAVA / paquete / f"{nombre}.java")


def atributos(paquete, nombre):
    return re.findall(r"^    private (?:final )?([A-Z\w<>, ]+?) (\w+)(?: =[^;]*)?;", clase(paquete, nombre), re.M)


def partir(args):
    partes, nivel, actual = [], 0, ""
    for c in args:
        nivel += (c == "<") - (c == ">")
        if c == "," and nivel == 0:
            partes.append(actual)
            actual = ""
        else:
            actual += c
    return [p.strip() for p in partes + [actual] if p.strip()]


def metodos(paquete, nombre, visibilidad="public", max_args=4):
    fuente = clase(paquete, nombre)
    res = []
    for tipo, met, args in re.findall(rf"^    {visibilidad} (?:static )?(?:<T> )?([\w<>, \[\]]+?) (\w+)\(([^)]*)\)", fuente, re.M):
        if re.match(r"(get|set|is)[A-Z]", met) or met in ("toString", "equals", "hashCode"):
            continue
        nombres = [a.split()[-1] for a in partir(re.sub(r"\s+", " ", args))]
        if len(nombres) > max_args:
            nombres = nombres[:max_args - 1] + ["…"]
        res.append(f"+{met}({', '.join(nombres)}): {tipo}".replace(": void", ""))
    return list(dict.fromkeys(res))


def diagrama_modelo():
    entidades = {"Divisa": (40, 70), "Activo": (40, 330), "Broker": (40, 640),
                 "Usuario": (450, 70), "OperacionSimulada": (450, 400), "PosicionCartera": (450, 680),
                 "ProgresoLeccion": (960, 70), "Presupuesto": (960, 330), "Gasto": (960, 590),
                 "Leccion": (1380, 70), "Pregunta": (1380, 260), "CategoriaGasto": (1380, 590)}
    enums = {"Rol": (40, 960), "TipoActivo": (290, 960), "TipoOperacion": (540, 960), "Nivel": (790, 960), "EstadoPresupuesto": (1040, 960)}
    archivos = {p.stem for p in (JAVA / "model").glob("*.java")} - {"package-info", "ResumenCategoria"}
    assert archivos == set(entidades) | set(enums), archivos ^ (set(entidades) | set(enums))
    l = Lienzo(1710, 1150, "Diagrama de clases · Capa de modelo (com.eduwealth.model)")
    for n, (x, y) in entidades.items():
        l.caja(n, x, y, 360 if x == 450 else 290, [[f"-{a}: {t}" for t, a in atributos("model", n)], metodos("model", n)][:2 if metodos("model", n) else 1],
               COLORES["nueva"] if n == "Pregunta" else COLORES["modelo"])
    for n, (x, y) in enums.items():
        cuerpo = re.search(r"enum \w+ \{(.*?)(;|\n\})", clase("model", n), re.S)[1]
        l.caja(n, x, y, 220, [re.findall(r"^    ([A-Z_]+)\b", cuerpo, re.M)], COLORES["enum"], "enum")
    rel = [("Divisa", "d", 130, "Usuario", "i", 130, []), ("Divisa", "b", 180, "Activo", "a", 180, []),
           ("Activo", "d", 470, "OperacionSimulada", "i", 470, []), ("Activo", "d", 500, "PosicionCartera", "i", 740, [390]),
           ("Usuario", "b", 600, "OperacionSimulada", "a", 600, []), ("Usuario", "d", 120, "ProgresoLeccion", "i", 120, []),
           ("Usuario", "d", 170, "Presupuesto", "i", 400, [920]), ("Usuario", "d", 215, "Gasto", "i", 660, [885]),
           ("Usuario", "d", 260, "PosicionCartera", "d", 740, [850]), ("Leccion", "i", 120, "ProgresoLeccion", "d", 120, []),
           ("Leccion", "b", 1525, "Pregunta", "a", 1525, []), ("CategoriaGasto", "i", 625, "Presupuesto", "d", 400, [1310]),
           ("CategoriaGasto", "i", 660, "Gasto", "d", 660, [])]
    for a, la, pa, b, lb, pb, canal in rel:
        p, q = l.borde(a, la, pa), l.borde(b, lb, pb)
        l.linea([p] + ([(canal[0], p[1]), (canal[0], q[1])] if canal else []) + [q])
        desp = {"i": (-14, -6, "end"), "d": (8, -6, "start"), "a": (8, -8, "start"), "b": (8, 18, "start")}
        for punto, lado, card in ((p, la, "1"), (q, lb, "*")):
            dx, dy, anc = desp[lado]
            l.texto(punto[0] + dx, punto[1] + dy, card, 14, "bold", anc, LINEA)
    l.texto(40, 1125, "Las asociaciones se guardan como identificadores (idUsuario, idActivo…), no como referencias a objetos. "
                      "Importes, precios y cantidades: BigDecimal (C-11). Se omiten constructores, get y set.", 12, color=LINEA)
    l.guardar(SALIDA["uml"] / "uml-modelo.svg")


SERVICIOS = [("AutenticacionService", ["LoginController", "RegistroController"]), ("PanelService", ["InicioController"]),
             ("SimuladorService", ["SimuladorController"]), ("PresupuestoService", ["PresupuestosController", "DialogoLimites"]),
             ("EducacionService", ["EducacionController", "LeccionController"]), ("BrokerService", ["BrokersController"]),
             ("PerfilService", ["ConfiguracionController"]), ("AdminService", ["AdminController"]),
             ("MercadoService", ["MainController"]), ("DivisaService", [])]


def diagrama_servicios():
    reales = {p.stem for p in (JAVA / "service").glob("*Service.java")}
    assert reales == {s for s, _ in SERVICIOS}, reales ^ {s for s, _ in SERVICIOS}
    fabrica = dict((m, s) for s, m in re.findall(r"public static (\w+Service) (\w+)\(\)", clase("service", "FabricaServicios")))
    controles = {p.stem for p in (JAVA / "controller").glob("*.java")} - {"package-info", "Seccion", "Vistas", "ProximamenteController"}
    assert controles == {c for _, cs in SERVICIOS for c in cs}, controles ^ {c for _, cs in SERVICIOS for c in cs}
    for s, cs in SERVICIOS:  # cada flecha dibujada existe en el código
        for c in cs:
            usa = {fabrica[m] for m in re.findall(r"FabricaServicios\.(\w+)\(\)", clase("controller", c))}
            assert s in usa or re.search(rf"\b{s} \w+", clase("controller", c)), (c, s, usa)

    ancho, hueco, x0 = 470, 25, 30
    l = Lienzo(x0 * 2 + 5 * ancho + 4 * hueco, 10, "Diagrama de clases · Controladores y servicios")
    y = 60
    for fila in (SERVICIOS[:5], SERVICIOS[5:]):
        maximo = 0
        for i, (s, cs) in enumerate(fila):
            x = x0 + i * (ancho + hueco)
            for k, c in enumerate(cs):
                w = (ancho - 15) // 2 if len(cs) == 2 else ancho - 100
                l.caja(c, x + k * (w + 15) + (0 if len(cs) == 2 else 50), y, w, [], COLORES["control"])
            deps = [f"-{a}: {t}" for t, a in atributos("service", s) if re.search(r"DAO|Service|Transacciones", t)]
            h = l.caja(s, x, y + 80, ancho, [deps or ["(sin dependencias)"], metodos("service", s)], COLORES["servicio"])
            maximo = max(maximo, h)
            for c in cs:
                cx, cy, cw, ch = l.cajas[c]
                l.linea([(cx + cw / 2, cy + ch), (cx + cw / 2, y + 79)], True, punta="abierta")
        y += 80 + maximo + 50
    l.texto(x0, y - 5, "Flecha discontinua: «usa» (servicio principal de la pantalla). Además: Main, Registro, Presupuestos, Educacion, Brokers, "
                       "Configuracion y Admin consultan otros servicios (divisas, educación) a través de FabricaServicios.", 12, color=LINEA)
    l.texto(x0, y + 15, "Los servicios reciben sus DAO por constructor y no dependen de JavaFX. Validaciones y ReglaNumero (R2) los usan Autenticacion, Perfil, "
                        "Simulador, Presupuesto y Admin; Vistas (R3), los controladores.", 12, color=LINEA)
    l.alto = y + 35
    l.partes[0] = f'<rect width="{l.ancho}" height="{l.alto}" fill="#ffffff"/>'
    l.guardar(SALIDA["uml"] / "uml-servicios.svg")


def diagrama_dao():
    daos = sorted(p.stem for p in (JAVA / "dao").glob("*DAO.java"))
    assert len(daos) == 12
    for d in daos:
        assert re.search(rf"class {d}Jdbc extends BaseDAOJdbc implements {d}\b", clase("dao/jdbc", d + "Jdbc")), d
    l = Lienzo(1560, 1010, "Diagrama de clases · Acceso a datos (com.eduwealth.dao y dao.jdbc)")
    y = 70
    for d in daos:
        l.caja(d, 40, y, 250, [], COLORES["dao"], "interface")
        l.caja(d + "Jdbc", 420, y, 280, [], COLORES["jdbc"])
        l.linea([(420, y + 22), (291, y + 22)], True, punta="herencia")
        l.linea([(700, y + 22), (760, y + 22)])
        y += 62
    base = metodos("dao/jdbc", "BaseDAOJdbc", "protected", 6)
    h = l.caja("BaseDAOJdbc", 850, 280, 660, [["-conConexion(mensajeError, trabajo): T", "-enTransaccion(tx, mensajeError, trabajo): T"],
                                              [m.replace("+", "#") for m in base]], COLORES["jdbc"], "abstract", True)
    l.linea([(760, 92), (760, y - 40)])
    l.linea([(760, 360), (849, 360)], punta="herencia")
    l.caja("ConexionBD", 850, 620, 300, [metodos("util", "ConexionBD")], COLORES["util"])
    l.caja("PoolConexiones", 1230, 620, 280, [["~obtener(): Connection", "~cerrarLibres()"]], COLORES["util"])
    for m in ("Connection obtener()", "void cerrarLibres()"):
        assert m in clase("util", "PoolConexiones")
    l.linea([(1000, 280 + h), (1000, 619)], True, punta="abierta")
    l.linea([(1150, 660), (1229, 660)], True, punta="abierta")
    l.caja("GestorTransacciones", 850, 70, 290, [["+iniciar(): Transaccion"]], COLORES["dao"], "interface")
    l.caja("Transaccion", 1230, 70, 280, [["+confirmar()", "+close()"]], COLORES["dao"], "interface")
    l.linea([(1140, 115), (1229, 115)], True, punta="abierta")
    l.caja("GestorTransaccionesJdbc", 850, 195, 290, [], COLORES["jdbc"])
    l.caja("TransaccionJdbc", 1230, 195, 280, [], COLORES["jdbc"])
    l.linea([(995, 195), (995, 143)], True, punta="herencia")
    l.linea([(1370, 195), (1370, 163)], True, punta="herencia")
    l.linea([(1140, 210), (1229, 210)], True, punta="abierta")
    l.caja("DataAccessException", 850, 790, 300, [], COLORES["util"], "exception")
    l.caja("RegistroDuplicadoException", 1230, 790, 280, [], COLORES["util"], "exception")
    l.linea([(1230, 812), (1151, 812)], punta="herencia")
    assert "extends DataAccessException" in clase("dao", "RegistroDuplicadoException")
    l.texto(40, 845, "Triángulo con línea discontinua: implementa · triángulo con línea continua: hereda · flecha discontinua: usa.", 12, color=LINEA)
    l.texto(40, 865, "Los servicios solo conocen las interfaces (6.11.2). BaseDAOJdbc procede de la refactorización R1 y PoolConexiones de la optimización O1.", 12, color=LINEA)
    l.texto(40, 885, "GestorTransaccionesJdbc también obtiene su conexión de ConexionBD.", 12, color=LINEA)
    l.alto = 905
    l.partes[0] = f'<rect width="{l.ancho}" height="{l.alto}" fill="#ffffff"/>'
    l.guardar(SALIDA["uml"] / "uml-dao.svg")


# ----------------------------------------------------------------------------------------- casos de uso y arquitectura

def actor(l, x, y, nombre):
    l.partes.append(f'<g stroke="{AZUL}" stroke-width="2" fill="none"><circle cx="{x}" cy="{y}" r="14" fill="#dbeafe"/>'
                    f'<path d="M{x} {y + 14} V{y + 56} M{x - 24} {y + 28} H{x + 24} M{x} {y + 56} L{x - 20} {y + 86} M{x} {y + 56} L{x + 20} {y + 86}"/></g>')
    l.texto(x, y + 106, nombre, 14, "bold", "middle")


def diagrama_casos():
    grupos = [("Usuarios y perfil", ["CU-01: Registrar usuario", "CU-02: Autenticar usuario"]),
              ("Simulador de inversiones", ["CU-03: Consultar catálogo de activos", "CU-04: Ejecutar orden de compra simulada",
                                            "CU-05: Ejecutar orden de venta simulada", "CU-06: Consultar estado de cartera y P&L",
                                            "CU-07: Consultar historial de operaciones", "CU-13: Reiniciar simulador"]),
              ("Educación y brokers", ["CU-08: Realizar lección y test", "CU-09: Consultar directorio y redirigir a broker"]),
              ("Presupuestos y gastos", ["CU-10: Definir presupuesto mensual", "CU-11: Registrar gasto y evaluar umbral"]),
              ("Administración", ["CU-12: Administrar contenidos y divisas"])]
    doc = leer(RAIZ / "docs/casos-uso.md")
    ids = [c[:5] for _, cs in grupos for c in cs]
    assert len(set(ids)) == 13 and all(i in doc for i in ids) and set(re.findall(r"CU-\d\d", doc)) == set(ids)
    l = Lienzo(1200, 1110, "Diagrama de casos de uso (v2)")
    l.partes.append(f'<rect x="330" y="60" width="540" height="950" rx="8" fill="#f8fafc" stroke="{AZUL}" stroke-width="1.5"/>')
    l.texto(600, 86, "EduWealth", 16, "bold", "middle", AZUL)
    y = 120
    for g, cs in grupos:
        l.texto(600, y, g, 14, "bold", "middle", LINEA)
        y += 34
        for c in cs:
            nuevo = c.startswith("CU-13")
            if c.startswith("CU-12"):
                l.linea([(1040, 890), (600 + 200, y)])
            else:
                l.linea([(160, 490), (600 - 200, y)])
            l.partes.append(f'<ellipse cx="600" cy="{y}" rx="200" ry="21" fill="{"#dcfce7" if nuevo else "#dbeafe"}" stroke="{COLORES["nueva"] if nuevo else COLORES["control"]}" stroke-width="1.5"/>')
            l.texto(600, y + 5, c, 13, "normal", "middle")
            y += 52
        y += 12
    actor(l, 125, 450, "Usuario")
    actor(l, 1075, 840, "Administrador")
    l.texto(1075, 966, "(rol ADMIN: además,", 12, "normal", "middle", LINEA)
    l.texto(1075, 983, "todo lo del Usuario)", 12, "normal", "middle", LINEA)
    l.linea([(1075, 995), (1075, 1045), (125, 1045), (125, 575)], punta="herencia")
    l.texto(40, 1085, "En verde, el caso de uso nuevo respecto a la v1.0 (C-14). El triángulo indica que el Administrador es un tipo de Usuario.", 12, color=LINEA)
    l.guardar(SALIDA["cu"] / "casos-uso.svg")


def diagrama_arquitectura():
    l = Lienzo(1200, 725, "Arquitectura en 3 capas de EduWealth (v2)")
    capas = [("CAPA DE PRESENTACIÓN", "com.eduwealth.controller · FXML · CSS", ["Vistas FXML y una hoja de estilos", "Controladores JavaFX (uno por pantalla)", "Vistas: mensajes, errores y diálogos comunes"], COLORES["control"]),
             ("CAPA DE LÓGICA DE NEGOCIO", "com.eduwealth.service · com.eduwealth.model", ["10 servicios: reglas RN-01 a RN-08", "FabricaServicios: inyección manual de dependencias", "Validaciones comunes y ValidacionException"], COLORES["servicio"]),
             ("CAPA DE ACCESO A DATOS", "com.eduwealth.dao · com.eduwealth.dao.jdbc", ["12 interfaces DAO y su implementación JDBC", "BaseDAOJdbc · Transaccion y GestorTransacciones", "ConexionBD con PoolConexiones"], COLORES["dao"])]
    y = 70
    for n, (t, p, filas, color) in enumerate(capas):
        l.partes.append(f'<rect x="60" y="{y}" width="800" height="130" rx="8" fill="{color}"/>')
        l.texto(460, y + 28, t, 17, "bold", "middle", "#fff")
        l.texto(460, y + 48, p, 12, "normal", "middle", "#e2e8f0")
        for k, f in enumerate(filas):
            l.texto(460, y + 72 + k * 20, f, 13, "normal", "middle", "#fff")
        if n < 2:
            l.linea([(460, y + 130), (460, y + 169)], punta="abierta")
            l.texto(475, y + 155, ["llama a los servicios; recibe objetos o ValidacionException", "llama a interfaces DAO; recibe entidades o DataAccessException"][n], 12, color=LINEA)
        y += 170
    l.linea([(460, y - 40), (460, y - 1)], punta="abierta")
    l.texto(475, y - 15, "SQL con PreparedStatement y transacciones (SELECT … FOR UPDATE)", 12, color=LINEA)
    l.partes.append(f'<path d="M160 {y + 18} V{y + 98} A300 18 0 0 0 760 {y + 98} V{y + 18}" fill="{AZUL}"/><ellipse cx="460" cy="{y + 18}" rx="300" ry="18" fill="#334155"/>')
    l.texto(460, y + 68, "BASE DE DATOS · MySQL 8", 17, "bold", "middle", "#fff")
    l.texto(460, y + 90, "12 tablas · claves ajenas, UNIQUE y CHECK", 13, "normal", "middle", "#fff")
    l.partes.append(f'<rect x="930" y="250" width="220" height="90" rx="8" fill="#fff" stroke="{LINEA}" stroke-width="1.5" stroke-dasharray="6 4"/>')
    l.texto(1040, 290, "Futuro módulo de IA", 14, "bold", "middle")
    l.texto(1040, 312, "(recomendador de brokers)", 12, "normal", "middle", LINEA)
    l.linea([(860, 295), (929, 295)], True, punta="abierta")
    l.guardar(SALIDA["cu"] / "arquitectura.svg")


if __name__ == "__main__":
    diagrama_er()
    diagrama_modelo()
    diagrama_servicios()
    diagrama_dao()
    diagrama_casos()
    diagrama_arquitectura()
