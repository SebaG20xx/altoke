// AlToke web: misma lógica que la app Android (MainViewModel + MervalApi), en el navegador.
// Los datos vienen de /api/trenes (el Worker), que trae todas las estaciones en una respuesta.

// ---------- Datos fijos ----------

/** IDs de la API del Merval. Coordenadas de OpenStreetMap. */
const ESTACIONES = [
  [1, "Puerto", -33.03938, -71.62596],
  [2, "Bellavista", -33.0431, -71.62052],
  [3, "Francia", -33.04388, -71.61283],
  [4, "Barón", -33.0422, -71.6056],
  [5, "Portales", -33.03274, -71.59142],
  [6, "Recreo", -33.02719, -71.57529],
  [7, "Miramar", -33.0249, -71.56152],
  [8, "Viña del Mar", -33.02636, -71.55186],
  [9, "Hospital", -33.02853, -71.54294],
  [10, "Chorrillos", -33.03335, -71.53284],
  [11, "El Salto", -33.04123, -71.52118],
  [12, "Quilpué", -33.04527, -71.44464],
  [13, "El Sol", -33.03957, -71.42882],
  [14, "El Belloto", -33.04317, -71.40653],
  [15, "Las Américas", -33.04389, -71.39468],
  [16, "La Concepción", -33.04167, -71.38204],
  [17, "Villa Alemana", -33.04249, -71.37355],
  [18, "Sargento Aldea", -33.04206, -71.36596],
  [19, "Peñablanca", -33.0402, -71.35298],
  [20, "Limache", -32.98441, -71.27801],
].map(([id, nombre, lat, lon]) => ({ id, nombre, lat, lon }));

const PUERTO = 1;
const LIMACHE = 20;
const ID_EL_SALTO = 11; // Valencia (2026) queda entre El Salto y Quilpué y aún no tiene datos
const SENTIDOS = {
  PUERTO: { clave: "PUERTO", destino: PUERTO, titulo: "Hacia Puerto" },
  LIMACHE: { clave: "LIMACHE", destino: LIMACHE, titulo: "Hacia Limache" },
};
const otroSentido = (s) => (s === "PUERTO" ? "LIMACHE" : "PUERTO");
const REFRESCO_MS = 30_000;
const ZONA = "America/Santiago";

const nombreDe = (id) => ESTACIONES[(id ?? 0) - 1]?.nombre ?? "?";

// ---------- Íconos (trazo 24×24, los mismos de la app) ----------

const ico = (w, ...ds) =>
  `<svg viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round">${ds.map((d) => `<path d="${d}"/>`).join("")}</svg>`;
const I = {
  izquierda: ico(2.4, "M19 12H5", "M11 6l-6 6 6 6"),
  derecha: ico(2.4, "M5 12h14", "M13 6l6 6-6 6"),
  abajo: ico(2, "M6 9l6 6 6-6"),
  volver: ico(2, "M19 12H5", "M11 6l-6 6 6 6"),
  intercambiar: ico(2, "M7 4L3 8l4 4", "M3 8h14", "M17 20l4-4-4-4", "M21 16H7"),
  buscar: ico(2, "M18 11a7 7 0 1 1-14 0a7 7 0 1 1 14 0", "M20 20l-4-4"),
  ubicacion: ico(2, "M12 21s-7-6.2-7-11.5a7 7 0 0 1 14 0C19 14.8 12 21 12 21z", "M14.5 9.5a2.5 2.5 0 1 1-5 0a2.5 2.5 0 1 1 5 0"),
  tablero: ico(2, "M4 6h16", "M4 12h16", "M4 18h10"),
  linea: ico(2, "M12 3v18", "M14 6a2 2 0 1 1-4 0a2 2 0 1 1 4 0", "M14 12a2 2 0 1 1-4 0a2 2 0 1 1 4 0", "M14 18a2 2 0 1 1-4 0a2 2 0 1 1 4 0"),
  info: ico(2, "M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0", "M12 11v5", "M12 8h.01"),
};

// ---------- Utilidades ----------

const esc = (s) =>
  String(s).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);

const fmtHora = new Intl.DateTimeFormat("es-CL", { timeZone: ZONA, hour: "2-digit", minute: "2-digit", hourCycle: "h23" });
const hora = (ms) => fmtHora.format(new Date(ms));

