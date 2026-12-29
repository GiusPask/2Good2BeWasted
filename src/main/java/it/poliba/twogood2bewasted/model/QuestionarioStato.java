package it.poliba.twogood2bewasted.model;

import it.poliba.twogood2bewasted.storage.JsonUtil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Questionario di autovalutazione dello stato fisico del dispositivo compilato dall'utente (RF-20, CU-06).
 */
public class QuestionarioStato {
    private static final List<String> CAMPI_OBBLIGATORI = List.of("accensione", "schermo", "batteria", "schedaMadre", "sensori");

    private UUID idQuestionario;
    private String risposteJSON;
    private List<String> difettiDichiarati = new ArrayList<>();
    private long dataCompilazione;

    public QuestionarioStato() {
        this.idQuestionario = UUID.randomUUID();
    }

    public void compila(String datiJson) {
        this.risposteJSON = datiJson;
        this.dataCompilazione = System.currentTimeMillis();
        this.difettiDichiarati.clear();
        if (datiJson != null && !datiJson.isBlank()) {
            Map<String, Object> map = JsonUtil.parseObject(datiJson);
            for (String campo : CAMPI_OBBLIGATORI) {
                Object val = map.get(campo);
                if (val != null) {
                    String s = String.valueOf(val).trim().toUpperCase();
                    if (!s.equals("INTEGRO") && !s.equals("SI") && !s.equals("OK") && !s.equals("BUONO") && !s.equals("OTTIMO")) {
                        difettiDichiarati.add(campo + ":" + s);
                    }
                }
            }
        }
    }

    public boolean validaRisposte() {
        if (risposteJSON == null || risposteJSON.isBlank()) {
            return false;
        }
        try {
            Map<String, Object> map = JsonUtil.parseObject(risposteJSON);
            for (String campo : CAMPI_OBBLIGATORI) {
                Object val = map.get(campo);
                if (val == null || String.valueOf(val).isBlank()) {
                    return false;
                }
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public List<String> getCampiMancanti() {
        List<String> mancanti = new ArrayList<>();
        if (risposteJSON == null || risposteJSON.isBlank()) {
            return new ArrayList<>(CAMPI_OBBLIGATORI);
        }
        Map<String, Object> map = JsonUtil.parseObject(risposteJSON);
        for (String campo : CAMPI_OBBLIGATORI) {
            Object val = map.get(campo);
            if (val == null || String.valueOf(val).isBlank()) {
                mancanti.add(campo);
            }
        }
        return mancanti;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("idQuestionario", idQuestionario.toString());
        m.put("risposteJSON", risposteJSON);
        m.put("difettiDichiarati", difettiDichiarati);
        m.put("dataCompilazione", dataCompilazione);
        return m;
    }

    public static QuestionarioStato fromMap(Map<String, Object> m) {
        QuestionarioStato q = new QuestionarioStato();
        if (m.get("idQuestionario") instanceof String s && !s.isBlank()) {
            q.idQuestionario = UUID.fromString(s);
        }
        if (m.get("risposteJSON") instanceof String s) {
            q.risposteJSON = s;
        }
        q.difettiDichiarati = new ArrayList<>();
        if (m.get("difettiDichiarati") instanceof List<?> list) {
            for (Object item : list) {
                if (item != null) q.difettiDichiarati.add(String.valueOf(item));
            }
        }
        if (m.get("dataCompilazione") instanceof Number n) {
            q.dataCompilazione = n.longValue();
        }
        return q;
    }

    public UUID getIdQuestionario() { return idQuestionario; }
    public String getRisposteJSON() { return risposteJSON; }
    public List<String> getDifettiDichiarati() { return new ArrayList<>(difettiDichiarati); }
    public long getDataCompilazione() { return dataCompilazione; }
}
