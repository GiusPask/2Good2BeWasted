package it.poliba.twogood2bewasted.storage;

import it.poliba.twogood2bewasted.crypto.Base58;
import it.poliba.twogood2bewasted.crypto.ServizioCrittografia;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Content-addressed storage IPFS persistente su disco (RF-08, RF-12, RF-13).
 * Calcola CID deterministici nel formato Qm + Base58(SHA-256).
 */
public class RepositoryIPFS {
    private final ServizioCrittografia crypto;
    private final Path baseDir;
    private final List<byte[]> listaFile = new ArrayList<>();
    private final Map<String, byte[]> store = new ConcurrentHashMap<>();
    private final Map<String, String> mimeTypes = new ConcurrentHashMap<>();
    private final Map<UUID, String> certIdToCid = new ConcurrentHashMap<>();

    public RepositoryIPFS(ServizioCrittografia crypto, Path baseDir) {
        this.crypto = crypto;
        this.baseDir = baseDir;
        initFromDisk();
    }

    public String calcolaCID(byte[] dati) {
        String shaHex = crypto.calcolaHashSHA256(dati);
        byte[] shaBytes = HexFormat.of().parseHex(shaHex);
        // Prefisso multihash SHA-256 (0x12, 0x20) standard CIDv0 Base58
        byte[] multihash = new byte[2 + shaBytes.length];
        multihash[0] = 0x12;
        multihash[1] = 0x20;
        System.arraycopy(shaBytes, 0, multihash, 2, shaBytes.length);
        return Base58.encode(multihash);
    }

    public synchronized String caricaFile(byte[] dati) {
        return caricaFile(dati, "application/octet-stream");
    }

    public synchronized String caricaFile(byte[] dati, String mimeType) {
        if (dati == null || dati.length == 0) {
            throw new IllegalArgumentException("Impossibile caricare un file vuoto su IPFS");
        }
        String cid = calcolaCID(dati);
        store.put(cid, dati.clone());
        mimeTypes.put(cid, mimeType);
        listaFile.add(dati.clone());
        writeToDisk(cid, dati);
        return cid;
    }

    public synchronized String caricaCertificato(UUID idCertificato, byte[] dati) {
        String cid = caricaFile(dati, "application/json");
        certIdToCid.put(idCertificato, cid);
        persistMeta();
        return cid;
    }

    /**
     * Archivia il bundle ordinato delle 6 immagini CV (e report JSON) restituendo il CID radice.
     */
    public synchronized String caricaBundleImmagini(List<byte[]> immagini, List<String> nomiComponenti, String reportJson) {
        Map<String, Object> bundle = new LinkedHashMap<>();
        bundle.put("timestamp", System.currentTimeMillis());
        bundle.put("componenti", nomiComponenti);
        List<String> encodedImages = new ArrayList<>();
        List<String> itemCids = new ArrayList<>();
        for (byte[] img : immagini) {
            String itemCid = caricaFile(img, detectImageMimeType(img));
            itemCids.add(itemCid);
            encodedImages.add(Base64.getEncoder().encodeToString(img));
        }
        bundle.put("itemCids", itemCids);
        bundle.put("imagesBase64", encodedImages);
        bundle.put("reportCV", reportJson);
        byte[] payload = JsonUtil.stringify(bundle).getBytes(StandardCharsets.UTF_8);
        return caricaFile(payload, "application/json");
    }

