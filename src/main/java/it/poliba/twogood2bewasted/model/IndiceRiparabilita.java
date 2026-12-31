package it.poliba.twogood2bewasted.model;

import it.poliba.twogood2bewasted.model.enums.ClasseRiparabilita;
import it.poliba.twogood2bewasted.model.enums.Componente;
import it.poliba.twogood2bewasted.model.enums.PercorsoSmaltimento;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Calcolo dell'Indice di Riparabilità R conforme a Regolamento (UE) 2023/1669, EN 45554:2020.
 *
 * Formula:
 *   - Se SCHEDA_MADRE ha gravità >= 0.80 => R = 1.00 direttamente (non riparabile convenientemente)
 *   - Altrimenti:
 *       danno_totale   = sum(W_comp * g_comp) con pesi: Schermo 0.30, Batteria 0.30, Sub Board 0.15, Flex 0.15, Porta USB 0.10
 *       salute_residua = max(0.0, 1.0 - danno_totale)
 *       R_fisico       = 1.0 + 4.0 * salute_residua
 *       R              = round(0.80 * R_fisico + 0.20 * indiceUE, 2)
 *
 * Classi:
 *   A: [4.20, 5.00] -> Loop A (Ricondizionamento)
 *   B: [3.40, 4.19] -> Loop A
 *   C: [2.60, 3.39] -> Loop A
 *   D: [1.80, 2.59] -> Loop B (Riciclo Materie Prime)
 *   E: [1.00, 1.79] -> Loop B
 */
public class IndiceRiparabilita {
    public static final float PESO_STATO_FISICO = 0.80f;
    public static final float PESO_INDICE_UE = 0.20f;

    private UUID idIndice;
    private Float valoreR;
    private List<Float> pesiW = new ArrayList<>();
    private List<Componente> componenti = Componente.ordineStandard();
    private ClasseRiparabilita classeAssegnata;
    private PercorsoSmaltimento percorso;
    private Float indiceUE;

    private float dannoTotale;
    private float saluteResidua;
    private boolean regolaCriticaSchedaMadreAttivata;
    private final Map<Componente, Float> gravitaPerComponente = new EnumMap<>(Componente.class);
    private final AnalisiComputerVision analisiCV;
    private String txSignature;

    public IndiceRiparabilita() {     // Costruttore di default per test
        this(new AnalisiComputerVision());
    }

    public IndiceRiparabilita(AnalisiComputerVision analisiCV) {
        this.idIndice = UUID.randomUUID();
        this.analisiCV = analisiCV != null ? analisiCV : new AnalisiComputerVision();
        for (Componente c : componenti) {
            pesiW.add(c.getPeso());
        }
    }

    /**
     * Associa strettamente le 6 immagini alle rispettive componenti nell'ordine prestabilito.
     * Scenario alternativo CU-14 2a: ordine errato o cardinalità != 6 -> IllegalArgumentException.
     */
    public Map<Componente, byte[]> associaDati(List<Componente> componenti, List<byte[]> immagini) {
        List<Componente> expected = Componente.ordineStandard();
        if (componenti == null || immagini == null || componenti.size() != expected.size() || immagini.size() != expected.size()) {
            throw new IllegalArgumentException("Associazione componente-immagine non valida: richieste esattamente 6 immagini nell'ordine standard (CU-14 2a)");
        }
        Map<Componente, byte[]> map = new LinkedHashMap<>();
        for (int i = 0; i < expected.size(); i++) {
            if (componenti.get(i) != expected.get(i)) {
                throw new IllegalArgumentException("Ordine componenti errato in posizione " + i
                        + ": atteso " + expected.get(i) + ", ricevuto " + componenti.get(i) + " (CU-14 2a)");
            }
            byte[] img = immagini.get(i);
            if (img == null || img.length == 0) {
                throw new IllegalArgumentException("Immagine mancante per il componente " + expected.get(i));
            }
            map.put(expected.get(i), img);
        }
        this.componenti = new ArrayList<>(componenti);
        return map;
    }

    public Float calcolaIndiceR(Map<Componente, byte[]> foto, float indiceUE) {
        if (indiceUE < 1.00f || indiceUE > 5.00f) {
            throw new IllegalArgumentException("indiceUE fuori intervallo ESPR [1.00, 5.00]: " + indiceUE);
        }
        if (foto == null || foto.size() != Componente.ordineStandard().size()) {
            throw new IllegalArgumentException("Mappa foto incompleta: richieste tutte e 6 le componenti (CU-14 2a)");
        }
        this.indiceUE = indiceUE;
        this.gravitaPerComponente.clear();
        this.analisiCV.resetRilevazioni();

        for (Componente c : Componente.ordineStandard()) {
            byte[] img = foto.get(c);
            if (img == null || img.length == 0) {
                throw new IllegalArgumentException("Immagine mancante per la componente " + c);
            }
            float g = analisiCV.analizzaComponente(c, analisiCV.getCidIPFSImmagini(), img);
            gravitaPerComponente.put(c, g);
        }

        return calcolaDaGravita(new EnumMap<>(gravitaPerComponente), indiceUE);
    }

