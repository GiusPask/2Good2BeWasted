package it.poliba.twogood2bewasted.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import it.poliba.twogood2bewasted.blockchain.PdaRecord;
import it.poliba.twogood2bewasted.model.Attore;
import it.poliba.twogood2bewasted.model.CertificatoSanitizzazione;
import it.poliba.twogood2bewasted.model.DigitalProductPassport;
import it.poliba.twogood2bewasted.model.DispositivoAndroid;
import it.poliba.twogood2bewasted.model.IndiceRiparabilita;
import it.poliba.twogood2bewasted.model.enums.Componente;
import it.poliba.twogood2bewasted.model.enums.RuoloAttore;
import it.poliba.twogood2bewasted.service.DemoImageFactory;
import it.poliba.twogood2bewasted.service.EprelRegistry;
import it.poliba.twogood2bewasted.service.NotificaSistema;
import it.poliba.twogood2bewasted.service.WorkflowOrchestrator;
import it.poliba.twogood2bewasted.storage.JsonUtil;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Server HTTP REST con autenticazione Bearer Token obbligatoria e controllo RBAC rigoroso.
 * Nessun fallback implicito: ogni endpoint protetto restituisce 401 senza sessione valida
 * e 403 se il ruolo autenticato non ha i permessi richiesti.
 */
public class WebServer {
    private static final int MAX_REQUEST_BYTES = 35 * 1024 * 1024;
    private static final int MAX_IMAGE_BYTES = 10 * 1024 * 1024;

    private final WorkflowOrchestrator orchestrator;
    private final Path webDir;
    private final int port;
    private final Map<String, String> sessions = new ConcurrentHashMap<>();
    private HttpServer server;
    private ExecutorService executor;