/** Hora de Chile, aunque el teléfono esté en otra zona. */
function ahoraChile() {
  const p = Object.fromEntries(
    new Intl.DateTimeFormat("en-US", { timeZone: ZONA, weekday: "short", hour: "2-digit", minute: "2-digit", hourCycle: "h23" })
      .formatToParts(new Date())
      .map((x) => [x.type, x.value]),
  );
  const dia = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"].indexOf(p.weekday); // 0 = domingo
  return { dia, min: Number(p.hour) * 60 + Number(p.minute) };
}

const distanciaTexto = (m) => (m < 1000 ? `${m} m` : `${(m / 1000).toFixed(1).replace(".", ",")} km`);
const normal = (s) => s.trim().toLowerCase().normalize("NFD").replace(/\p{M}/gu, "");

function metros(la1, lo1, la2, lo2) {
  const r = 6_371_000, rad = Math.PI / 180;
  const dLa = (la2 - la1) * rad, dLo = (lo2 - lo1) * rad;
  const a = Math.sin(dLa / 2) ** 2 + Math.cos(la1 * rad) * Math.cos(la2 * rad) * Math.sin(dLo / 2) ** 2;
  return 2 * r * Math.asin(Math.sqrt(a));
}
const cercanas = (lat, lon, n = 3) =>
  ESTACIONES.map((e) => ({ estacion: e, metros: Math.round(metros(lat, lon, e.lat, e.lon)) }))
    .sort((a, b) => a.metros - b.metros)
    .slice(0, n);

// ---------- Horario de estaciones ----------
// Lunes a viernes 05:45–23:30; sábado Limache 06:45, Puerto 07:00; domingo y festivos 07:00–23:30.
// Los festivos no se detectan: se tratan como día normal.

const CIERRE = 23 * 60 + 30;
const apertura = (dia, estacion) => (dia === 6 ? (estacion === PUERTO ? 420 : 405) : dia === 0 ? 420 : 345);
const hhmm = (m) => `${String(Math.floor(m / 60)).padStart(2, "0")}:${String(m % 60).padStart(2, "0")}`;

function sinTrenes(estacion) {
  const { dia, min } = ahoraChile();
  const abre = apertura(dia, estacion);
  if (min < abre) return `La estación está cerrada. Abre hoy a las ${hhmm(abre)}.`;
  if (min >= CIERRE) return `La estación ya cerró. Mañana abre a las ${hhmm(apertura((dia + 1) % 7, estacion))}.`;
  return "No hay trenes por ahora.";
}

// ---------- Lecturas → lo que muestra cada pantalla ----------

/** Lectura de una estación en un sentido; Bellavista→Puerto se estima desde Francia + 2 min. */
function lectura(datos, id, s) {
  if (!datos) return undefined;
  if (id === 2 && s === "PUERTO") {
    const c = datos.lecturas.PUERTO?.[3];
    return c && { ...c, servicios: c.servicios.map((x) => ({ ...x, minutos: x.minutos + 2, estimado: true })), bellavista: true };
  }
  return datos.lecturas[s]?.[id];
}

/** Próximos trenes de una estación en un sentido (null: Puerto hacia Puerto no existe). */
function salidas(datos, id, s) {
  if (id === SENTIDOS[s].destino && id !== LIMACHE) return null;
  const c = lectura(datos, id, s);
  if (c === undefined) return undefined; // todavía sin datos
  if (c === null) return { servicios: [], incidencias: [], error: "No pudimos cargar los horarios de esta estación. Revisa tu conexión" };
  return {
    servicios: c.servicios,
    incidencias: c.incidencias,
    aviso: c.bellavista ? "En Bellavista hacia Puerto el tiempo es aproximado." : c.servicios.length ? null : c.estado,
  };
}

/**
 * Ubica cada tren siguiendo su idServicio por todas las estaciones: la estación con menos minutos
 * es la próxima; la anterior en el sentido de marcha es de donde viene.
 */
function trenes(datos, s) {
  const paradas = new Map();
  for (const [id, c] of Object.entries(datos?.lecturas[s] ?? {})) {
    for (const sv of c?.servicios ?? []) {
      if (!paradas.has(sv.idServicio)) paradas.set(sv.idServicio, []);
      paradas.get(sv.idServicio).push([Number(id), sv]);
    }
  }
  return [...paradas].map(([idServicio, lista]) => {
    const [proxima, sv] = lista.reduce((a, b) => (b[1].minutos < a[1].minutos ? b : a));
    const anterior = s === "LIMACHE" ? proxima - 1 : proxima + 1;
    return { idServicio, sentido: s, doble: sv.doble, corto: esCorto(sv), terminaEn: terminaEn(sv), proxima, minutos: sv.minutos, vieneDe: anterior >= 1 && anterior <= 20 ? anterior : null };
  });
}

