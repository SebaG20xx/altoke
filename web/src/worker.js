/**
 * AlToke web: sirve el sitio estático y una API que reúne la lectura de todas las estaciones.
 *
 * La API del Merval (ms4.metrovalparaiso.cl) no envía cabeceras CORS, así que el navegador no
 * puede llamarla directo. Este Worker la consulta (una vez por estación y sentido, igual que la
 * app Android) y entrega todo en una respuesta, guardada 20 s en la caché del borde: el Merval
 * recibe lo mismo con uno o con mil usuarios.
 */

import { connect } from "cloudflare:sockets";

const HOST = "ms4.metrovalparaiso.cl";
const CACHE_S = 20;
const PUERTO = 1;
const LIMACHE = 20;
const DESTINOS = { PUERTO, LIMACHE };

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    if (url.pathname === "/api/trenes") return trenes(request, ctx);
    return env.ASSETS.fetch(request);
  },
};

async function trenes(request, ctx) {
  if (request.method !== "GET") return new Response(null, { status: 405, headers: { Allow: "GET" } });
  const cache = caches.default;
  const clave = new Request(new URL("/api/trenes", request.url).toString());
  const guardada = await cache.match(clave);
  if (guardada) return guardada;

  const { lecturas, ok, causa } = await leerTodo();

  if (ok === 0) {
    return Response.json({ error: "merval", causa }, { status: 502, headers: { "Cache-Control": "no-store" } });
  }
  const respuesta = Response.json(
    { t: Date.now(), lecturas },
    { headers: { "Cache-Control": `public, max-age=${CACHE_S}` } },
  );
  ctx.waitUntil(cache.put(clave, respuesta.clone()));
  return respuesta;
}

/** Consulta todas las estaciones en ambos sentidos (38 consultas). */
async function leerTodo() {
  const lecturas = {};
  let ok = 0;
  let causa = null;
  await Promise.all(
    Object.entries(DESTINOS).map(async ([sentido, destino]) => {
      lecturas[sentido] = {};
      await Promise.all(
        estaciones(sentido).map(async (id) => {
          try {
            lecturas[sentido][id] = await consultar(id, destino);
            ok++;
          } catch (e) {
            lecturas[sentido][id] = null;
            causa ??= String(e?.message || e);
          }
        }),
      );
    }),
  );
  return { lecturas, ok, causa };
}

/** Estaciones que se consultan en cada sentido (las mismas que la app Android). */
function estaciones(sentido) {
  const ids = [];
  for (let id = 1; id <= 20; id++) {
    if (id === DESTINOS[sentido] && id !== LIMACHE) continue; // Puerto hacia Puerto no existe
    if (sentido === "PUERTO" && id === 2) continue; // Bellavista→Puerto viene mal; se estima desde Francia
    ids.push(id);
  }
  return ids;
}

/**
 * GET al Merval por un socket TCP con TLS, en vez de fetch().
 *
 * El servidor del Merval no envía el certificado intermedio (AlphaSSL CA 2025): fetch() desde un
 * Worker lo rechaza con error 526 y no permite agregar certificados de confianza. La app Android
 * resuelve lo mismo trayendo el intermedio en res/raw. El TLS de los sockets sí completa la conexión.
 */
async function pedir(ruta) {
  const s = connect({ hostname: HOST, port: 443 }, { secureTransport: "on" });
  const tiempo = setTimeout(() => s.close().catch(() => {}), 8000);
  try {
    const w = s.writable.getWriter();
    await w.write(
      new TextEncoder().encode(
        `GET ${ruta} HTTP/1.1\r\nHost: ${HOST}\r\nAccept: application/json\r\nUser-Agent: AlToke-web\r\nConnection: close\r\n\r\n`,
      ),
    );
    const bytes = new Uint8Array(await new Response(s.readable).arrayBuffer());
    const fin = indexOf(bytes, [13, 10, 13, 10]);
    if (fin < 0) throw new Error("Respuesta HTTP incompleta");
    const cabecera = new TextDecoder().decode(bytes.subarray(0, fin));
    const estado = Number(cabecera.split(" ", 3)[1]);
    let cuerpo = bytes.subarray(fin + 4);
    if (/\r\ntransfer-encoding:\s*chunked/i.test(cabecera)) cuerpo = sinChunks(cuerpo);
    if (estado !== 200) throw new Error("HTTP " + estado);
    return JSON.parse(new TextDecoder().decode(cuerpo));
  } finally {
    clearTimeout(tiempo);
    s.close().catch(() => {});
  }
}

function indexOf(b, patron) {
  outer: for (let i = 0; i <= b.length - patron.length; i++) {
    for (let j = 0; j < patron.length; j++) if (b[i + j] !== patron[j]) continue outer;
    return i;
  }
  return -1;
}

function sinChunks(b) {
  const partes = [];
  let i = 0;
  while (i < b.length) {
    const eol = indexOf(b.subarray(i), [13, 10]);
    if (eol < 0) break;
    const n = parseInt(new TextDecoder().decode(b.subarray(i, i + eol)), 16);
    if (!n) break;
    i += eol + 2;
    partes.push(b.subarray(i, i + n));
    i += n + 2;
  }
  const out = new Uint8Array(partes.reduce((a, p) => a + p.length, 0));
  let k = 0;
  for (const p of partes) out.set(p, (k += p.length) - p.length);
  return out;
}

async function consultar(origen, destino) {
  const arg = JSON.stringify({ idOrigen: origen, idDestino: destino });
  const json = await pedir("/?arg=" + encodeURIComponent(arg));
  if (json.status !== "OK") throw new Error(json.message || "Respuesta inválida");
  const obj = json.object || {};
  const servicios = (obj.servicios || []).map((s) => ({
    idServicio: String(s.idServicio ?? ""),
    hasta: String(s.hasta ?? ""),
    doble: s.tipo === "doble",
    minutos: s.tiempo === "cercano" ? 0 : parseInt(s.tiempo, 10) || 0,
  }));
  const incidencias = (obj.estado?.tramos || []).map((x) => (typeof x === "string" ? x : JSON.stringify(x)));
  const estado = json.message?.serviceState?.warningMessage?.trim() || null;
  return { servicios, incidencias, estado };
}