    /**
     * Formula pura riutilizzabile anche per test unitari esatti sui confini di classe.
     */
    public Float calcolaDaGravita(Map<Componente, Float> gravita, float indiceUE) {
        if (indiceUE < 1.00f || indiceUE > 5.00f) {
            throw new IllegalArgumentException("indiceUE fuori intervallo ESPR [1.00, 5.00]: " + indiceUE);
        }
        this.indiceUE = indiceUE;
        this.gravitaPerComponente.clear();
        this.gravitaPerComponente.putAll(gravita);

        float gSchedaMadre = gravita.getOrDefault(Componente.SCHEDA_MADRE, 0.0f);
        if (gSchedaMadre >= 0.80f) {
            this.regolaCriticaSchedaMadreAttivata = true;
            this.dannoTotale = 1.00f;
            this.saluteResidua = 0.00f;
            this.valoreR = 1.00f;
        } else {
            this.regolaCriticaSchedaMadreAttivata = false;
            float danno = 0.0f;
            for (Componente c : Componente.ordineStandard()) {
                if (!c.isCritica()) {
                    float g = Math.max(0.0f, Math.min(1.0f, gravita.getOrDefault(c, 0.0f)));
                    danno += c.getPeso() * g;
                }
            }
            this.dannoTotale = Math.round(danno * 10000.0f) / 10000.0f;
            this.saluteResidua = Math.round(Math.max(0.0f, 1.0f - dannoTotale) * 10000.0f) / 10000.0f;
            float rFisico = 1.0f + 4.0f * saluteResidua;
            float rawR = PESO_STATO_FISICO * rFisico + PESO_INDICE_UE * indiceUE;
            this.valoreR = Math.round(rawR * 100.0f) / 100.0f;
        }

        this.classeAssegnata = assegnaClasse(this.valoreR);
        this.percorso = determinaLoop(this.classeAssegnata);
        return this.valoreR;
    }

    public ClasseRiparabilita assegnaClasse(float valoreR) {
        if (valoreR >= 4.20f) return ClasseRiparabilita.CLASSE_A;
        if (valoreR >= 3.40f) return ClasseRiparabilita.CLASSE_B;
        if (valoreR >= 2.60f) return ClasseRiparabilita.CLASSE_C;
        if (valoreR >= 1.80f) return ClasseRiparabilita.CLASSE_D;
        return ClasseRiparabilita.CLASSE_E;
    }

    public PercorsoSmaltimento determinaLoop(ClasseRiparabilita classe) {
        return switch (classe) {
            case CLASSE_A, CLASSE_B, CLASSE_C -> PercorsoSmaltimento.LOOP_A_RICONDIZIONAMENTO;
            case CLASSE_D, CLASSE_E -> PercorsoSmaltimento.LOOP_B_RICICLO_MATERIE_PRIME;
        };
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("idIndice", idIndice.toString());
        m.put("indiceUE", indiceUE);
        m.put("dannoTotale", dannoTotale);
        m.put("saluteResidua", saluteResidua);
        m.put("valoreR", valoreR);
        m.put("classeAssegnata", classeAssegnata != null ? classeAssegnata.name() : null);
        m.put("percorso", percorso != null ? percorso.name() : null);
        m.put("regolaCriticaSchedaMadreAttivata", regolaCriticaSchedaMadreAttivata);
        m.put("txSignature", txSignature);
        Map<String, Float> gravMap = new LinkedHashMap<>();
        for (Componente c : Componente.ordineStandard()) {
            gravMap.put(c.name(), gravitaPerComponente.getOrDefault(c, 0.0f));
        }
        m.put("gravitaPerComponente", gravMap);
        return m;
    }

    public static IndiceRiparabilita fromMap(Map<String, Object> m, AnalisiComputerVision analisiCV) {
        IndiceRiparabilita idx = new IndiceRiparabilita(analisiCV);
        if (m.get("idIndice") instanceof String s && !s.isBlank()) {
            idx.idIndice = UUID.fromString(s);
        }
        if (m.get("indiceUE") instanceof Number n) idx.indiceUE = n.floatValue();
        if (m.get("dannoTotale") instanceof Number n) idx.dannoTotale = n.floatValue();
        if (m.get("saluteResidua") instanceof Number n) idx.saluteResidua = n.floatValue();
        if (m.get("valoreR") instanceof Number n) idx.valoreR = n.floatValue();
        if (m.get("classeAssegnata") instanceof String s && !s.isBlank()) {
            idx.classeAssegnata = ClasseRiparabilita.valueOf(s);
        }
        if (m.get("percorso") instanceof String s && !s.isBlank()) {
            idx.percorso = PercorsoSmaltimento.valueOf(s);
        }
        if (m.get("regolaCriticaSchedaMadreAttivata") instanceof Boolean b) {
            idx.regolaCriticaSchedaMadreAttivata = b;
        }
        if (m.get("txSignature") instanceof String s) idx.txSignature = s;
        if (m.get("gravitaPerComponente") instanceof Map<?, ?> gm) {
            gm.forEach((k, v) -> {
                if (k != null && v instanceof Number n) {
                    idx.gravitaPerComponente.put(Componente.valueOf(String.valueOf(k)), n.floatValue());
                }
            });
        }
        return idx;
    }

    public UUID getIdIndice() { return idIndice; }
    public Float getValoreR() { return valoreR; }
    public ClasseRiparabilita getClasseAssegnata() { return classeAssegnata; }
    public PercorsoSmaltimento getPercorso() { return percorso; }
    public Float getIndiceUE() { return indiceUE; }
    public float getDannoTotale() { return dannoTotale; }
    public float getSaluteResidua() { return saluteResidua; }
    public boolean isRegolaCriticaSchedaMadreAttivata() { return regolaCriticaSchedaMadreAttivata; }
    public Map<Componente, Float> getGravitaPerComponente() { return new EnumMap<>(gravitaPerComponente); }
    public AnalisiComputerVision getAnalisiCV() { return analisiCV; }
    public String getTxSignature() { return txSignature; }
    public void setTxSignature(String txSignature) { this.txSignature = txSignature; }
}