/**
 * Estación donde termina el tren, sin el "Hasta" de la API ("Hasta Sargento Aldea" → "Sargento Aldea").
 * Hacia Limache hay recorridos cortos que terminan en Sargento Aldea (sobre todo en hora punta).
 */
const terminaEn = (sv) => String(sv.hasta ?? "").trim().replace(/^hasta\s+/i, "");
const esCorto = (sv) => { const f = terminaEn(sv); return f !== "" && f !== "Limache" && f !== "Puerto"; };
const abreviado = (nombre) => nombre.replace("Sargento", "Sgto.");

/** Hasta dónde llega el tren. Hacia Puerto no se dice (todos llegan) y en Limache tampoco. */
function destino(sv, estacion, largo) {
  const fin = terminaEn(sv);
  if (!fin || fin === "Puerto" || estacion === LIMACHE) return null;
  if (nombreDe(estacion) === fin) return largo ? `Termina aquí, en ${fin}` : "termina aquí";
  if (!largo) return `hasta ${abreviado(fin)}`;
  return esCorto(sv) ? `Va solo hasta ${fin}, no llega a Limache` : "Va hasta Limache";
}

/** Próximo tren de una estación en un sentido, para el selector. */
function proximoEn(datos, id, s) {
  if (!datos) return undefined;
  const c = lectura(datos, id, s);
  if (!c?.servicios.length) return null;
  return Math.min(...c.servicios.map((x) => x.minutos));
}

// ---------- Estado ----------

const guardado = (k) => { try { return localStorage.getItem(k); } catch { return null; } };
const guardar = (k, v) => { try { localStorage.setItem(k, v); } catch {} };

const st = {
  estacion: Number(guardado("estacion")) || null,
  sentido: SENTIDOS[guardado("sentido")] ? guardado("sentido") : null,
  datos: null,
  actualizado: null,
  fallo: null,
  cargando: false,
  atrasos: {},
  cercanas: [],
  ubicando: false,
  sinUbicacion: false,
  fase: null, // bienvenida: PREGUNTA | CERCANA | LISTA | SENTIDO
  q: "",
};
if (!(st.estacion >= 1 && st.estacion <= 20)) st.estacion = null;
st.fase = st.estacion ? "SENTIDO" : "PREGUNTA";
const configurado = () => st.estacion != null && st.sentido != null;

/** Última lectura de cada tren (minutos y hora), para detectar atrasos. */
const vistos = new Map();

/** Un tren está atrasado si sus minutos bajaron 2 o más menos de lo que pasó el tiempo. */
function detectarAtrasos(lista, previos, ahora) {
  const nuevos = {};
  for (const sv of lista) {
    const antes = vistos.get(sv.idServicio);
    let atraso = previos[sv.idServicio] ?? 0;
    if (antes) {
      const esperado = antes.min - (ahora - antes.t) / 60_000;
      const diff = Math.round(sv.minutos - esperado);
      if (diff >= 2) atraso += diff;
    }
    if (atraso > 0) nuevos[sv.idServicio] = atraso;
    vistos.set(sv.idServicio, { min: sv.minutos, t: ahora });
  }
  const ids = new Set(lista.map((x) => x.idServicio));
  for (const k of vistos.keys()) if (!ids.has(k)) vistos.delete(k);
  return nuevos;
}

let pedido = null;
async function refrescar() {
  pedido?.abort();
  const ctl = (pedido = new AbortController());
  st.cargando = true;
  pintar();
  try {
    const r = await fetch("/api/trenes", { signal: ctl.signal, cache: "no-store" });
    if (!r.ok) throw new Error("HTTP " + r.status);
    const datos = await r.json();
    // Ignora respuestas más viejas que la que ya tenemos (caché del borde).
    if (!st.datos || datos.t >= st.datos.t) {
      if (configurado() && (!st.datos || datos.t > st.datos.t)) {
        const p = salidas(datos, st.estacion, st.sentido);
        if (p && !p.error) st.atrasos = detectarAtrasos(p.servicios, st.atrasos, datos.t);
      }
      st.datos = datos;
    }
    st.actualizado = st.datos.t;
    st.fallo = null;
  } catch (e) {
    if (e.name === "AbortError") return;
    st.fallo = navigator.onLine === false ? "Estás sin internet" : "No pudimos cargar los horarios. Revisa tu conexión";
  } finally {
    if (pedido === ctl) {
      st.cargando = false;
      pintar();
    }
  }
}

