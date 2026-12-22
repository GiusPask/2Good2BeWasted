package it.uniba.twogood2bewasted.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import it.uniba.twogood2bewasted.model.Attore;
import it.uniba.twogood2bewasted.model.CertificatoSanitizzazione;
import it.uniba.twogood2bewasted.model.DispositivoAndroid;
import it.uniba.twogood2bewasted.model.IndiceRiparabilita;
import it.uniba.twogood2bewasted.model.enums.Componente;
import it.uniba.twogood2bewasted.model.enums.RuoloAttore;
import it.uniba.twogood2bewasted.service.DemoImageFactory;
import it.uniba.twogood2bewasted.service.NotificaSistema;
import it.uniba.twogood2bewasted.service.WorkflowOrchestrator;
import it.uniba.twogood2bewasted.storage.JsonUtil;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

/**
 * Server HTTP REST integrato (JDK 17 com.sun.net.httpserver) per servire la Web App SPA e le API 2Good2BeWasted.
 */
public class WebServer {
    private final WorkflowOrchestrator orchestrator;
    private final Path webDir;
    private final int port;
    private final Map<String, String> sessions = new ConcurrentHashMap<>();
    private HttpServer server;

    public WebServer(WorkflowOrchestrator orchestrator, Path webDir, int port) {
        this.orchestrator = orchestrator;
        this.webDir = webDir;
        this.port = port;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.createContext("/api/", this::handleApi);
        server.createContext("/", this::handleStatic);
        server.start();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void handleApi(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod().toUpperCase();
        String path = ex.getRequestURI().getPath();
        try {
            if (method.equals("OPTIONS")) {
                sendText(ex, 204, "", "text/plain");
                return;
            }
            if (path.equals("/api/health") && method.equals("GET")) {
                sendJson(ex, 200, Map.of("status", "OK", "service", "2Good2BeWasted", "version", "1.0.0"));
                return;
            }
            if (path.equals("/api/auth/login") && method.equals("POST")) {
                Map<String, Object> body = readJson(ex);
                Attore a = orchestrator.autentica(str(body, "username"), str(body, "password"));
                String token = UUID.randomUUID().toString();
                sessions.put(token, a.getUsername());
                Map<String, Object> resp = new LinkedHashMap<>();
                resp.put("token", token);
                resp.put("user", userDto(a));
                sendJson(ex, 200, resp);
                return;
            }
            if (path.equals("/api/auth/register") && method.equals("POST")) {
                Map<String, Object> body = readJson(ex);
                RuoloAttore ruolo = body.containsKey("ruolo")
                        ? RuoloAttore.valueOf(str(body, "ruolo"))
                        : RuoloAttore.UTENTE;
                Attore a = orchestrator.registraAttore(
                        str(body, "username"), str(body, "email"), str(body, "password"), ruolo);
                String token = UUID.randomUUID().toString();
                sessions.put(token, a.getUsername());
                sendJson(ex, 201, Map.of("token", token, "user", userDto(a)));
                return;
            }
            if (path.equals("/api/auth/users") && method.equals("GET")) {
                List<Map<String, Object>> list = new ArrayList<>();
                for (Attore a : orchestrator.listAttori()) list.add(userDto(a));
                sendJson(ex, 200, list);
                return;
            }
            if (path.equals("/api/admin/roles") && method.equals("POST")) {
                Attore admin = requireActor(ex, "admin");
                Map<String, Object> body = readJson(ex);
                String tx = orchestrator.aggiornaRuoloUtente(
                        admin, str(body, "username"), RuoloAttore.valueOf(str(body, "ruolo")));
                sendJson(ex, 200, Map.of("status", "AGGIORNATO", "txSignature", tx));
                return;
            }
            if (path.equals("/api/dpp/presets") && method.equals("GET")) {
                List<Map<String, Object>> presets = List.of(
                        Map.of("label", "Samsung Galaxy S24 (Indice UE 4.25)",
                                "qrPayload", "{\"titolo\":\"Samsung Galaxy S24\",\"marca\":\"Samsung\",\"modello\":\"SM-S921B\",\"annoProduzione\":2024,\"indiceUE\":4.25,\"statoPubblicazione\":\"PUBBLICATO\"}"),
                        Map.of("label", "Fairphone 5 5G (Indice UE 4.60)",
                                "qrPayload", "{\"titolo\":\"Fairphone 5 5G\",\"marca\":\"Fairphone\",\"modello\":\"FP5\",\"annoProduzione\":2024,\"indiceUE\":4.60,\"statoPubblicazione\":\"PUBBLICATO\"}"),
                        Map.of("label", "Motorola Edge 50 (Indice UE 3.30)",
                                "qrPayload", "{\"titolo\":\"Motorola Edge 50\",\"marca\":\"Motorola\",\"modello\":\"XT2407\",\"annoProduzione\":2024,\"indiceUE\":3.30,\"statoPubblicazione\":\"PUBBLICATO\"}"),
                        Map.of("label", "OnePlus Nord CE 4 (Indice UE 2.40)",
                                "qrPayload", "{\"titolo\":\"OnePlus Nord CE 4\",\"marca\":\"OnePlus\",\"modello\":\"CPH2613\",\"annoProduzione\":2024,\"indiceUE\":2.40,\"statoPubblicazione\":\"PUBBLICATO\"}")
                );
                sendJson(ex, 200, presets);
                return;
            }
            if (path.equals("/api/devices") && method.equals("GET")) {
                List<Map<String, Object>> list = new ArrayList<>();
                for (DispositivoAndroid d : orchestrator.listDispositivi()) {
                    list.add(d.toMap());
                }
                sendJson(ex, 200, list);
                return;
            }
            if (path.equals("/api/devices/conferisci") && method.equals("POST")) {
                Attore user = requireActor(ex, "utente");
                Map<String, Object> body = readJson(ex);
                String qr = str(body, "qrPayload");
                Object qObj = body.get("questionario");
                String qJson = qObj instanceof String s ? s : JsonUtil.stringify(qObj);
                DispositivoAndroid dev = orchestrator.conferisciDispositivo(user, qr, qJson);
                sendJson(ex, 201, dev.toMap());
                return;
            }
            if (path.startsWith("/api/devices/")) {
                String rest = path.substring("/api/devices/".length());
                String[] parts = rest.split("/");
                UUID id = UUID.fromString(parts[0]);

                if (parts.length == 1 && method.equals("GET")) {
                    sendJson(ex, 200, orchestrator.requireDispositivo(id).toMap());
                    return;
                }
                String action = parts.length >= 2 ? parts[1] : "";
                switch (action) {
                    case "spedizione" -> {
                        Attore u = requireActor(ex, "utente");
                        Map<String, Object> body = readJson(ex);
                        DispositivoAndroid d = orchestrator.registraSpedizione(u, id, str(body, "corriere"), str(body, "tracking"));
                        sendJson(ex, 200, d.toMap());
                    }
                    case "ricezione" -> {
                        Attore op = requireActor(ex, "operatore");
                        DispositivoAndroid d = orchestrator.confermaRicezione(op, id);
                        sendJson(ex, 200, d.toMap());
                    }
                    case "wiping" -> {
                        Attore op = requireActor(ex, "operatore");
                        Map<String, Object> body = readJson(ex);
                        int durata = intVal(body, "durataMinuti", 18);
                        boolean guasto = boolVal(body, "guastoHardware", false);
                        boolean residui = boolVal(body, "residuiDati", false);
                        int bad = intVal(body, "badSectors", 0);
                        CertificatoSanitizzazione cert = orchestrator.eseguiDataWipingECertifica(op, id, durata, guasto, residui, bad);
                        sendJson(ex, 200, cert.toMap());
                    }
                    case "cv-analisi" -> {
                        Attore op = requireActor(ex, "operatore");
                        Map<String, Object> body = readJson(ex);
                        Map<Componente, byte[]> images = buildImagesFromRequest(body);
                        Map<Componente, Float> hitl = buildHitlFromRequest(body);
                        IndiceRiparabilita idx = orchestrator.eseguiAnalisiCVeInstrada(op, id, images, hitl);
                        sendJson(ex, 200, Map.of(
                                "indice", idx.toMap(),
                                "analisiCV", idx.getAnalisiCV().toMap(),
                                "dispositivo", orchestrator.requireDispositivo(id).toMap()
                        ));
                    }
                    case "completa-loop" -> {
                        Map<String, Object> body = readJson(ex);
                        DispositivoAndroid d = orchestrator.requireDispositivo(id);
                        String fallbackUser = d.getStato().name().contains("LOOP_B") ? "riciclatore" : "ricondizionatore";
                        Attore esecutore = requireActor(ex, fallbackUser);
                        boolean esito = boolVal(body, "esitoPositivo", true);
                        String note = str(body, "note");
                        String tx = orchestrator.completaCicloLoop(esecutore, id, esito, note);
                        sendJson(ex, 200, Map.of("txSignature", tx, "dispositivo", d.toMap()));
                    }
                    case "verifica-integrita" -> {
                        Map<String, Object> v = orchestrator.verificaIntegritaCertificato(id);
                        sendJson(ex, 200, v);
                    }
                    case "demo-tamper" -> {
                        orchestrator.simulaManomissioneCertificato(id);
                        sendJson(ex, 200, Map.of("status", "MANOMISSIONE_SIMULATA", "codiceUnivoco", id.toString()));
                    }
                    case "image" -> {
                        if (parts.length < 3) {
                            sendJson(ex, 400, Map.of("error", "Specificare componente"));
                            return;
                        }
                        Componente comp = Componente.valueOf(parts[2].toUpperCase());
                        byte[] png = orchestrator.requireDispositivo(id).getImmagineComponente(comp);
                        if (png == null) {
                            sendJson(ex, 404, Map.of("error", "Immagine non disponibile"));
                            return;
                        }
                        ex.getResponseHeaders().set("Content-Type", "image/png");
                        ex.sendResponseHeaders(200, png.length);
                        try (OutputStream os = ex.getResponseBody()) {
                            os.write(png);
                        }
                    }
                    default -> sendJson(ex, 404, Map.of("error", "Endpoint dispositivo non trovato: " + path));
                }
                return;
            }
            if (path.equals("/api/explorer/solana") && method.equals("GET")) {
                sendJson(ex, 200, orchestrator.getSolanaLedger().getExplorerSnapshot());
                return;
            }
            if (path.equals("/api/explorer/ipfs") && method.equals("GET")) {
                sendJson(ex, 200, orchestrator.getIpfsRepo().listObjectsMetadata());
                return;
            }
            if (path.equals("/api/explorer/postgres") && method.equals("GET")) {
                sendJson(ex, 200, orchestrator.getPostgresRepo().getExplorerSnapshot());
                return;
            }
            if (path.equals("/api/notifications") && method.equals("GET")) {
                List<Map<String, Object>> out = new ArrayList<>();
                for (NotificaSistema n : orchestrator.listNotifiche()) out.add(n.toMap());
                sendJson(ex, 200, out);
                return;
            }
            sendJson(ex, 404, Map.of("error", "Endpoint non trovato: " + path));
        } catch (SecurityException se) {
            sendJson(ex, 403, Map.of("error", se.getMessage()));
        } catch (IllegalArgumentException | IllegalStateException ie) {
            sendJson(ex, 400, Map.of("error", ie.getMessage()));
        } catch (Exception e) {
            sendJson(ex, 500, Map.of("error", "Errore interno: " + e.getMessage()));
        }
    }

    @SuppressWarnings("unchecked")
    private Map<Componente, byte[]> buildImagesFromRequest(Map<String, Object> body) {
        if (body.get("imagesBase64") instanceof Map<?, ?> b64Map && !b64Map.isEmpty()) {
            Map<Componente, byte[]> out = new EnumMap<>(Componente.class);
            for (Componente c : Componente.ordineStandard()) {
                Object val = b64Map.get(c.name());
                if (val instanceof String s && !s.isBlank()) {
                    String pure = s.contains(",") ? s.substring(s.indexOf(',') + 1) : s;
                    out.put(c, Base64.getDecoder().decode(pure));
                }
            }
            if (out.size() == 6) return out;
        }
        String preset = str(body, "preset");
        if ("GRAVE_SCHEDA_MADRE".equalsIgnoreCase(preset)) {
            return DemoImageFactory.generaSetCompleto(DemoImageFactory.LivelloDanno.MEDIO,
                    Map.of(Componente.SCHEDA_MADRE, DemoImageFactory.LivelloDanno.CRITICO));
        } else if ("DANNO_MEDIO_LOOP_B".equalsIgnoreCase(preset)) {
            return DemoImageFactory.generaSetCompleto(DemoImageFactory.LivelloDanno.CRITICO,
                    Map.of(Componente.SCHEDA_MADRE, DemoImageFactory.LivelloDanno.LIEVE));
        } else if ("USURA_LIEVE_LOOP_A".equalsIgnoreCase(preset)) {
            return DemoImageFactory.generaSetCompleto(DemoImageFactory.LivelloDanno.INTEGRO,
                    Map.of(Componente.SCHERMO, DemoImageFactory.LivelloDanno.LIEVE,
                           Componente.BATTERIA, DemoImageFactory.LivelloDanno.MEDIO));
        } else if (body.get("livelliDanno") instanceof Map<?, ?> livMap) {
            Map<Componente, byte[]> out = new EnumMap<>(Componente.class);
            for (Componente c : Componente.ordineStandard()) {
                String lv = livMap.get(c.name()) != null ? String.valueOf(livMap.get(c.name())) : "INTEGRO";
                out.put(c, DemoImageFactory.generaPngComponente(c, DemoImageFactory.LivelloDanno.valueOf(lv.toUpperCase())));
            }
            return out;
        }
        return DemoImageFactory.generaSetCompleto(DemoImageFactory.LivelloDanno.INTEGRO,
                Map.of(Componente.BATTERIA, DemoImageFactory.LivelloDanno.LIEVE));
    }

    private Map<Componente, Float> buildHitlFromRequest(Map<String, Object> body) {
        Map<Componente, Float> out = new EnumMap<>(Componente.class);
        if (body.get("hitlOverrides") instanceof Map<?, ?> map) {
            map.forEach((k, v) -> {
                if (v instanceof Number n) {
                    out.put(Componente.valueOf(String.valueOf(k).toUpperCase()), n.floatValue());
                }
            });
        }
        return out;
    }

    private void handleStatic(HttpExchange ex) throws IOException {
        String reqPath = ex.getRequestURI().getPath();
        if (reqPath.equals("/") || reqPath.isBlank()) {
            reqPath = "/index.html";
        }
        Path resolved = webDir.resolve(reqPath.substring(1)).normalize();
        if (!resolved.startsWith(webDir) || !Files.exists(resolved) || Files.isDirectory(resolved)) {
            resolved = webDir.resolve("index.html");
        }
        if (!Files.exists(resolved)) {
            sendText(ex, 404, "Frontend non trovato in " + webDir, "text/plain; charset=UTF-8");
            return;
        }
        byte[] bytes = Files.readAllBytes(resolved);
        String name = resolved.getFileName().toString().toLowerCase();
        String contentType = name.endsWith(".html") ? "text/html; charset=UTF-8"
                : name.endsWith(".css") ? "text/css; charset=UTF-8"
                : name.endsWith(".js") ? "application/javascript; charset=UTF-8"
                : name.endsWith(".svg") ? "image/svg+xml"
                : name.endsWith(".png") ? "image/png"
                : "application/octet-stream";
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private Attore requireActor(HttpExchange ex, String fallbackHeaderOrDemo) {
        String auth = ex.getRequestHeaders().getFirst("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            String token = auth.substring(7).trim();
            String username = sessions.get(token);
            if (username != null) {
                Attore a = orchestrator.getAttore(username);
                if (a != null) return a;
            }
        }
        String xUser = ex.getRequestHeaders().getFirst("X-Demo-User");
        if (xUser != null && !xUser.isBlank()) {
            Attore a = orchestrator.getAttore(xUser.trim());
            if (a != null) return a;
        }
        return orchestrator.getAttore(fallbackHeaderOrDemo);
    }

    private Map<String, Object> userDto(Attore a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("idAttore", a.getIdAttore().toString());
        m.put("username", a.getUsername());
        m.put("email", a.getEmail());
        m.put("ruolo", a.getRuolo().name());
        m.put("publicKeySolana", a.getPublicKeySolana());
        return m;
    }

    private Map<String, Object> readJson(HttpExchange ex) throws IOException {
        try (InputStream is = ex.getRequestBody()) {
            String raw = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            if (raw.isBlank()) return new LinkedHashMap<>();
            return JsonUtil.parseObject(raw);
        }
    }

    private void sendJson(HttpExchange ex, int status, Object data) throws IOException {
        sendText(ex, status, JsonUtil.stringify(data), "application/json; charset=UTF-8");
    }

    private void sendText(HttpExchange ex, int status, String body, String contentType) throws IOException {
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization, X-Demo-User");
        ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(status, status == 204 ? -1 : bytes.length);
        if (status != 204) {
            try (OutputStream os = ex.getResponseBody()) {
                os.write(bytes);
            }
        }
    }

    private String str(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return v == null ? "" : String.valueOf(v);
    }

    private int intVal(Map<String, Object> m, String k, int def) {
        Object v = m.get(k);
        return v instanceof Number n ? n.intValue() : def;
    }

    private boolean boolVal(Map<String, Object> m, String k, boolean def) {
        Object v = m.get(k);
        return v instanceof Boolean b ? b : def;
    }
}
