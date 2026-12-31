package it.poliba.twogood2bewasted.model;

import it.poliba.twogood2bewasted.storage.JsonUtil;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Certificato di sanitizzazione conforme a NIST SP 800-88 e Art. 17 GDPR (RF-10, RF-11, RNF-02, RNF-05).
 * NON contiene mai dati personali in chiaro (email, username, password, nome, IMEI).
 */
public class CertificatoSanitizzazione {
    public static final int SOGLIA_MAX_MINUTI_RNF02 = 30;

    private UUID idCertificato;
    private UUID codiceUnivocoDispositivo;
    private String standard = "NIST SP 800-88";
    private String metodo = "Crypto-Erase + Single-Pass Overwrite (Purge)";
    private String cidIPFSCertificato;
    private String hashSHA256Certificato;
    private long dataEsecuzione;
    private int durataMinuti = 18;  // Durata stimata di wiping per un dispositivo medio (CU-09 3a, RNF-02)
    private boolean guastiHardware;
    private boolean datiResidui;
    private int badSectorsRilevati;
    private boolean wipingSuperato;
    private boolean oltreTempoStimato;
    private boolean distruzioneFisica;
    private String pdaSolana;
    private String txSignature;
    private List<String> supportiSanitizzati = List.of("RAM", "NAND_FLASH", "SIM", "SD");

    public CertificatoSanitizzazione() {
        this.idCertificato = UUID.randomUUID();
    }

    /**
     * Esegue la procedura di sanitizzazione logica e crittografica NIST SP 800-88.
     * Scenari alternativi gestiti:
     * - guastoHardware == true (CU-09 2a) -> impossibile avviare wiping
     * - durataMinuti > 30 (CU-09 3a, RNF-02) -> completata oltre tempo, segnala ad admin
     * - residuiDati == true (CU-10 1a) -> blocca generazione certificato, richiede ripetizione
     */
    public boolean eseguiDataWiping(
            UUID codiceUnivoco,
            int durataMinuti,
            boolean guastoHardware,
            boolean residuiDati,
            int badSectors) {
        this.codiceUnivocoDispositivo = codiceUnivoco;
        this.dataEsecuzione = System.currentTimeMillis();
        this.durataMinuti = Math.max(1, durataMinuti);
        this.guastiHardware = guastoHardware;
        this.datiResidui = residuiDati;
        this.badSectorsRilevati = Math.max(0, badSectors);
        this.oltreTempoStimato = this.durataMinuti > SOGLIA_MAX_MINUTI_RNF02;

        if (guastoHardware) {
            this.wipingSuperato = false;
            return false;
        }
        if (residuiDati) {
            this.wipingSuperato = false;
            return false;
        }
        this.wipingSuperato = true;
        return true;
    }

    /**
     * Finalizza la distruzione fisica dei supporti di memoria in Loop B (NIST SP 800-88 Destroy)
     * a seguito di guasto hardware rilevato in Fase 2 (CU-09 2a).
     */
    public void registraDistruzioneFisica(UUID codiceUnivoco) {
        this.codiceUnivocoDispositivo = codiceUnivoco;
        this.dataEsecuzione = System.currentTimeMillis();
        this.metodo = "Physical Destruction (NIST SP 800-88 Destroy)";
        this.guastiHardware = true;
        this.datiResidui = false;
        this.distruzioneFisica = true;
        this.wipingSuperato = true;
        this.oltreTempoStimato = false;
    }

    /**
     * Serializza il certificato privo di dati personali in chiaro (GDPR Art. 17 / RNF-05).
     */
    public byte[] generaCertificato() {
        if (!wipingSuperato) {
            throw new IllegalStateException("Impossibile generare il certificato: sanitizzazione non convalidata (guasti HW o dati residui).");
        }
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("idCertificato", idCertificato.toString());
        doc.put("codiceUnivocoPratica", codiceUnivocoDispositivo != null ? codiceUnivocoDispositivo.toString() : null);
        doc.put("standard", standard);
        doc.put("metodo", metodo);
        doc.put("modalitaSanitizzazione", distruzioneFisica ? "PHYSICAL_DESTRUCTION_LOOP_B" : "LOGICAL_CRYPTO_PURGE");
        doc.put("guastoHardwareRilevato", guastiHardware);
        doc.put("supportiSanitizzati", supportiSanitizzati);
        doc.put("durataMinuti", durataMinuti);
        doc.put("conformeTempoRNF02", !oltreTempoStimato);
        doc.put("integritaCelleNAND", badSectorsRilevati == 0 ? "INTEGRE" : "BAD_SECTORS_" + badSectorsRilevati);
        doc.put("datiResiduiRilevati", false);
        doc.put("conformitaGDPR", "Art. 17 GDPR - Diritto all'Oblio (zero PII in chiaro)");
        doc.put("esitoValidazione", "SANITIZZATO_CONVALIDATO");
        doc.put("dataEsecuzioneEpochMs", dataEsecuzione);
        return JsonUtil.prettyPrint(doc).getBytes(StandardCharsets.UTF_8);
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("idCertificato", idCertificato.toString());
        m.put("codiceUnivocoDispositivo", codiceUnivocoDispositivo != null ? codiceUnivocoDispositivo.toString() : null);
        m.put("standard", standard);
        m.put("metodo", metodo);
        m.put("durataMinuti", durataMinuti);
        m.put("guastiHardware", guastiHardware);
        m.put("datiResidui", datiResidui);
        m.put("badSectorsRilevati", badSectorsRilevati);
        m.put("wipingSuperato", wipingSuperato);
        m.put("oltreTempoStimato", oltreTempoStimato);
        m.put("distruzioneFisica", distruzioneFisica);
        m.put("supportiSanitizzati", supportiSanitizzati);
        m.put("cidIPFSCertificato", cidIPFSCertificato);
        m.put("hashSHA256Certificato", hashSHA256Certificato);
        m.put("pdaSolana", pdaSolana);
        m.put("txSignature", txSignature);
        m.put("dataEsecuzione", dataEsecuzione);
        return m;
    }