let reloj = null;
function iniciar() {
  if (reloj) return;
  refrescar();
  reloj = setInterval(refrescar, REFRESCO_MS);
}
function detener() {
  clearInterval(reloj);
  reloj = null;
}
document.addEventListener("visibilitychange", () => (document.hidden ? detener() : iniciar()));

function elegirEstacion(id) {
  guardar("estacion", String(id));
  st.estacion = id;
  // En una terminal solo tiene sentido ir hacia la otra punta.
  if (id === PUERTO) {
    st.sentido = "LIMACHE";
    guardar("sentido", "LIMACHE");
  }
  vistos.clear();
  st.atrasos = {};
}

function elegirSentido(s) {
  guardar("sentido", s);
  st.sentido = s;
  vistos.clear();
  st.atrasos = {};
}

function ubicar() {
  st.fase = "CERCANA";
  st.ubicando = true;
  st.sinUbicacion = false;
  pintar();
  if (!("geolocation" in navigator)) {
    st.ubicando = false;
    st.sinUbicacion = true;
    return pintar();
  }
  navigator.geolocation.getCurrentPosition(
    (pos) => {
      st.ubicando = false;
      st.cercanas = cercanas(pos.coords.latitude, pos.coords.longitude);
      pintar();
    },
    () => {
      st.ubicando = false;
      st.sinUbicacion = true;
      pintar();
    },
    { enableHighAccuracy: false, timeout: 15_000, maximumAge: 300_000 },
  );
}

// ---------- Navegación (hash: "" = Mi estación, #linea, #elegir) ----------

const ruta = () => location.hash.replace("#", "");
let navegoDentro = false;
function ir(r) {
  navegoDentro = true;
  location.hash = r;
}
/** Vuelve a Mi estación sin dejar una entrada extra en el historial. */
function irInicio() {
  history.replaceState(null, "", location.pathname);
  navegoDentro = false;
  pintar();
  window.scrollTo(0, 0);
}
function volver() {
  if (navegoDentro && ruta()) history.back();
  else irInicio();
}
window.addEventListener("hashchange", () => {
  if (ruta() === "linea") lineaBajada = false;
  window.scrollTo(0, 0);
  pintar(); // en Línea, pintar() baja hasta tu estación
});

// ---------- Pantallas ----------

const app = document.getElementById("app");

function pintar() {
  if (!configurado()) return pintarBienvenida();
  const r = ruta();
  if (r === "elegir") return pintarElegir({ volver: true });
  app.innerHTML = (r === "linea" ? pantallaLinea() : pantallaEstacion()) + nav(r);
  if (r === "linea") bajarALinea();
}

function nav(r) {
  const item = (href, texto, icono, actual) =>
    `<a href="${href}" ${actual ? 'aria-current="page"' : ""}><span class="pildora">${icono}</span>${texto}</a>`;
  return `<nav class="nav" aria-label="Secciones"><div class="nav-int">
    ${item("#", "Mi estación", I.tablero, r !== "linea")}
    ${item("#linea", "Línea", I.linea, r === "linea")}
  </div></nav>`;
}

function cabecera() {
  const enVivo = st.actualizado != null && st.fallo == null;
  const texto =
    st.fallo && st.actualizado ? `sin conexión · datos de ${hora(st.actualizado)}`
    : st.fallo ? "sin conexión"
    : st.actualizado ? `en vivo · ${hora(st.actualizado)}`
    : "conectando…";
  return `<header class="cabecera">
    <span class="marca">ALTOKE</span>
    <span class="punto ${enVivo ? "vivo" : ""}"></span>
    <span class="estado" role="status">${texto}</span>
    <button class="icono-btn" data-accion="info" aria-label="Acerca de AlToke">${I.info}</button>
  </header>`;
}

const tituloSentido = (s, id) => (s === "LIMACHE" && id === LIMACHE ? "Llegando a Limache" : SENTIDOS[s].titulo);

function selectorSentido(actual, id) {
  const boton = (s) => {
    const sel = s === actual;
    const deshabilitado = s === "PUERTO" && id === PUERTO;
    return `<button role="radio" aria-checked="${sel}" ${deshabilitado ? "disabled" : ""} data-accion="sentido" data-s="${s}">
      ${s === "PUERTO" ? I.izquierda : ""}<span>${tituloSentido(s, id)}</span>${s === "LIMACHE" ? I.derecha : ""}
    </button>`;
  };
  return `<div class="sentidos" role="radiogroup" aria-label="Sentido">${boton("PUERTO")}${boton("LIMACHE")}</div>`;
}

