package it.poliba.twogood2bewasted.model;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Spedizione del dispositivo Android verso lo stabilimento 2Good2BeWasted (RF-21, RF-22, CU-07, CU-08).
 */
public class Spedizione {
    public static final String INDIRIZZO_HUB_DEFAULT = "2Good2BeWasted Hub S.r.l., Via Orabona 4, 70125 Bari (BA), Italia";
    public static final Set<String> CORRIERI_SUPPORTATI = Set.of("DHL", "UPS", "GLS", "BRT", "POSTE_ITALIANE", "FEDEX");

    private UUID idSpedizione;
    private String corriere;
    private String numeroTracking;
    private String indirizzoAzienda;
    private String statoConsegna;
    private long dataInvio;

    public Spedizione() {
        this.idSpedizione = UUID.randomUUID();
        this.indirizzoAzienda = INDIRIZZO_HUB_DEFAULT;
        this.statoConsegna = "IN_ATTESA_SPEDIZIONE";
    }

    public void registraSpedizione(String tracking, String vettore) {
        if (vettore == null || vettore.isBlank()) {
            throw new IllegalArgumentException("Corriere obbligatorio");
        }
        String normVettore = vettore.trim().toUpperCase().replace(' ', '_');
        if (!CORRIERI_SUPPORTATI.contains(normVettore)) {
            throw new IllegalArgumentException("Corriere non supportato: " + vettore + ". Supportati: " + CORRIERI_SUPPORTATI);
        }
        String normTracking = tracking == null ? "" : tracking.trim().toUpperCase();
        if (!normTracking.matches("^[A-Z0-9\\-]{8,30}$")) {
            throw new IllegalArgumentException("Numero di tracking non valido per " + normVettore + " (atteso alfanumerico 8-30 caratteri)");
        }
        this.corriere = normVettore;
        this.numeroTracking = normTracking;
        this.dataInvio = System.currentTimeMillis();
        this.statoConsegna = "SPEDITO_IN_TRANSITO";
    }

    public String verificaTracking() {
        if (numeroTracking == null || numeroTracking.isBlank()) {
            return "NESSUN_TRACKING";
        }
        return statoConsegna;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("idSpedizione", idSpedizione.toString());
        m.put("corriere", corriere);
        m.put("numeroTracking", numeroTracking);
        m.put("indirizzoAzienda", indirizzoAzienda);
        m.put("statoConsegna", statoConsegna);
        m.put("dataInvio", dataInvio);
        return m;
    }

    public static Spedizione fromMap(Map<String, Object> m) {
        Spedizione s = new Spedizione();
        if (m.get("idSpedizione") instanceof String id && !id.isBlank()) {
            s.idSpedizione = UUID.fromString(id);
        }
        if (m.get("corriere") instanceof String c) s.corriere = c;
        if (m.get("numeroTracking") instanceof String t) s.numeroTracking = t;
        if (m.get("indirizzoAzienda") instanceof String addr && !addr.isBlank()) s.indirizzoAzienda = addr;
        if (m.get("statoConsegna") instanceof String st && !st.isBlank()) s.statoConsegna = st;
        if (m.get("dataInvio") instanceof Number n) s.dataInvio = n.longValue();
        return s;
    }

    public UUID getIdSpedizione() { return idSpedizione; }
    public String getCorriere() { return corriere; }
    public String getNumeroTracking() { return numeroTracking; }
    public String getIndirizzoAzienda() { return indirizzoAzienda; }
    public String getStatoConsegna() { return statoConsegna; }
    public void setStatoConsegna(String statoConsegna) { this.statoConsegna = statoConsegna; }
    public long getDataInvio() { return dataInvio; }
}