    public static CertificatoSanitizzazione fromMap(Map<String, Object> m) {
        CertificatoSanitizzazione c = new CertificatoSanitizzazione();
        if (m.get("idCertificato") instanceof String s && !s.isBlank()) {
            c.idCertificato = UUID.fromString(s);
        }
        if (m.get("codiceUnivocoDispositivo") instanceof String s && !s.isBlank()) {
            c.codiceUnivocoDispositivo = UUID.fromString(s);
        }
        if (m.get("standard") instanceof String s && !s.isBlank()) c.standard = s;
        if (m.get("metodo") instanceof String s && !s.isBlank()) c.metodo = s;
        if (m.get("durataMinuti") instanceof Number n) c.durataMinuti = n.intValue();
        if (m.get("guastiHardware") instanceof Boolean b) c.guastiHardware = b;
        if (m.get("datiResidui") instanceof Boolean b) c.datiResidui = b;
        if (m.get("badSectorsRilevati") instanceof Number n) c.badSectorsRilevati = n.intValue();
        if (m.get("wipingSuperato") instanceof Boolean b) c.wipingSuperato = b;
        if (m.get("oltreTempoStimato") instanceof Boolean b) c.oltreTempoStimato = b;
        if (m.get("distruzioneFisica") instanceof Boolean b) c.distruzioneFisica = b;
        if (m.get("supportiSanitizzati") instanceof List<?> list) {
            List<String> sup = new java.util.ArrayList<>();
            for (Object item : list) {
                if (item != null) sup.add(String.valueOf(item));
            }
            if (!sup.isEmpty()) c.supportiSanitizzati = sup;
        }
        if (m.get("cidIPFSCertificato") instanceof String s) c.cidIPFSCertificato = s;
        if (m.get("hashSHA256Certificato") instanceof String s) c.hashSHA256Certificato = s;
        if (m.get("pdaSolana") instanceof String s) c.pdaSolana = s;
        if (m.get("txSignature") instanceof String s) c.txSignature = s;
        if (m.get("dataEsecuzione") instanceof Number n) c.dataEsecuzione = n.longValue();
        return c;
    }

    public UUID getIdCertificato() { return idCertificato; }
    public String getStandard() { return standard; }
    public String getMetodo() { return metodo; }
    public String getCidIPFSCertificato() { return cidIPFSCertificato; }
    public void setCidIPFSCertificato(String cidIPFSCertificato) { this.cidIPFSCertificato = cidIPFSCertificato; }
    public String getHashSHA256Certificato() { return hashSHA256Certificato; }
    public void setHashSHA256Certificato(String hashSHA256Certificato) { this.hashSHA256Certificato = hashSHA256Certificato; }
    public long getDataEsecuzione() { return dataEsecuzione; }
    public int getDurataMinuti() { return durataMinuti; }
    public boolean isGuastiHardware() { return guastiHardware; }
    public boolean isDatiResidui() { return datiResidui; }
    public int getBadSectorsRilevati() { return badSectorsRilevati; }
    public boolean isWipingSuperato() { return wipingSuperato; }
    public boolean isOltreTempoStimato() { return oltreTempoStimato; }
    public boolean isDistruzioneFisica() { return distruzioneFisica; }
    public String getPdaSolana() { return pdaSolana; }
    public void setPdaSolana(String pdaSolana) { this.pdaSolana = pdaSolana; }
    public String getTxSignature() { return txSignature; }
    public void setTxSignature(String txSignature) { this.txSignature = txSignature; }
}