const tituloProximo = (id, s) =>
  s === "PUERTO" ? "Próximo tren a Puerto" : id === LIMACHE ? "Próximo tren llegando a Limache" : "Próximo tren hacia Limache";

const pasa = (min) => hora((st.datos?.t ?? Date.now()) + min * 60_000);

/** De dónde viene el tren, en palabras. */
function detalle(sv, tren, atraso, estacion, largo) {
  const partes = [];
  if (atraso) partes.push(`Atrasado +${atraso} min`);
  if (sv.minutos === 0) partes.push("Llegando a la estación");
  else if (!tren) partes.push(largo ? "Buscando dónde viene…" : "—");
  else if (tren.vieneDe == null && tren.proxima === estacion) partes.push("Sale desde aquí");
  else if (tren.vieneDe == null) partes.push(`Sale de ${nombreDe(tren.proxima)}`);
  else {
    const n = Math.abs(tren.proxima - estacion) + 1;
    partes.push(largo ? `Viene de ${nombreDe(tren.vieneDe)}, a ${n} ${n === 1 ? "estación" : "estaciones"}` : nombreDe(tren.vieneDe));
  }
  if (sv.doble) partes.push("doble");
  return partes.join(" · ");
}

const minutosDichos = (sv) => (sv.minutos === 0 ? "Llegando" : `${sv.estimado ? "unos " : ""}${sv.minutos} minutos`);

function pantallaEstacion() {
  const id = st.estacion, s = st.sentido;
  const p = salidas(st.datos, id, s);
  const posiciones = trenes(st.datos, s);
  const tren = (sv) => posiciones.find((x) => x.idServicio === sv.idServicio);
  const servicios = p?.servicios ?? [];
  const [primero, ...siguientes] = servicios;

  let cuerpo;
  if (p === undefined && st.fallo) cuerpo = `<p class="mensaje">${st.fallo}.</p><button class="boton-texto" data-accion="reintentar">Reintentar</button>`;
  else if (p === undefined) cuerpo = `<p class="mensaje gris">Cargando…</p>`;
  else if (p === null) cuerpo = `<p class="mensaje">Puerto es la terminal: desde aquí los trenes solo van hacia Limache.</p>`;
  else if (p.error) cuerpo = `<p class="mensaje">${p.error}.</p><button class="boton-texto" data-accion="reintentar">Reintentar</button>`;
  else if (!primero) cuerpo = `<p class="mensaje">${esc(p.aviso || sinTrenes(id))}</p>`;
  else {
    const atraso = st.atrasos[primero.idServicio];
    const cls = atraso ? "alerta" : "";
    const grande = primero.minutos === 0
      ? `<span class="t-grande ${cls}">Llegando</span>`
      : `<span class="gigante ${cls}">${primero.estimado ? "~" : ""}${primero.minutos}</span><span class="gigante-min">&nbsp;min</span>`;
    const dest = destino(primero, id, true);
    cuerpo = `<div class="grande-fila" aria-label="${minutosDichos(primero)}, pasa a las ${pasa(primero.minutos)}${dest ? ", " + esc(dest) : ""}" role="group">
        ${grande}<span class="hora ${cls}">${pasa(primero.minutos)}</span>
      </div>
      ${dest ? `<p class="destino ${esCorto(primero) ? "corto" : ""}">${esc(dest)}</p>` : ""}
      <p class="detalle ${cls}">${detalle(primero, tren(primero), atraso, id, true)}</p>
      ${p.aviso ? `<p class="nota">${esc(p.aviso)}</p>` : ""}`;
  }
  const incidencias = (p?.incidencias ?? []).map((x) => `<p class="incidencia">Aviso: ${esc(x)}</p>`).join("");

  const filas = siguientes.length
    ? `<div class="columnas t-columna" aria-hidden="true"><span>MIN</span><span>VIENE DE</span><span>PASA</span></div>
       <ul style="list-style:none;margin:0;padding:0">${siguientes.map((sv) => {
         const atraso = st.atrasos[sv.idServicio];
         const t = tren(sv);
         const dest = destino(sv, id, false);
         return `<li class="fila ${atraso ? "atrasado" : ""}" aria-label="${minutosDichos(sv)}, ${esc(detalle(sv, t, atraso, id, true))}, pasa a las ${pasa(sv.minutos)}${dest ? ", " + esc(dest) : ""}">
           <span class="min" aria-hidden="true">${sv.estimado ? "~" : ""}${sv.minutos}</span>
           <span aria-hidden="true">${detalle(sv, t, atraso, id, false)}${dest ? `<span class="destino-fila ${esCorto(sv) ? "corto" : ""}">${esc(dest)}</span>` : ""}</span>
           <span class="pasa" aria-hidden="true">${pasa(sv.minutos)}</span>
         </li>`;
       }).join("")}</ul>`
    : "";

  return `<main class="principal">
    ${cabecera()}
    <button class="mi-estacion" data-accion="cambiar" aria-label="Estás en ${nombreDe(id)}. Cambiar estación">
      <span class="texto"><span class="gris">Estás en</span><br><span class="t-estacion">${nombreDe(id)}</span></span>
      <span class="cambiar">Cambiar ${I.abajo}</span>
    </button>
    ${selectorSentido(s, id)}
    <section class="proximo" aria-labelledby="titulo-proximo">
      <h1 class="t-titulo" id="titulo-proximo">${tituloProximo(id, s)}</h1>
      ${cuerpo}${incidencias}
    </section>
    ${filas}
    ${otroSentidoHtml()}
    <p class="pie">App no oficial: no representa a EFE ni a Metro Valparaíso</p>
  </main>`;
}

