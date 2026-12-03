package blackjack.juego;

import cartas.Carta;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public class AgenteAPI implements JugadorEstrategia {
    /** Pon a true para ver la respuesta JSON cruda de la Decisions API. */
    private static final boolean DEBUG_DECISIONS = false;

    private static final String INSTRUCCION_ACCION =
            "Elige la mejor accion de Blackjack segun la estrategia optima para el estado descrito "
            + "(cartas, puntuacion, mano suave, pareja dividible y carta visible de la banca).";

    private final ProveedorLLM proveedor;
    private final String apiKey;
    private final String modelo;
    private final int maxPartidasIA;
    private final Path rutaCache;
    private final HttpClient httpClient;
    private final Map<String, AccionBJ> cacheDecisiones = new ConcurrentHashMap<>();
    private final AtomicInteger llamadasApi = new AtomicInteger(0);
    private final AtomicInteger decisionesTomadas = new AtomicInteger(0);
    private long ultimaLlamadaMs = 0;

    public AgenteAPI(ProveedorLLM proveedor, String apiKey, String modelo) {
        this(proveedor, apiKey, modelo, 15, rutaCachePorDefecto(proveedor, modelo));
    }

    public AgenteAPI(ProveedorLLM proveedor, String apiKey, String modelo, int maxPartidasIA) {
        this(proveedor, apiKey, modelo, maxPartidasIA, rutaCachePorDefecto(proveedor, modelo));
    }

    public AgenteAPI(
            ProveedorLLM proveedor,
            String apiKey,
            String modelo,
            int maxPartidasIA,
            Path rutaCache
    ) {
        this.proveedor = proveedor;
        this.apiKey = apiKey;
        this.modelo = modelo;
        this.maxPartidasIA = Math.max(1, maxPartidasIA);
        this.rutaCache = (rutaCache != null) ? rutaCache : rutaCachePorDefecto(proveedor, modelo);
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build();
        cargarCacheDesdeArchivo();
    }

    private static Path rutaCachePorDefecto(ProveedorLLM proveedor, String modelo) {
        String limpio = (proveedor.name() + "_" + modelo).replaceAll("[^a-zA-Z0-9._-]", "_");
        return Path.of("cache_bj_" + limpio + ".txt");
    }

    private boolean esModeloDecisionApi() {
        return proveedor == ProveedorLLM.GEMINI && modelo.toLowerCase().contains("decision");
    }

    private long intervaloMinimoMs() {
        return esModeloDecisionApi() ? 350L : 4200L;
    }

    @Override
    public String nombre() {
        return "API " + proveedor + " (" + modelo + ")";
    }

    @Override
    public AccionBJ decidirAccion(
            ManoBJ manoJugador,
            Carta cartaVisibleBanca,
            List<AccionBJ> accionesPermitidas
    ) {
        int pts = manoJugador.puntuacion();
        if (pts >= 21 || accionesPermitidas.isEmpty()) {
            return AccionBJ.PLANTARSE;
        }

        boolean soft = manoJugador.esSoft();
        boolean esPareja = manoJugador.esPareja();
        int bancaVal = ManoBJ.valorCarta(cartaVisibleBanca);
        String listaAcciones = accionesPermitidas.stream()
                .map(Enum::name)
                .collect(Collectors.joining(","));
        String clave = pts + "|" + soft + "|" + bancaVal + "|" + listaAcciones;

        int numDecision = decisionesTomadas.incrementAndGet();

        AccionBJ cached = cacheDecisiones.get(clave);
        if (cached != null && accionesPermitidas.contains(cached)) {
            if (numDecision % 100==0) {
                System.out.printf("  [%s] Decisión %d | Estado %-28s -> %s (caché)%n",
                        proveedor, numDecision, clave, cached);
            }
            return cached;
        }

        String cartasJugadorStr = manoJugador.getCartas().stream()
                .map(Carta::get_carta_String)
                .collect(Collectors.joining(", "));

        String descripcionEstado = """
                Juegas al Blackjack (regla: 8 mazos barajados cada ronda; la banca planta en 17; blackjack paga 3:2; doblar roba 1 carta y planta; dividir separa pareja).
                Estado actual:
                - Tus cartas: [%s]
                - Tu puntuación: %d
                - Mano suave (as vale 11 sin pasarse): %s
                - Tienes pareja dividible: %s
                - Carta visible de la banca: %s (valor %d)
                - Acciones legales disponibles: %s
                """.formatted(
                        cartasJugadorStr,
                        pts,
                        soft ? "SI" : "NO",
                        esPareja ? "SI (dos cartas iguales)" : "NO",
                        cartaVisibleBanca.get_carta_String(),
                        bancaVal,
                        listaAcciones
                );

        int llamadaActual = llamadasApi.incrementAndGet();
        System.out.printf("  [%s] Llamada API #%d (decisión %d) | Consultando %s...%n",
                proveedor, llamadaActual, numDecision, clave);

        AccionBJ elegida = consultarAccionConReintento(descripcionEstado, accionesPermitidas, llamadaActual);
        cacheDecisiones.put(clave, elegida);
        guardarEntradaCacheEnArchivo(clave, elegida);
        System.out.printf("  [%s] Llamada API #%d resuelta -> %s%n", proveedor, llamadaActual, elegida);
        return elegida;
    }

    private void cargarCacheDesdeArchivo() {
        if (!Files.exists(rutaCache)) {
            return;
        }
        int cargadas = 0;
        try (BufferedReader br = Files.newBufferedReader(rutaCache, StandardCharsets.UTF_8)) {
            String linea;
            while ((linea = br.readLine()) != null) {
                String limpia = linea.trim();
                if (limpia.isEmpty() || limpia.startsWith("#")) {
                    continue;
                }
                int sep = limpia.lastIndexOf('=');
                if (sep <= 0) {
                    continue;
                }
                String clave = limpia.substring(0, sep).trim();
                String valor = limpia.substring(sep + 1).trim().toUpperCase();
                try {
                    AccionBJ accion = AccionBJ.valueOf(valor);
                    cacheDecisiones.put(clave, accion);
                    cargadas++;
                } catch (IllegalArgumentException ignored) {
                }
            }
            if (cargadas > 0) {
                System.out.printf("[Caché %s] Cargadas %d decisiones desde %s%n",
                        proveedor, cargadas, rutaCache.toAbsolutePath());
            }
        } catch (IOException e) {
            System.err.println("[Caché] No se pudo leer " + rutaCache + ": " + e.getMessage());
        }
    }

    private synchronized void guardarEntradaCacheEnArchivo(String clave, AccionBJ accion) {
        try {
            Path padre = rutaCache.getParent();
            if (padre != null) {
                Files.createDirectories(padre);
            }
            String linea = clave + "=" + accion.name() + System.lineSeparator();
            try (BufferedWriter bw = Files.newBufferedWriter(
                    rutaCache,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            )) {
                bw.write(linea);
            }
        } catch (IOException e) {
            System.err.println("[Caché] No se pudo guardar en " + rutaCache + ": " + e.getMessage());
        }
    }

    private AccionBJ consultarAccionConReintento(
            String descripcionEstado,
            List<AccionBJ> permitidas,
            int llamadaActual
    ) {
        int maxIntentos = 3;
        for (int intento = 1; intento <= maxIntentos; intento++) {
            try {
                respetarRateLimit(intervaloMinimoMs());
                String respuesta = esModeloDecisionApi()
                        ? llamarGeminiDecision(descripcionEstado, permitidas)
                        : llamarGeminiTexto(descripcionEstado, permitidas);

                AccionBJ parseada = parsearAccion(respuesta, permitidas);
                if (parseada != null) {
                    return parseada;
                }
                AccionBJ porDefecto = permitidas.contains(AccionBJ.PEDIR) ? AccionBJ.PEDIR : permitidas.get(0);
                System.out.printf("  [%s] Llamada #%d: respuesta no interpretable (\"%s\"). Uso %s por defecto.%n",
                        proveedor, llamadaActual, respuesta, porDefecto);
                return porDefecto;
            } catch (RateLimitException rle) {
                if (intento == maxIntentos) {
                    throw new RuntimeException("Límite de cuota excedido tras " + maxIntentos + " intentos", rle);
                }
                System.out.printf("  [%s] Llamada #%d recibió HTTP 429. Esperando 35s (reintento %d/%d)...%n",
                        proveedor, llamadaActual, intento, maxIntentos);
                dormir(35000);
            } catch (Exception e) {
                throw new RuntimeException("Error llamando a la API de " + proveedor, e);
            }
        }
        return permitidas.get(0);
    }

    private String llamarGeminiDecision(String descripcionEstado, List<AccionBJ> permitidas) throws Exception {
        String url = "https://generativelanguage.googleapis.com/v1beta/decisions";

        String criteriaJson = permitidas.stream()
                .map(a -> "\"" + a.name() + "\": " + escaparJson(descripcionAccion(a)))
                .collect(Collectors.joining(", "));

        String body = """
                {
                  "model": "%s",
                  "input": %s,
                  "questions": {
                    "accion": {
                      "type": "choice",
                      "instructions": %s,
                      "criteria": { %s }
                    }
                  }
                }
                """.formatted(modelo, escaparJson(descripcionEstado), escaparJson(INSTRUCCION_ACCION), criteriaJson);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() == 429) {
            throw new RateLimitException("HTTP 429: " + resp.body());
        }
        if (resp.statusCode() >= 400) {
            throw new RuntimeException("HTTP " + resp.statusCode() + ": " + resp.body());
        }
        if (DEBUG_DECISIONS) {
            System.out.println("  [DEBUG decisions] " + resp.body());
        }
        return extraerRespuestaDecision(resp.body());
    }

    private static String descripcionAccion(AccionBJ accion) {
        switch (accion.name()) {
            case "PEDIR":
                return "Pedir una carta más.";
            case "PLANTARSE":
                return "No pedir más cartas y plantarse con la mano actual.";
            case "DOBLAR":
                return "Doblar la apuesta, recibir una sola carta y plantarse (óptimo con 10 u 11 frente a carta débil/media de la banca).";
            case "DIVIDIR":
                return "Separar la pareja en dos manos independientes (óptimo siempre con Ases o 8s, y con 2s, 3s, 6s, 7s o 9s frente a cartas débiles de la banca).";
            default:
                return "";
        }
    }

    private String llamarGeminiTexto(String descripcionEstado, List<AccionBJ> permitidas) throws Exception {
        String opciones = permitidas.stream().map(Enum::name).collect(Collectors.joining(" o "));
        String prompt = descripcionEstado + "\nResponde UNICAMENTE con una palabra: " + opciones + ".";

        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + modelo + ":generateContent";
        String body = """
                {
                  "contents": [{
                    "parts": [{"text": %s}]
                  }],
                  "generationConfig": {
                    "temperature": 0.0,
                    "maxOutputTokens": 64
                  }
                }
                """.formatted(escaparJson(prompt));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() == 429) {
            throw new RateLimitException("HTTP 429: " + resp.body());
        }
        if (resp.statusCode() >= 400) {
            throw new RuntimeException("HTTP " + resp.statusCode() + ": " + resp.body());
        }
        return extraerCampoTexto(resp.body(), "\"text\":");
    }

    private static AccionBJ parsearAccion(String texto, List<AccionBJ> permitidas) {
        if (texto == null) return null;
        String limpia = texto.trim().toUpperCase();
        for (AccionBJ accion : permitidas) {
            if (limpia.contains(accion.name())) {
                return accion;
            }
        }
        return null;
    }

    private static String extraerRespuestaDecision(String json) {
        int idxPregunta = json.indexOf("\"accion\"");
        if (idxPregunta == -1) return "";
        return extraerCampoTexto(json.substring(idxPregunta), "\"choice\":");
    }

    private void respetarRateLimit(long intervaloMinMs) {
        long ahora = System.currentTimeMillis();
        long transcurrido = ahora - ultimaLlamadaMs;
        if (ultimaLlamadaMs > 0 && transcurrido < intervaloMinMs) {
            dormir(intervaloMinMs - transcurrido);
        }
        ultimaLlamadaMs = System.currentTimeMillis();
    }

    private static void dormir(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Simulación interrumpida", ie);
        }
    }

    private static String escaparJson(String s) {
        return "\"" + s.replace("\\", "\\\\")
                        .replace("\"", "\\\"")
                        .replace("\n", "\\n")
                        .replace("\r", "\\r")
                        .replace("\t", "\\t") + "\"";
    }

    private static String extraerCampoTexto(String json, String clave) {
        int idx = json.indexOf(clave);
        if (idx == -1) return "";
        int inicio = json.indexOf('"', idx + clave.length());
        if (inicio == -1) return "";
        int fin = json.indexOf('"', inicio + 1);
        while (fin > 0 && json.charAt(fin - 1) == '\\') {
            fin = json.indexOf('"', fin + 1);
        }
        return (fin == -1) ? "" : json.substring(inicio + 1, fin);
    }

    private static class RateLimitException extends RuntimeException {
        public RateLimitException(String msg) {
            super(msg);
        }
    }
}