    private static String detectImageMimeType(byte[] data) {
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

    public byte[] recuperaFile(String cid) {
        byte[] data = store.get(cid);
        if (data != null) {
            return data.clone();
        }
        Path p = baseDir.resolve(cid + ".bin");
        if (Files.exists(p)) {
            try {
                byte[] loaded = Files.readAllBytes(p);
                store.put(cid, loaded);
                return loaded.clone();
            } catch (IOException e) {
                throw new IllegalStateException("Errore lettura CID IPFS: " + cid, e);
            }
        }
        return null;
    }

    public byte[] recuperaCertificato(UUID idCertificato) {
        String cid = certIdToCid.get(idCertificato);
        return cid != null ? recuperaFile(cid) : null;
    }

    @SuppressWarnings("unchecked")
    public List<byte[]> recuperaBundleImmagini(String bundleCid) {
        byte[] raw = recuperaFile(bundleCid);
        if (raw == null) return List.of();
        Map<String, Object> bundle = JsonUtil.parseObject(new String(raw, StandardCharsets.UTF_8));
        List<Object> b64List = (List<Object>) bundle.get("imagesBase64");
        List<byte[]> out = new ArrayList<>();
        if (b64List != null) {
            for (Object item : b64List) {
                out.add(Base64.getDecoder().decode((String) item));
            }
        }
        return out;
    }

    /**
     * Simula una manomissione off-chain (usato SOLO in test e demo Tamper Detection per CU-20 scenario 4a).
     */
    public synchronized void simulaManomissioneOffChain(String cid, byte[] nuoviDatiAlterati) {
        if (!store.containsKey(cid) && !Files.exists(baseDir.resolve(cid + ".bin"))) {
            throw new IllegalArgumentException("CID non trovato su IPFS: " + cid);
        }
        store.put(cid, nuoviDatiAlterati.clone());
        writeToDisk(cid, nuoviDatiAlterati);
    }

    public List<byte[]> getListaFile() {
        return new ArrayList<>(listaFile);
    }

    public Path getBaseDir() {
        return baseDir;
    }

    public String getMimeType(String cid) {
        String stored = mimeTypes.get(cid);
        if (stored != null && !stored.isBlank() && !"application/octet-stream".equals(stored)) {
            return stored;
        }
        byte[] data = recuperaFile(cid);
        if (data == null || data.length == 0) {
            return stored != null ? stored : "application/octet-stream";
        }
        String detectedImg = detectImageMimeTypeStrict(data);
        if (detectedImg != null) {
            return detectedImg;
        }
        int i = 0;
        while (i < data.length && (data[i] == ' ' || data[i] == '\n' || data[i] == '\r' || data[i] == '\t')) {
            i++;
        }
        if (i < data.length && (data[i] == '{' || data[i] == '[')) {
            return "application/json";
        }
        return stored != null ? stored : "application/octet-stream";
    }

    public String getCategoriaOggetto(String cid) {
        String mime = getMimeType(cid);
        if (mime.startsWith("image/")) {
            return "IMMAGINE_CV";
        }
        if (certIdToCid.containsValue(cid)) {
            return "CERTIFICATO";
        }
        if ("application/json".equals(mime)) {
            byte[] data = recuperaFile(cid);
            if (data != null) {
                String txt = new String(data, StandardCharsets.UTF_8);
                if (txt.contains("\"imagesBase64\"")) {
                    return "BUNDLE_CV";
                }
                if (txt.contains("\"idCertificato\"") || txt.contains("\"standard\":\"NIST SP 800-88\"") || txt.contains("NIST SP 800-88")) {
                    return "CERTIFICATO";
                }
            }
        }
        return "DATI";
    }

    public static String getCategoriaLabel(String categoria) {
        if (categoria == null) return "Dati";
        return switch (categoria) {
            case "CERTIFICATO" -> "Certificato Sanitizzazione";
            case "IMMAGINE_CV" -> "Immagine CV";
            case "BUNDLE_CV" -> "Bundle Immagini CV";
            default -> "Dati";
        };
    }

    private static String detectImageMimeTypeStrict(byte[] data) {
        if (data == null || data.length < 4) return null;
        if ((data[0] & 0xFF) == 0x89 && (data[1] & 0xFF) == 0x50
                && (data[2] & 0xFF) == 0x4E && (data[3] & 0xFF) == 0x47) return "image/png";
        if ((data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8
                && (data[2] & 0xFF) == 0xFF) return "image/jpeg";
        if (data[0] == 'G' && data[1] == 'I' && data[2] == 'F' && data[3] == '8') return "image/gif";
        if (data[0] == 'B' && data[1] == 'M') return "image/bmp";
        if (data.length >= 12
                && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') return "image/webp";
        return null;
    }

    private static int categoriaOrder(String cat) {
        return switch (cat) {
            case "CERTIFICATO" -> 0;
            case "BUNDLE_CV" -> 1;
            case "IMMAGINE_CV" -> 2;
            default -> 3;
        };
    }

    public List<Map<String, Object>> listObjectsMetadata() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map.Entry<String, byte[]> e : store.entrySet()) {
            String cid = e.getKey();
            byte[] data = e.getValue();
            String categoria = getCategoriaOggetto(cid);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("cid", cid);
            m.put("sizeBytes", data.length);
            m.put("mimeType", getMimeType(cid));
            m.put("categoria", categoria);
            m.put("categoriaLabel", getCategoriaLabel(categoria));
            m.put("sha256Current", crypto.calcolaHashSHA256(data));
            out.add(m);
        }
        out.sort((a, b) -> {
            int c = Integer.compare(categoriaOrder((String) a.get("categoria")), categoriaOrder((String) b.get("categoria")));
            if (c != 0) return c;
            return String.valueOf(a.get("cid")).compareTo(String.valueOf(b.get("cid")));
        });
        return out;
    }

    private void writeToDisk(String cid, byte[] dati) {
        if (baseDir == null) return;
        try {
            Files.createDirectories(baseDir);
            Files.write(baseDir.resolve(cid + ".bin"), dati);
            persistMeta();
        } catch (IOException e) {
            throw new IllegalStateException("Errore salvataggio file IPFS " + cid, e);
        }
    }

    private void persistMeta() {
        if (baseDir == null) return;
        try {
            Files.createDirectories(baseDir);
            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("mimeTypes", mimeTypes);
            Map<String, String> certMap = new LinkedHashMap<>();
            for (Map.Entry<UUID, String> e : certIdToCid.entrySet()) {
                certMap.put(e.getKey().toString(), e.getValue());
            }
            meta.put("certIdToCid", certMap);
            Files.writeString(baseDir.resolve("_metadata.json"), JsonUtil.prettyPrint(meta), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Errore salvataggio metadata IPFS", e);
        }
    }

    @SuppressWarnings("unchecked")
    private void initFromDisk() {
        if (baseDir == null || !Files.exists(baseDir)) return;
        try (var stream = Files.list(baseDir)) {
            stream.filter(p -> p.toString().endsWith(".bin")).forEach(p -> {
                String name = p.getFileName().toString();
                String cid = name.substring(0, name.length() - 4);
                try {
                    byte[] bytes = Files.readAllBytes(p);
                    store.put(cid, bytes);
                    listaFile.add(bytes);
                } catch (IOException ignored) {}
            });
            Path metaPath = baseDir.resolve("_metadata.json");
            if (Files.exists(metaPath)) {
                Map<String, Object> meta = JsonUtil.parseObject(Files.readString(metaPath, StandardCharsets.UTF_8));
                Object mt = meta.get("mimeTypes");
                if (mt instanceof Map<?, ?> m) {
                    m.forEach((k, v) -> mimeTypes.put(String.valueOf(k), String.valueOf(v)));
                }
                Object cm = meta.get("certIdToCid");
                if (cm instanceof Map<?, ?> m) {
                    m.forEach((k, v) -> certIdToCid.put(UUID.fromString(String.valueOf(k)), String.valueOf(v)));
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Errore inizializzazione repository IPFS", e);
        }
    }
}