function otroSentidoHtml() {
  const id = st.estacion;
  const o = otroSentido(st.sentido);
  if (o === "PUERTO" && id === PUERTO) return "";
  const x = salidas(st.datos, id, o);
  if (!x || x.error) return "";
  const prox = x.servicios[0];
  const nombre = tituloSentido(o, id);
  const texto = !prox ? `${nombre}: sin trenes por ahora`
    : prox.minutos === 0 ? `${nombre}: uno llegando ahora`
    : `${nombre}: el próximo en ${prox.minutos} min` + (esCorto(prox) ? ` (hasta ${esc(abreviado(terminaEn(prox)))})` : "");
  return `<button class="otro" data-accion="sentido" data-s="${o}" aria-label="${texto}. Ver ${SENTIDOS[o].titulo.toLowerCase()}">
    <span>${texto}</span>${I.intercambiar}
  </button>`;
}

// ---- Línea ----

let lineaBajada = false;
function bajarALinea() {
  if (lineaBajada || !st.datos) return;
  const hay = ["PUERTO", "LIMACHE"].some((s) => trenes(st.datos, s).length);
  if (!hay) return;
  lineaBajada = true;
  const objetivo = document.getElementById(`l-${Math.max(1, (st.estacion ?? 1) - 2)}`);
  objetivo?.scrollIntoView({ block: "start" });
}

function pantallaLinea() {
  const todos = st.datos ? [...trenes(st.datos, "PUERTO"), ...trenes(st.datos, "LIMACHE")] : [];
  const chip = (x) => {
    const p = x.sentido === "PUERTO";
    const texto = (x.minutos === 0 ? "llegando" : `${x.minutos} min`) + (x.doble ? " ×2" : "") + (x.corto ? ` · ${esc(abreviado(x.terminaEn))}` : "");
    return `<span class="chip ${p ? "p" : "l"}${x.corto ? " corto" : ""}" aria-label="${p ? "Hacia Puerto" : x.corto ? `Hacia ${esc(x.terminaEn)}` : "Hacia Limache"}, ${texto}">${p ? I.izquierda : ""}${texto}${p ? "" : I.derecha}</span>`;
  };
  const fila = (izq, der, centro, attrs = "") =>
    `<div class="lfila" ${attrs}><div class="izq">${izq.map(chip).join("")}</div><div class="centro">${centro}</div><div class="der">${der.map(chip).join("")}</div></div>`;
  const enEst = (s, id) => todos.filter((x) => x.sentido === s && x.proxima === id && (x.minutos === 0 || x.vieneDe == null));
  const enTramo = (s, id) =>
    todos.filter((x) => x.sentido === s && x.minutos > 0 && x.vieneDe != null && Math.min(x.vieneDe, x.proxima) === id && Math.max(x.vieneDe, x.proxima) === id + 1);

  let html = `<div class="lfila"><span class="izq t-columna">${I.izquierda} PUERTO</span><span></span><span class="der t-columna">LIMACHE ${I.derecha}</span></div>`;
  if (!todos.length) html += `<p class="linea-aviso">${st.cargando && !st.datos ? "Buscando los trenes…" : st.fallo && !st.datos ? st.fallo : sinTrenes(st.estacion)}</p>`;
  for (const e of ESTACIONES) {
    const sel = e.id === st.estacion;
    html += fila(
      enEst("PUERTO", e.id), enEst("LIMACHE", e.id),
      `<button class="lest ${sel ? "sel" : ""}" data-accion="elegir-linea" data-id="${e.id}" aria-label="Elegir ${e.nombre}"><span class="circulo"></span>${e.nombre}</button>`,
      `id="l-${e.id}"`,
    );
    if (e.id < LIMACHE) {
      const centro = e.id === ID_EL_SALTO
        ? `<span class="via corta"></span><span class="valencia">Valencia (sin horarios)</span><span class="via corta"></span>`
        : `<span class="via"></span>`;
      html += fila(enTramo("PUERTO", e.id), enTramo("LIMACHE", e.id), centro);
    }
  }
  return `<main class="linea"><h1 class="oculto">Trenes en la línea</h1>${html}</main>`;
}

