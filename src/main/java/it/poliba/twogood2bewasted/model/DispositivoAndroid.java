package it.poliba.twogood2bewasted.model;

import it.poliba.twogood2bewasted.model.enums.ClasseRiparabilita;
import it.poliba.twogood2bewasted.model.enums.Componente;
import it.poliba.twogood2bewasted.model.enums.PercorsoSmaltimento;
import it.poliba.twogood2bewasted.model.enums.StatoDispositivo;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Aggregato principale che rappresenta un dispositivo Android lungo l'intero ciclo di vita 2Good2BeWasted.
 */
public class DispositivoAndroid {
    public record RiepilogoProcesso(
            Float indiceR,
            ClasseRiparabilita classe,
            PercorsoSmaltimento percorso,
            byte[] certificatoBytes,
            String cidCertificato,
            String hashCertificatoOnChain
    ) {}

    private UUID codiceUnivoco;
    private String QRcode;
    private String modello;
    private StatoDispositivo stato;
    private List<Componente> componenti = Componente.ordineStandard();

    private UUID ownerId;
    private String ownerUsername;
    private DigitalProductPassport dpp;
    private QuestionarioStato questionario;
    private Spedizione spedizione;
    private CertificatoSanitizzazione certificatoSanitizzazione;
    private AnalisiComputerVision analisiComputerVision;
    private IndiceRiparabilita indiceRiparabilita;
    private String pdaSolana;
    private String noteEsito;
    private final Map<Componente, byte[]> immaginiComponenti = new EnumMap<>(Componente.class);
    private final List<Map<String, Object>> timeline = new ArrayList<>();
    private long createdAt;
    private long updatedAt;

    private DispositivoAndroid() {
    }

    public DispositivoAndroid(UUID ownerId, String ownerUsername, String qrCode, String modello) {
        this.codiceUnivoco = generaCodiceUnivoco();
        this.ownerId = ownerId;
        this.ownerUsername = ownerUsername;
        this.QRcode = qrCode;
        this.modello = modello;
        this.stato = StatoDispositivo.REGISTRATO;
        this.createdAt = System.currentTimeMillis();
        this.updatedAt = this.createdAt;
        aggiungiEventoTimeline("Dispositivo registrato. Codice univoco pratica generato: " + codiceUnivoco);
    }

    public UUID generaCodiceUnivoco() {
        return UUID.randomUUID();
    }

    public void aggiornaStato(StatoDispositivo nuovoStato) {
        this.stato = nuovoStato;
        this.updatedAt = System.currentTimeMillis();
        aggiungiEventoTimeline("Stato aggiornato -> " + nuovoStato.name());
    }

    public void aggiungiEventoTimeline(String descrizione) {
        Map<String, Object> ev = new LinkedHashMap<>();
        ev.put("timestamp", System.currentTimeMillis());
        ev.put("stato", stato != null ? stato.name() : null);
        ev.put("descrizione", descrizione);
        timeline.add(ev);
    }

    public RiepilogoProcesso getRiepilogoProcesso() {
        Float r = indiceRiparabilita != null ? indiceRiparabilita.getValoreR() : null;
        ClasseRiparabilita cl = indiceRiparabilita != null ? indiceRiparabilita.getClasseAssegnata() : null;
        PercorsoSmaltimento p = indiceRiparabilita != null ? indiceRiparabilita.getPercorso() : null;
        byte[] cert = (certificatoSanitizzazione != null && certificatoSanitizzazione.isWipingSuperato())
                ? certificatoSanitizzazione.generaCertificato()
                : null;
        String cid = certificatoSanitizzazione != null ? certificatoSanitizzazione.getCidIPFSCertificato() : null;
        String hash = certificatoSanitizzazione != null ? certificatoSanitizzazione.getHashSHA256Certificato() : null;
        return new RiepilogoProcesso(r, cl, p, cert, cid, hash);
    }

    public void salvaImmagineComponente(Componente c, byte[] png) {
        immaginiComponenti.put(c, png.clone());
    }

    public byte[] getImmagineComponente(Componente c) {
        byte[] b = immaginiComponenti.get(c);
        return b != null ? b.clone() : null;
    }

    public Map<Componente, byte[]> getMappaImmagini() {
        return new EnumMap<>(immaginiComponenti);
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("codiceUnivoco", codiceUnivoco.toString());
        m.put("ownerId", ownerId != null ? ownerId.toString() : null);
        m.put("ownerUsername", ownerUsername);
        m.put("qrCode", QRcode);
        m.put("dppUuid", dpp != null && dpp.getUuid() != null ? dpp.getUuid().toString() : null);
        m.put("modello", modello);
        m.put("stato", stato.name());
        m.put("pdaSolana", pdaSolana);
        m.put("noteEsito", noteEsito);
        m.put("createdAt", createdAt);
        m.put("updatedAt", updatedAt);
        m.put("dpp", dpp != null ? dpp.toMap() : null);
        m.put("questionario", questionario != null ? questionario.toMap() : null);
        m.put("spedizione", spedizione != null ? spedizione.toMap() : null);
        m.put("certificatoSanitizzazione", certificatoSanitizzazione != null ? certificatoSanitizzazione.toMap() : null);
        m.put("analisiComputerVision", analisiComputerVision != null ? analisiComputerVision.toMap() : null);
        m.put("indiceRiparabilita", indiceRiparabilita != null ? indiceRiparabilita.toMap() : null);
        m.put("hasImages", !immaginiComponenti.isEmpty());
        m.put("timeline", timeline);
        return m;
    }

