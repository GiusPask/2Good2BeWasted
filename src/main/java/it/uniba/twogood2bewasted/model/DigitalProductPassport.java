package it.uniba.twogood2bewasted.model;

import it.uniba.twogood2bewasted.storage.JsonUtil;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Digital Product Passport conforme al Regolamento (UE) 2023/1669 e ESPR (RF-02, RF-03, CU-04, CU-05).
 */
public class DigitalProductPassport {
    private UUID uuid;
    private String titolo;
    private Float indiceUE;
    private String statoPubblicazione;
    private long createdAt;
    private long updatedAt;
    private String marca;
    private String modello;
    private int annoProduzione;
    private String rawQrPayload;

    public DigitalProductPassport() {}

    public DigitalProductPassport(
            UUID uuid,
            String titolo,
            String marca,
            String modello,
            int annoProduzione,
            float indiceUE,
            String statoPubblicazione,
            String rawQrPayload) {
        this.uuid = uuid != null ? uuid : UUID.randomUUID();
        this.titolo = titolo;
        this.marca = marca;
        this.modello = modello;
        this.annoProduzione = annoProduzione;
        this.indiceUE = indiceUE;
        this.statoPubblicazione = statoPubblicazione != null ? statoPubblicazione : "PUBBLICATO";
        long now = System.currentTimeMillis();
        this.createdAt = now;
        this.updatedAt = now;
        this.rawQrPayload = rawQrPayload;
    }

    public Float estraiIndice() {
        if (indiceUE == null) {
            throw new IllegalStateException("Indice UE non disponibile nel DPP");
        }
        return indiceUE;
    }

    public boolean validaQRcode() {
        if (indiceUE == null || indiceUE < 1.00f || indiceUE > 5.00f) {
            return false;
        }
        if (titolo == null || titolo.isBlank()) {
            return false;
        }
        return uuid != null && statoPubblicazione != null && !statoPubblicazione.isBlank();
    }

    /**
     * Decodifica una tupla QR DPP in formato JSON oppure pipe-delimited:
     * DPP|<titolo>|<marca>|<modello>|<anno>|<indiceUE>|<stato>
     */
    public static DigitalProductPassport daQrPayload(UUID uuidPratica, String qrPayload) {
        if (qrPayload == null || qrPayload.isBlank()) {
            throw new IllegalArgumentException("QR code vuoto o non leggibile");
        }
        String trimmed = qrPayload.trim();
        if (trimmed.startsWith("{")) {
            Map<String, Object> m = JsonUtil.parseObject(trimmed);
            if (!m.containsKey("indiceUE") || !m.containsKey("titolo")) {
                throw new IllegalArgumentException("QR code DPP JSON privo di campi obbligatori (titolo, indiceUE)");
            }
            float idx = ((Number) m.get("indiceUE")).floatValue();
            if (idx < 1.00f || idx > 5.00f) {
                throw new IllegalArgumentException("Indice UE fuori intervallo ESPR [1.00, 5.00]: " + idx);
            }
            String titolo = String.valueOf(m.get("titolo"));
            String marca = String.valueOf(m.getOrDefault("marca", "Android"));
            String modello = String.valueOf(m.getOrDefault("modello", titolo));
            int anno = m.get("annoProduzione") instanceof Number n ? n.intValue() : 2024;
            String stato = String.valueOf(m.getOrDefault("statoPubblicazione", "PUBBLICATO"));
            return new DigitalProductPassport(uuidPratica, titolo, marca, modello, anno, idx, stato, trimmed);
        } else if (trimmed.startsWith("DPP|")) {
            String[] parts = trimmed.split("\\|");
            if (parts.length < 6) {
                throw new IllegalArgumentException("Formato QR DPP|... incompleto");
            }
            float idx = Float.parseFloat(parts[5].replace(',', '.'));
            if (idx < 1.00f || idx > 5.00f) {
                throw new IllegalArgumentException("Indice UE fuori intervallo ESPR [1.00, 5.00]: " + idx);
            }
            String stato = parts.length >= 7 ? parts[6] : "PUBBLICATO";
            return new DigitalProductPassport(
                    uuidPratica,
                    parts[1],
                    parts[2],
                    parts[3],
                    Integer.parseInt(parts[4]),
                    idx,
                    stato,
                    trimmed
            );
        } else {
            throw new IllegalArgumentException("Formato QR code DPP non riconosciuto o illeggibile");
        }
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("uuid", uuid != null ? uuid.toString() : null);
        m.put("titolo", titolo);
        m.put("marca", marca);
        m.put("modello", modello);
        m.put("annoProduzione", annoProduzione);
        m.put("indiceUE", indiceUE);
        m.put("statoPubblicazione", statoPubblicazione);
        m.put("createdAt", createdAt);
        m.put("updatedAt", updatedAt);
        m.put("rawQrPayload", rawQrPayload);
        return m;
    }

    public static DigitalProductPassport fromMap(Map<String, Object> m) {
        DigitalProductPassport d = new DigitalProductPassport();
        Object u = m.get("uuid");
        if (u instanceof String s) d.uuid = UUID.fromString(s);
        d.titolo = (String) m.get("titolo");
        d.marca = (String) m.getOrDefault("marca", "Android");
        d.modello = (String) m.getOrDefault("modello", d.titolo);
        if (m.get("annoProduzione") instanceof Number n) d.annoProduzione = n.intValue();
        if (m.get("indiceUE") instanceof Number n) d.indiceUE = n.floatValue();
        d.statoPubblicazione = (String) m.getOrDefault("statoPubblicazione", "PUBBLICATO");
        if (m.get("createdAt") instanceof Number n) d.createdAt = n.longValue();
        if (m.get("updatedAt") instanceof Number n) d.updatedAt = n.longValue();
        d.rawQrPayload = (String) m.get("rawQrPayload");
        return d;
    }

    public UUID getUuid() { return uuid; }
    public String getTitolo() { return titolo; }
    public Float getIndiceUE() { return indiceUE; }
    public String getStatoPubblicazione() { return statoPubblicazione; }
    public long getCreatedAt() { return createdAt; }
    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }
    public String getMarca() { return marca; }
    public String getModello() { return modello; }
    public int getAnnoProduzione() { return annoProduzione; }
    public String getRawQrPayload() { return rawQrPayload; }
}