// ---- Selector de estación ----

function pintarElegir({ volver }) {
  // El buscador se pinta una vez; al refrescar solo cambia la lista (no se pierde el foco).
  if (!app.querySelector("#buscar")) {
    app.innerHTML = `<main>
      <div class="elegir-cab">
        ${volver ? `<button class="icono-btn" data-accion="volver" aria-label="Volver" style="color:var(--tinta)">${I.volver}</button>` : `<span class="sin-volver"></span>`}
        <h1 class="t-estacion">Elegir estación</h1>
      </div>
      <label class="buscar">${I.buscar}<span class="oculto">Buscar estación</span>
        <input id="buscar" type="search" placeholder="Buscar estación" autocomplete="off" enterkeyhint="search" value="${esc(st.q)}">
      </label>
      <div id="elegir-lista"></div>
    </main>`;
    app.querySelector("#buscar").addEventListener("input", (e) => {
      st.q = e.target.value;
      pintarLista();
    });
  }
  pintarLista();
}

function pintarLista() {
  const cont = app.querySelector("#elegir-lista");
  if (!cont) return;
  const d = st.datos;
  const filtro = normal(st.q);
  const lista = ESTACIONES.filter((e) => !filtro || normal(e.nombre).includes(filtro));
  const cercana = st.cercanas[0];
  const todasVacias = d && ESTACIONES.every((e) => proximoEn(d, e.id, "PUERTO") == null && proximoEn(d, e.id, "LIMACHE") == null);
  const m = (min, sentido) => {
    const [txt, dicho] = min === undefined ? ["…", "consultando"] : min === null ? ["—", "sin trenes"] : min === 0 ? ["ya", "llegando"] : [String(min), `${min} minutos`];
    return `<span class="m" aria-label="${sentido}: ${dicho}">${txt}</span>`;
  };
  let html = "";
  if (todasVacias) {
    html += `<p class="aviso-cerrado">${sinTrenes(null).replace("La estación está", "Las estaciones están").replace("La estación ya cerró", "Las estaciones ya cerraron")}</p>`;
  }
  html += `<div class="elegir-columnas t-columna" aria-hidden="true"><span>ESTACIÓN</span><span>${I.izquierda} PUERTO</span><span>LIMACHE ${I.derecha}</span></div>`;
  for (const e of lista) {
    const tuya = e.id === st.estacion;
    const nota = tuya ? "tu estación" : cercana?.estacion.id === e.id ? `la más cercana · ${distanciaTexto(cercana.metros)}` : null;
    html += `<button class="est ${tuya ? "tuya" : ""}" data-accion="elegir" data-id="${e.id}">
      <span><span class="nombre">${e.nombre}</span>${nota ? `<small>${nota}</small>` : ""}</span>
      ${m(proximoEn(d, e.id, "PUERTO"), "hacia Puerto")}
      ${m(proximoEn(d, e.id, "LIMACHE"), e.id === LIMACHE ? "llegando a Limache" : "hacia Limache")}
    </button>`;
    if (e.id === ID_EL_SALTO && !filtro) {
      html += `<div class="est sin-datos"><span><span class="nombre">Valencia</span><small>estación nueva, todavía sin horarios</small></span></div>`;
    }
  }
  cont.innerHTML = html;
}

// ---- Bienvenida (primer uso) ----