    public WebServer(WorkflowOrchestrator orchestrator, Path webDir, int port) {
        this.orchestrator = orchestrator;
        this.webDir = webDir;
        this.port = port;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        executor = Executors.newFixedThreadPool(8);
        server.setExecutor(executor);
        server.createContext("/api/", this::handleApi);
        server.createContext("/", this::handleStatic);
        server.start();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    public int getBoundPort() {
        return server != null ? server.getAddress().getPort() : port;
    }

    private void handleApi(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod().toUpperCase();
        String path = ex.getRequestURI().getPath();
        try {
            if (method.equals("OPTIONS")) {
                sendText(ex, 204, "", "text/plain");
                return;
            }

            // ---- Endpoint pubblici ----
            if (path.equals("/api/health") && method.equals("GET")) {
                sendJson(ex, 200, Map.of("status", "OK", "service", "2Good2BeWasted", "version", "1.1.0", "rbac", "STRICT"));
                return;
            }
            if (path.equals("/api/auth/login") && method.equals("POST")) {
                Map<String, Object> body = readJson(ex);
                Attore a = orchestrator.autentica(str(body, "username"), str(body, "password"));
                String token = UUID.randomUUID().toString();
                sessions.put(token, a.getUsername().toLowerCase());
                sendJson(ex, 200, Map.of("token", token, "user", userDto(a)));
                return;
            }
            if (path.equals("/api/auth/register") && method.equals("POST")) {
                // La registrazione pubblica crea SEMPRE account UTENTE (prevenzione privilege escalation)
                Map<String, Object> body = readJson(ex);
                Attore a = orchestrator.registraAttore(
                        str(body, "username"), str(body, "email"), str(body, "password"), RuoloAttore.UTENTE);
                String token = UUID.randomUUID().toString();
                sessions.put(token, a.getUsername().toLowerCase());
                sendJson(ex, 201, Map.of("token", token, "user", userDto(a)));
                return;
            }

            // ---- Tutti gli endpoint successivi richiedono Bearer Token valido (HTTP 401) ----
            Attore actor = authenticateRequest(ex);
            if (actor == null) {
                sendJson(ex, 401, Map.of("error", "Autenticazione richiesta: effettua il login."));
                return;
            }

            if (path.equals("/api/auth/me") && method.equals("GET")) {
                sendJson(ex, 200, Map.of("user", userDto(actor)));
                return;
            }
            if (path.equals("/api/auth/logout") && method.equals("POST")) {
                String token = extractToken(ex);
                if (token != null) sessions.remove(token);
                sendJson(ex, 200, Map.of("status", "LOGGED_OUT"));
                return;
            }

            // ---- Gestione utenti & ruoli (solo AMMINISTRATORE) ----
            if (path.equals("/api/auth/users") && method.equals("GET")) {
                requireRoles(actor, RuoloAttore.AMMINISTRATORE);
                List<Map<String, Object>> list = new ArrayList<>();
                for (Attore a : orchestrator.listAttori()) list.add(userDto(a));
                sendJson(ex, 200, list);
                return;
            }
            if (path.equals("/api/admin/roles") && method.equals("POST")) {
                requireRoles(actor, RuoloAttore.AMMINISTRATORE);
                Map<String, Object> body = readJson(ex);
                String tx = orchestrator.aggiornaRuoloUtente(
                        actor, str(body, "username"), RuoloAttore.valueOf(str(body, "ruolo")));
                sendJson(ex, 200, Map.of("status", "AGGIORNATO", "txSignature", tx));
                return;
            }
            if (path.equals("/api/admin/users") && method.equals("POST")) {
                requireRoles(actor, RuoloAttore.AMMINISTRATORE);
                Map<String, Object> body = readJson(ex);
                RuoloAttore ruolo = RuoloAttore.valueOf(str(body, "ruolo"));
                Attore created = orchestrator.registraAttore(
                        str(body, "username"), str(body, "email"), str(body, "password"), ruolo);
                sendJson(ex, 201, Map.of("user", userDto(created)));
                return;
            }

            // ---- Fase 1: Conferimento & DPP EPREL (solo UTENTE) ----
            if (path.equals("/api/dpp/presets") && method.equals("GET")) {
                requireRoles(actor, RuoloAttore.UTENTE);
                sendJson(ex, 200, EprelRegistry.listPresets());
                return;
            }
            if (path.equals("/api/dpp/parse-preview") && method.equals("POST")) {
                requireRoles(actor, RuoloAttore.UTENTE);
                Map<String, Object> body = readJson(ex);
                DigitalProductPassport dpp = DigitalProductPassport.daQrPayload(UUID.randomUUID(), str(body, "qrPayload"));
                sendJson(ex, 200, Map.of("valido", dpp.validaQRcode(), "dpp", dpp.toMap()));
                return;
            }
            if (path.equals("/api/devices/conferisci") && method.equals("POST")) {
                requireRoles(actor, RuoloAttore.UTENTE);
                Map<String, Object> body = readJson(ex);
                String qr = str(body, "qrPayload");
                Object qObj = body.get("questionario");
                String qJson = qObj instanceof String s ? s : JsonUtil.stringify(qObj);
                DispositivoAndroid dev = orchestrator.conferisciDispositivo(actor, qr, qJson);
                sendJson(ex, 201, dev.toMap());
                return;
            }

            // ---- Elenco dispositivi filtrato per utente ----
            if (path.equals("/api/devices") && method.equals("GET")) {
                List<Map<String, Object>> list = new ArrayList<>();
                for (DispositivoAndroid d : orchestrator.listDispositiviPerAttore(actor)) {
                    list.add(d.toMap());
                }
                sendJson(ex, 200, list);
                return;
            }

            // ---- Operazioni su singolo dispositivo ----
            if (path.startsWith("/api/devices/")) {
                String rest = path.substring("/api/devices/".length());
                String[] parts = rest.split("/");
                UUID id = UUID.fromString(parts[0]);

                if (parts.length == 1 && method.equals("GET")) {
                    sendJson(ex, 200, orchestrator.requireDispositivoVisibile(actor, id).toMap());
                    return;
                }
                String action = parts.length >= 2 ? parts[1] : "";
                switch (action) {
                    case "spedizione" -> {
                        requireRoles(actor, RuoloAttore.UTENTE);
                        DispositivoAndroid own = orchestrator.requireDispositivoVisibile(actor, id);
                        Map<String, Object> body = readJson(ex);
                        DispositivoAndroid d = orchestrator.registraSpedizione(actor, own.getCodiceUnivoco(), str(body, "corriere"), str(body, "tracking"));
                        sendJson(ex, 200, d.toMap());
                    }
                    case "ricezione" -> {
                        requireRoles(actor, RuoloAttore.OPERATORE);
                        DispositivoAndroid d = orchestrator.confermaRicezione(actor, id);
                        sendJson(ex, 200, d.toMap());
                    }
                    case "wiping" -> {
                        requireRoles(actor, RuoloAttore.OPERATORE);
                        Map<String, Object> body = readJson(ex);
                        int durata = intVal(body, "durataMinuti", 18);
                        boolean guasto = boolVal(body, "guastoHardware", false);
                        boolean residui = boolVal(body, "residuiDati", false);
                        int bad = intVal(body, "badSectors", 0);
                        CertificatoSanitizzazione cert = orchestrator.eseguiDataWipingECertifica(actor, id, durata, guasto, residui, bad);
                        sendJson(ex, 200, cert.toMap());
                    }
                    case "guasto-loop-b" -> {
                        requireRoles(actor, RuoloAttore.OPERATORE);
                        Map<String, Object> body = readJson(ex);
                        IndiceRiparabilita idx = orchestrator.instradaLoopBPerGuastoHardware(actor, id, str(body, "motivo"));
                        sendJson(ex, 200, Map.of(
                                "indice", idx.toMap(),
                                "dispositivo", orchestrator.requireDispositivo(id).toMap()
                        ));
                    }
                    case "cv-analisi" -> {
                        requireRoles(actor, RuoloAttore.OPERATORE);
                        Map<String, Object> body = readJson(ex);
                        Map<Componente, byte[]> images = buildImagesFromRequest(body);
                        Map<Componente, Float> hitl = buildHitlFromRequest(body);
                        IndiceRiparabilita idx = orchestrator.eseguiAnalisiCVeInstrada(actor, id, images, hitl);
                        sendJson(ex, 200, Map.of(
                                "indice", idx.toMap(),
                                "analisiCV", idx.getAnalisiCV().toMap(),
                                "dispositivo", orchestrator.requireDispositivo(id).toMap()
                        ));
                    }
                    case "completa-loop" -> {
                        requireRoles(actor, RuoloAttore.RICONDIZIONATORE_LOOP_A, RuoloAttore.RICICLATORE_LOOP_B);
                        DispositivoAndroid d = orchestrator.requireDispositivoVisibile(actor, id);
                        Map<String, Object> body = readJson(ex);
                        boolean esito = boolVal(body, "esitoPositivo", true);
                        String noteComposta = componiNoteLoop(body);
                        String tx = orchestrator.completaCicloLoop(actor, id, esito, noteComposta);
                        sendJson(ex, 200, Map.of("txSignature", tx, "dispositivo", d.toMap()));
                    }
                    case "verifica-integrita" -> {
                        requireRoles(actor, RuoloAttore.UTENTE, RuoloAttore.OPERATORE, RuoloAttore.AMMINISTRATORE);
                        orchestrator.requireDispositivoVisibile(actor, id);
                        Map<String, Object> v = orchestrator.verificaIntegritaCertificato(id);
                        sendJson(ex, 200, v);
                    }
                    case "demo-tamper" -> {
                        requireRoles(actor, RuoloAttore.AMMINISTRATORE);
                        orchestrator.simulaManomissioneCertificato(id);
                        sendJson(ex, 200, Map.of("status", "MANOMISSIONE_SIMULATA", "codiceUnivoco", id.toString()));
                    }
                    case "image" -> {
                        // Le foto diagnostiche interne non sono esposte all'UTENTE finale
                        requireRoles(actor, RuoloAttore.OPERATORE, RuoloAttore.RICONDIZIONATORE_LOOP_A,
                                RuoloAttore.RICICLATORE_LOOP_B, RuoloAttore.AMMINISTRATORE);
                        DispositivoAndroid dev = orchestrator.requireDispositivoVisibile(actor, id);
                        if (parts.length < 3) {
                            sendJson(ex, 400, Map.of("error", "Specificare componente"));
                            return;
                        }
                        Componente comp = Componente.valueOf(parts[2].toUpperCase());
                        byte[] imgBytes = dev.getImmagineComponente(comp);
                        if (imgBytes == null) {
                            sendJson(ex, 404, Map.of("error", "Immagine non disponibile"));
                            return;
                        }
                        ex.getResponseHeaders().set("Content-Type", detectImageMimeType(imgBytes));
                        ex.sendResponseHeaders(200, imgBytes.length);
                        try (OutputStream os = ex.getResponseBody()) {
                            os.write(imgBytes);
                        }
                    }
                    default -> sendJson(ex, 404, Map.of("error", "Endpoint dispositivo non trovato: " + path));
                }
                return;
            }

            // ---- Explorer infrastruttura (RF-04, RF-13, CU-15) ----
            if (path.equals("/api/explorer/solana") && method.equals("GET")) {
                requireRoles(actor, RuoloAttore.AMMINISTRATORE, RuoloAttore.OPERATORE);
                sendJson(ex, 200, orchestrator.getSolanaLedger().getExplorerSnapshot());
                return;
            }
            if (path.equals("/api/explorer/ipfs") && method.equals("GET")) {
                requireRoles(actor, RuoloAttore.OPERATORE, RuoloAttore.AMMINISTRATORE);
                List<Map<String, Object>> metaList = orchestrator.getIpfsRepo().listObjectsMetadata();
                enrichIpfsMetadata(metaList);
                sendJson(ex, 200, metaList);
                return;
            }
            if (path.startsWith("/api/explorer/ipfs/") && method.equals("GET")) {
                requireRoles(actor, RuoloAttore.OPERATORE, RuoloAttore.AMMINISTRATORE);
                String cid = path.substring("/api/explorer/ipfs/".length()).trim();
                if (cid.isBlank() || cid.contains("/") || cid.contains("..")) {
                    sendJson(ex, 400, Map.of("error", "CID IPFS non valido"));
                    return;
                }
                byte[] fileBytes = orchestrator.getIpfsRepo().recuperaFile(cid);
                if (fileBytes == null) {
                    sendJson(ex, 404, Map.of("error", "Oggetto IPFS non trovato: " + cid));
                    return;
                }
                String mime = orchestrator.getIpfsRepo().getMimeType(cid);
                String contentType = mime.equals("application/json") ? "application/json; charset=UTF-8" : mime;
                boolean download = isQueryFlagTrue(ex, "download");
                String ext = mimeToExtension(mime);
                String disposition = download ? "attachment; filename=\"" + cid + ext + "\"" : "inline; filename=\"" + cid + ext + "\"";
                ex.getResponseHeaders().set("Content-Type", contentType);
                ex.getResponseHeaders().set("Content-Disposition", disposition);
                ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
                ex.sendResponseHeaders(200, fileBytes.length);
                try (OutputStream os = ex.getResponseBody()) {
                    os.write(fileBytes);
                }
                return;
            }
            if (path.equals("/api/explorer/postgres") && method.equals("GET")) {
                requireRoles(actor, RuoloAttore.OPERATORE, RuoloAttore.AMMINISTRATORE);
                sendJson(ex, 200, orchestrator.getPostgresRepo().getExplorerSnapshot());
                return;
            }

            // ---- Notifiche filtrate per ruolo/utente ----
            if (path.equals("/api/notifications") && method.equals("GET")) {
                List<Map<String, Object>> out = new ArrayList<>();
                for (NotificaSistema n : orchestrator.listNotifichePerAttore(actor)) {
                    out.add(n.toMap());
                }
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

    private void mergeCidAssociation(
            Map<String, Map<String, Object>> cidIndex,
            String cid,
            DispositivoAndroid d,
            String componente,
            Integer componenteOrdine,
            String etichetta) {
        String modello = d.getModello();
        String eprel = d.getDpp() != null ? d.getDpp().getNumeroRegistrazioneEPREL() : null;
        String devId = d.getCodiceUnivoco().toString();
        String stato = d.getStato().name();

        Map<String, Object> existing = cidIndex.get(cid);
        if (existing == null) {
            Map<String, Object> info = new LinkedHashMap<>();
            info.put("codiceUnivoco", devId);
            info.put("dispositivoModello", modello);
            if (eprel != null && !eprel.isBlank()) {
                info.put("dispositivoEprel", eprel);
            }
            info.put("dispositivoStato", stato);
            if (componente != null) {
                info.put("componente", componente);
            }
            if (componenteOrdine != null) {
                info.put("componenteOrdine", componenteOrdine);
            }
            info.put("etichetta", etichetta);
            cidIndex.put(cid, info);
        } else {
            String prevMod = String.valueOf(existing.get("dispositivoModello"));
            if (!prevMod.contains(modello)) {
                existing.put("dispositivoModello", prevMod + ", " + modello);
            }
        }
    }

    private void enrichIpfsMetadata(List<Map<String, Object>> metaList) {
        Map<String, Map<String, Object>> cidIndex = new LinkedHashMap<>();
        List<Componente> ordine = Componente.ordineStandard();
        for (DispositivoAndroid d : orchestrator.listDispositivi()) {
            if (d.getCertificatoSanitizzazione() != null && d.getCertificatoSanitizzazione().getCidIPFSCertificato() != null) {
                int min = d.getCertificatoSanitizzazione().getDurataMinuti();
                String certLabel = d.getCertificatoSanitizzazione().isDistruzioneFisica()
                        ? "Certificato NIST SP 800-88 Destroy (Distruzione Fisica)"
                        : "Certificato NIST SP 800-88 (" + min + " min)";
                mergeCidAssociation(cidIndex,
                        d.getCertificatoSanitizzazione().getCidIPFSCertificato(),
                        d,
                        null,
                        null,
                        certLabel);
            }
            if (d.getAnalisiComputerVision() != null && d.getAnalisiComputerVision().getCidIPFSImmagini() != null) {
                mergeCidAssociation(cidIndex,
                        d.getAnalisiComputerVision().getCidIPFSImmagini(),
                        d,
                        null,
                        null,
                        "Bundle 6 Immagini CV + Report");
            } else {
                PdaRecord pdaRec = orchestrator.getScWasteManagement().leggiStatoPDA(d.getCodiceUnivoco().toString());
                if (pdaRec != null && pdaRec.getIpfsImgCid() != null) {
                    mergeCidAssociation(cidIndex,
                            pdaRec.getIpfsImgCid(),
                            d,
                            null,
                            null,
                            "Report Guasto Hardware → Loop B");
                }
            }
            for (int i = 0; i < ordine.size(); i++) {
                Componente c = ordine.get(i);
                byte[] img = d.getImmagineComponente(c);
                if (img != null && img.length > 0) {
                    String imgCid = orchestrator.getIpfsRepo().calcolaCID(img);
                    mergeCidAssociation(cidIndex,
                            imgCid,
                            d,
                            c.name(),
                            i,
                            "Immagine CV — " + c.name());
                }
            }
        }
        for (Map<String, Object> m : metaList) {
            String cid = String.valueOf(m.get("cid"));
            Map<String, Object> extra = cidIndex.get(cid);
            if (extra != null) {
                m.putAll(extra);
            }
        }
        // Ordina per telefono -> CERTIFICATO -> BUNDLE_CV -> IMMAGINE_CV (ordine componenti standard)
        metaList.sort((a, b) -> {
            String ma = a.get("dispositivoModello") != null ? String.valueOf(a.get("dispositivoModello")) : "zzz";
            String mb = b.get("dispositivoModello") != null ? String.valueOf(b.get("dispositivoModello")) : "zzz";
            int cm = ma.compareToIgnoreCase(mb);
            if (cm != 0) return cm;
            int oa = ipfsCatSortRank(String.valueOf(a.get("categoria")));
            int ob = ipfsCatSortRank(String.valueOf(b.get("categoria")));
            if (oa != ob) return Integer.compare(oa, ob);
            int pa = a.get("componenteOrdine") instanceof Number n ? n.intValue() : 99;
            int pb = b.get("componenteOrdine") instanceof Number n ? n.intValue() : 99;
            if (pa != pb) return Integer.compare(pa, pb);
            return String.valueOf(a.get("cid")).compareTo(String.valueOf(b.get("cid")));
        });
    }

    private static int ipfsCatSortRank(String cat) {
        return switch (cat) {
            case "CERTIFICATO" -> 0;
            case "BUNDLE_CV" -> 1;
            case "IMMAGINE_CV" -> 2;
            default -> 3;
        };
    }

    private boolean isQueryFlagTrue(HttpExchange ex, String paramName) {
        String query = ex.getRequestURI().getRawQuery();
        if (query == null || query.isBlank()) return false;
        for (String pair : query.split("&")) {
            if (pair.equals(paramName + "=1") || pair.equalsIgnoreCase(paramName + "=true")) {
                return true;
            }
        }
        return false;
    }

    private String mimeToExtension(String mime) {
        if (mime == null) return ".bin";
        return switch (mime) {
            case "image/png" -> ".png";
            case "image/jpeg" -> ".jpg";
            case "image/gif" -> ".gif";
            case "image/webp" -> ".webp";
            case "image/bmp" -> ".bmp";
            case "application/json" -> ".json";
            default -> ".bin";
        };
    }

    private String componiNoteLoop(Map<String, Object> body) {
        String note = str(body, "note");
        List<String> extra = new ArrayList<>();
        if (body.get("componentiSostituiti") instanceof List<?> compList && !compList.isEmpty()) {
            extra.add("Componenti sostituiti: " + String.join(", ", compList.stream().map(String::valueOf).toList()));
        }
        if (body.get("materieRecuperate") instanceof List<?> matList && !matList.isEmpty()) {
            extra.add("Materie prime recuperate: " + String.join(", ", matList.stream().map(String::valueOf).toList()));
        }
        if (extra.isEmpty()) return note;
        String prefix = String.join(" | ", extra);
        return note.isBlank() ? prefix : prefix + " — " + note;
    }

    private void requireRoles(Attore actor, RuoloAttore... allowed) {
        Set<RuoloAttore> set = Set.of(allowed);
        if (!set.contains(actor.getRuolo())) {
            throw new SecurityException("Accesso negato: il ruolo " + actor.getRuolo()
                    + " non è autorizzato per questa operazione.");
        }
    }

    private Attore authenticateRequest(HttpExchange ex) {
        String token = extractToken(ex);
        if (token == null || token.isBlank()) return null;
        String username = sessions.get(token);
        if (username == null) return null;
        return orchestrator.getAttore(username);
    }

    private String extractToken(HttpExchange ex) {
        String auth = ex.getRequestHeaders().getFirst("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            return auth.substring(7).trim();
        }
        // Fallback query param SOLO per i tag <img src="/api/devices/{id}/image/... ?token=...">
        String query = ex.getRequestURI().getRawQuery();
        if (query != null && !query.isBlank()) {
            for (String pair : query.split("&")) {
                if (pair.startsWith("token=")) {
                    return URLDecoder.decode(pair.substring(6), StandardCharsets.UTF_8);
                }
            }
        }
        return null;
    }

    public static String detectImageMimeType(byte[] data) {
        if (data == null || data.length < 4) {
            return "image/png";
        }
        if ((data[0] & 0xFF) == 0x89 && (data[1] & 0xFF) == 0x50
                && (data[2] & 0xFF) == 0x4E && (data[3] & 0xFF) == 0x47) {
            return "image/png";
        }
        if ((data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8
                && (data[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (data[0] == 'G' && data[1] == 'I' && data[2] == 'F' && data[3] == '8') {
            return "image/gif";
        }
        if (data[0] == 'B' && data[1] == 'M') {
            return "image/bmp";
        }
        if (data.length >= 12
                && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
            return "image/webp";
        }
        return "image/png";
    }

    private Map<Componente, byte[]> buildImagesFromRequest(Map<String, Object> body) {
        String mode = str(body, "mode");        //UPLOAD o PRESET
        boolean fillMissing = boolVal(body, "fillMissingWithDemo", false);
        Object b64Obj = body.get("imagesBase64");
        boolean hasUploadedMap = b64Obj instanceof Map<?, ?> m && !m.isEmpty();

        if (hasUploadedMap || "UPLOAD".equalsIgnoreCase(mode)) {
            Map<?, ?> b64Map = b64Obj instanceof Map<?, ?> m ? m : Map.of();
            Map<Componente, byte[]> out = new EnumMap<>(Componente.class);
            List<String> missing = new ArrayList<>();

            for (Componente c : Componente.ordineStandard()) {
                Object val = b64Map.get(c.name());
                if (val instanceof String s && !s.isBlank()) {
                    String pure = s.contains(",") ? s.substring(s.indexOf(',') + 1) : s;
                    pure = pure.replaceAll("\\s+", "");
                    byte[] decoded;
                    try {
                        decoded = Base64.getDecoder().decode(pure);
                    } catch (IllegalArgumentException e) {
                        throw new IllegalArgumentException("Immagine Base64 non valida per componente " + c.name());
                    }
                    if (decoded.length == 0 || decoded.length > MAX_IMAGE_BYTES) {
                        throw new IllegalArgumentException("Dimensione immagine non valida per componente " + c.name()
                                + " (consentito 1 B – 10 MB).");
                    }
                    out.put(c, decoded);
                } else {
                    missing.add(c.name());
                }
            }

            if (!missing.isEmpty()) {
                if (fillMissing && !out.isEmpty()) {
                    String preset = str(body, "preset");
                    Map<Componente, byte[]> fallback = preset.isBlank()
                            ? DemoImageFactory.generaSetCompleto(DemoImageFactory.LivelloDanno.INTEGRO, Map.of())
                            : generaImmaginiDaPreset(body);
                    for (Componente c : Componente.ordineStandard()) {
                        out.putIfAbsent(c, fallback.get(c));
                    }
                } else {
                    throw new IllegalArgumentException("Immagini mancanti per: " + String.join(", ", missing)
                            + " (CU-14 2a: richieste tutte e 6 le componenti).");
                }
            }
            return out;
        }

        return generaImmaginiDaPreset(body);
    }

    private Map<Componente, byte[]> generaImmaginiDaPreset(Map<String, Object> body) {    //Preset per demo o test automatici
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
            byte[] rawBytes = is.readNBytes(MAX_REQUEST_BYTES + 1);
            if (rawBytes.length > MAX_REQUEST_BYTES) {
                throw new IllegalArgumentException("Payload richiesta troppo grande (limite 35 MB).");
            }
            String raw = new String(rawBytes, StandardCharsets.UTF_8);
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
        ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization");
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