    @SuppressWarnings("unchecked")
    public static DispositivoAndroid fromMap(Map<String, Object> m, DigitalProductPassport resolvedDpp) {
        DispositivoAndroid d = new DispositivoAndroid();
        if (m.get("codiceUnivoco") instanceof String s && !s.isBlank()) {
            d.codiceUnivoco = UUID.fromString(s);
        }
        if (m.get("ownerId") instanceof String s && !s.isBlank()) {
            d.ownerId = UUID.fromString(s);
        }
        if (m.get("ownerUsername") instanceof String s) d.ownerUsername = s;
        if (m.get("qrCode") instanceof String s) d.QRcode = s;
        if (m.get("modello") instanceof String s) d.modello = s;
        if (m.get("stato") instanceof String s && !s.isBlank()) {
            d.stato = StatoDispositivo.valueOf(s);
        }
        if (m.get("pdaSolana") instanceof String s) d.pdaSolana = s;
        if (m.get("noteEsito") instanceof String s) d.noteEsito = s;
        if (m.get("createdAt") instanceof Number n) d.createdAt = n.longValue();
        if (m.get("updatedAt") instanceof Number n) d.updatedAt = n.longValue();

        if (resolvedDpp != null) {
            d.dpp = resolvedDpp;
        } else if (m.get("dpp") instanceof Map<?, ?> dm) {
            d.dpp = DigitalProductPassport.fromMap((Map<String, Object>) dm);
        }
        if (m.get("questionario") instanceof Map<?, ?> qm) {
            d.questionario = QuestionarioStato.fromMap((Map<String, Object>) qm);
        }
        if (m.get("spedizione") instanceof Map<?, ?> sm) {
            d.spedizione = Spedizione.fromMap((Map<String, Object>) sm);
        }
        if (m.get("certificatoSanitizzazione") instanceof Map<?, ?> cm) {
            d.certificatoSanitizzazione = CertificatoSanitizzazione.fromMap((Map<String, Object>) cm);
        }
        if (m.get("analisiComputerVision") instanceof Map<?, ?> cvm) {
            d.analisiComputerVision = AnalisiComputerVision.fromMap((Map<String, Object>) cvm);
        }
        if (m.get("indiceRiparabilita") instanceof Map<?, ?> im) {
            d.indiceRiparabilita = IndiceRiparabilita.fromMap((Map<String, Object>) im, d.analisiComputerVision);
        }
        if (m.get("timeline") instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> evm) {
                    Map<String, Object> ev = new LinkedHashMap<>();
                    evm.forEach((k, v) -> ev.put(String.valueOf(k), v));
                    d.timeline.add(ev);
                }
            }
        }
        return d;
    }

    public UUID getCodiceUnivoco() { return codiceUnivoco; }
    public String getQRcode() { return QRcode; }
    public String getModello() { return modello; }
    public StatoDispositivo getStato() { return stato; }
    public List<Componente> getComponenti() { return new ArrayList<>(componenti); }
    public UUID getOwnerId() { return ownerId; }
    public String getOwnerUsername() { return ownerUsername; }
    public DigitalProductPassport getDpp() { return dpp; }
    public void setDpp(DigitalProductPassport dpp) { this.dpp = dpp; }
    public QuestionarioStato getQuestionario() { return questionario; }
    public void setQuestionario(QuestionarioStato questionario) { this.questionario = questionario; }
    public Spedizione getSpedizione() { return spedizione; }
    public void setSpedizione(Spedizione spedizione) { this.spedizione = spedizione; }
    public CertificatoSanitizzazione getCertificatoSanitizzazione() { return certificatoSanitizzazione; }
    public void setCertificatoSanitizzazione(CertificatoSanitizzazione cert) { this.certificatoSanitizzazione = cert; }
    public AnalisiComputerVision getAnalisiComputerVision() { return analisiComputerVision; }
    public void setAnalisiComputerVision(AnalisiComputerVision cv) { this.analisiComputerVision = cv; }
    public IndiceRiparabilita getIndiceRiparabilita() { return indiceRiparabilita; }
    public void setIndiceRiparabilita(IndiceRiparabilita idx) { this.indiceRiparabilita = idx; }
    public String getPdaSolana() { return pdaSolana; }
    public void setPdaSolana(String pdaSolana) { this.pdaSolana = pdaSolana; }
    public String getNoteEsito() { return noteEsito; }
    public void setNoteEsito(String noteEsito) { this.noteEsito = noteEsito; }
    public List<Map<String, Object>> getTimeline() { return new ArrayList<>(timeline); }
}