function pintarBienvenida() {
  if (st.fase === "LISTA") return pintarElegir({ volver: true });
  let cuerpo = "";
  if (st.fase === "PREGUNTA") {
    cuerpo = `<h1 class="t-grande pregunta">¿Cuál es tu estación?</h1>
      <p class="bajada">Con tu ubicación te sugerimos la más cercana. Se usa solo en tu navegador: no se envía ni se guarda.</p>
      ${"geolocation" in navigator ? `<button class="btn principal" data-accion="ubicar">${I.ubicacion}Usar mi ubicación</button>` : ""}
      <button class="btn ${"geolocation" in navigator ? "" : "principal"}" data-accion="lista">Elegir de la lista</button>`;
  } else if (st.fase === "CERCANA") {
    const primera = st.cercanas[0];
    if (st.ubicando || (!primera && !st.sinUbicacion)) {
      cuerpo = `<div class="buscando" role="status"><span class="spinner"></span>Buscando tu estación más cercana…</div>
        <button class="btn" data-accion="lista">Elegir de la lista</button>`;
    } else if (!primera) {
      cuerpo = `<h1 class="t-titulo">No pudimos obtener tu ubicación</h1>
        <p class="bajada">Revisa que el navegador tenga permiso de ubicación, o elige tu estación de la lista.</p>
        <button class="btn principal" data-accion="lista">Elegir de la lista</button>`;
    } else {
      cuerpo = `<h1 class="cercana-nombre">${primera.estacion.nombre}</h1>
        <p class="suave" style="margin:0">Es la más cercana: a ${distanciaTexto(primera.metros)} de ti</p>
        <div class="otras">${st.cercanas.slice(1).map((c) =>
          `<button data-accion="usar" data-id="${c.estacion.id}" aria-label="Usar ${c.estacion.nombre}"><span>${c.estacion.nombre}</span><span class="gris">${distanciaTexto(c.metros)}</span></button>`).join("")}</div>
        <button class="btn principal" data-accion="usar" data-id="${primera.estacion.id}">Usar ${primera.estacion.nombre}</button>
        <button class="btn" data-accion="lista">Elegir otra</button>`;
    }
  } else {
    const id = st.estacion ?? LIMACHE;
    cuerpo = `<h1 class="t-grande">¿Hacia dónde vas desde ${nombreDe(id)}?</h1>
      <p class="bajada">Lo verás primero cada vez que abras la app. Lo cambias con un toque.</p>
      <button class="opcion principal" data-accion="primer-sentido" data-s="PUERTO">${I.izquierda}
        <span class="txt"><strong>Hacia Puerto</strong><span>Viña del Mar, Valparaíso</span></span></button>
      <button class="opcion" data-accion="primer-sentido" data-s="LIMACHE">
        <span class="txt"><strong>${id === LIMACHE ? "Llegando a Limache" : "Hacia Limache"}</strong>
        <span>${id === LIMACHE ? "Trenes que llegan aquí" : "Quilpué, Villa Alemana, Limache"}</span></span>${I.derecha}</button>`;
  }
  app.innerHTML = `<main class="bienvenida"><span class="marca">ALTOKE</span><div class="cuerpo">${cuerpo}</div><span></span></main>`;
}

// ---------- Acciones ----------

app.addEventListener("click", (e) => {
  const b = e.target.closest("[data-accion]");
  if (!b) return;
  const id = Number(b.dataset.id);
  switch (b.dataset.accion) {
    case "info": return document.getElementById("acerca").showModal();
    case "cambiar": return ir("elegir");
    case "volver":
      if (!configurado()) { st.fase = "PREGUNTA"; return pintar(); }
      return volver();
    case "reintentar": return refrescar();
    case "sentido":
      elegirSentido(b.dataset.s);
      return pintar();
    case "elegir":
      elegirEstacion(id);
      st.q = "";
      if (!configurado()) { st.fase = "SENTIDO"; return pintar(); }
      return volver();
    case "elegir-linea":
      elegirEstacion(id);
      return irInicio();
    case "ubicar": return ubicar();
    case "lista":
      st.fase = "LISTA";
      return pintar();
    case "usar":
      elegirEstacion(id);
      st.fase = "SENTIDO";
      return pintar();
    case "primer-sentido":
      elegirSentido(b.dataset.s);
      return irInicio();
  }
});

// ---------- Arranque ----------

if (!configurado() && ruta()) history.replaceState(null, "", location.pathname);
pintar();
iniciar();

if ("serviceWorker" in navigator) {
  navigator.serviceWorker.register("/app/sw.js").catch(() => {});
}
