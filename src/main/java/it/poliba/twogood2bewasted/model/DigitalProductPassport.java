package it.poliba.twogood2bewasted.model;

import it.poliba.twogood2bewasted.service.EprelRegistry;
import it.poliba.twogood2bewasted.storage.JsonUtil;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Digital Product Passport conforme alla Scheda informativa del prodotto
 * del Regolamento Delegato (UE) 2023/1669 (database europeo EPREL).
 *
 * Mantiene piena compatibilità con il diagramma delle classi (uuid, titolo, indiceUE,
 * statoPubblicazione, createdAt, updatedAt, estraiIndice(), validaQRcode()) e supporta
 * i punti 1–25 più la sezione di registrazione EPREL e contatti del fornitore.
 */
public class DigitalProductPassport {
    // Attributi base UML (64_Diagrammi-UML)
    private UUID uuid;
    private String titolo;
    private Float indiceUE; // Punto 21: Indice di riparabilità UE [1.00, 5.00]
    private String statoPubblicazione;
    private long createdAt;
    private long updatedAt;
    private String rawQrPayload;

    // Identificazione EPREL
    private String numeroRegistrazioneEPREL;
    private String qrUrlEPREL;
    private String dataImmissioneMercatoUE;

    // 1–2. Identificazione modello
    private String marchio;                // 1. Marchio (alias marca)
    private String identificativoModello;  // 2. Identificativo del modello (alias modello)
    private int annoProduzione;

    // 4–18. Parametri generali del prodotto
    private String tipoDispositivo = "Smartphone"; // 4
    private String sistemaOperativo = "Android";   // 5
    private String classeEfficienzaEnergetica;     // 6
    private boolean batteriaSostituibileUtente;    // 7
    private Integer durataBatteriaPerCicloOre;     // 8 (END_device [h])
    private Integer durataBatteriaCicli;           // 9 [cicli]
    private Integer capacitaNominaleBatteriaMah;   // 10 (C_rated [mAh])
    private boolean commercializzatoConCustodiaProtettiva; // 11
    private Integer caduteLibereSenzaDifetti;      // 12 [n]
    private Integer caduteLibereStatoEsteso;       // 13 [n] (nullable per non pieghevoli)
    private String classeAffidabilitaCadutaLibera; // 14 (A..E)
    private String gradoProtezioneIP;              // 15 (es. IP48)
    private Double profonditaImmersioneAcquaMetri; // 16 [m]
    private Integer resistenzaGraffiMohs;          // 17 (scala Mohs)
    private Integer caricabatteriePotenzaRichiestaW; // 18a [W]
    private String caricabatterieTipoPresa;        // 18b (es. USB-C)

    // 19–24. Informazioni sulla riparabilità
    private Integer anniAggiornamentiOSGarantiti;  // 19 [anni]
    private String classeRiparabilitaUE;           // 20 (A..E)
    private Double punteggioProfonditaSmontaggio;  // 21a (S_DD)
    private Double punteggioElementiFissaggio;     // 21b (S_F)
    private Double punteggioTipoAttrezzi;          // 21c (S_T)
    private Double punteggioPezziRicambio;         // 21d (S_SP)
    private Double punteggioAggiornamentiSoftware; // 21e (S_SU)
    private Double punteggioInfoRiparazione;       // 21f (S_RI)
    private String linkDisponibilitaPezziRicambio; // 22
    private String linkIstruzioniRiparazione;      // 23
    private String linkPrezziIndicativi;           // 24

    // 25. Informazioni supplementari
    private Integer durataMinimaGaranziaMesi;      // 25 [mesi]

    // Sezione Fornitore & Servizio di assistenza (footer EPREL)
    private String fornitoreNome;
    private String fornitoreSitoWeb;
    private String assistenzaNome;
    private String assistenzaEmail;
    private String assistenzaTelefono;
    private String assistenzaIndirizzo;

    public DigitalProductPassport() {}

    public DigitalProductPassport(
            UUID uuid,
            String titolo,
            String marchio,
            String identificativoModello,
            int annoProduzione,
            float indiceUE,
            String statoPubblicazione,
            String rawQrPayload) {
        this.uuid = uuid != null ? uuid : UUID.randomUUID();
        this.marchio = marchio;
        this.identificativoModello = identificativoModello;
        this.titolo = (titolo != null && !titolo.isBlank()) ? titolo : (marchio + " " + identificativoModello).trim();
        this.annoProduzione = annoProduzione;
        this.indiceUE = round2Float(indiceUE);
        this.classeRiparabilitaUE = calcolaClasseDaIndice(indiceUE);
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

    /**
     * Formula ponderata ufficiale del Regolamento Delegato (UE) 2023/1669 per l'indice di riparabilità:
     *   R_UE = 0.25 * S_DD + 0.15 * S_F + 0.15 * S_T + 0.15 * S_SP + 0.15 * S_SU + 0.15 * S_RI
     * Restituisce null se non tutti i 6 sotto-punteggi sono valorizzati.
     */
    public Double calcolaIndiceUedaSottoPunteggi() {
        if (!hasTuttiSottoPunteggi()) {
            return null;
        }
        double score = 0.25 * punteggioProfonditaSmontaggio
                + 0.15 * punteggioElementiFissaggio
                + 0.15 * punteggioTipoAttrezzi
                + 0.15 * punteggioPezziRicambio
                + 0.15 * punteggioAggiornamentiSoftware
                + 0.15 * punteggioInfoRiparazione;
        return Math.round(score * 100.0) / 100.0;
    }

    public boolean hasTuttiSottoPunteggi() {
        return punteggioProfonditaSmontaggio != null
                && punteggioElementiFissaggio != null
                && punteggioTipoAttrezzi != null
                && punteggioPezziRicambio != null
                && punteggioAggiornamentiSoftware != null
                && punteggioInfoRiparazione != null;
    }

    public static String calcolaClasseDaIndice(float idx) {
        if (idx >= 4.20f) return "A";
        if (idx >= 3.40f) return "B";
        if (idx >= 2.60f) return "C";
        if (idx >= 1.80f) return "D";
        return "E";
    }

    /**
     * Valida conformità al formato UE 2023/1669 e allo scope di 2Good2BeWasted (Smartphone Android).
     */
    public boolean validaQRcode() {
        if (uuid == null || statoPubblicazione == null || statoPubblicazione.isBlank()) {
            return false;
        }
        if (marchio == null || marchio.isBlank() || identificativoModello == null || identificativoModello.isBlank()) {
            return false;
        }
        if (indiceUE == null || indiceUE < 1.00f || indiceUE > 5.00f) {
            return false;
        }
        if (tipoDispositivo == null || !tipoDispositivo.trim().equalsIgnoreCase("Smartphone")) {
            return false;
        }
        if (sistemaOperativo == null || !sistemaOperativo.trim().equalsIgnoreCase("Android")) {
            return false;
        }
        Double calcolato = calcolaIndiceUedaSottoPunteggi();
        if (calcolato != null && Math.abs(indiceUE - calcolato) > 0.10) {
            return false;
        }
        return true;
    }

    /**
     * Decodifica un payload QR DPP in uno dei 4 formati supportati:
     * 1) URL QR EPREL (https://eprel.ec.europa.eu/qr/2600776) o codice (EPREL:2600776 / 2600776)
     * 2) JSON strutturato UE 2023/1669 (completo o compatto retrocompatibile)
     * 3) Testo copiato dalla Scheda informativa PDF EPREL (formato italiano con virgole decimali)
     * 4) Formato compatto pipe-delimited: DPP|<titolo>|<marca>|<modello>|<anno>|<indiceUE>|<stato>
     */
    public static DigitalProductPassport daQrPayload(UUID uuidPratica, String qrPayload) {
        if (qrPayload == null || qrPayload.isBlank()) {
            throw new IllegalArgumentException("QR code vuoto o non leggibile");
        }
        String trimmed = qrPayload.trim();

        // 1) URL QR EPREL o numero registrazione
        if (trimmed.matches("(?i)^https?://eprel\\.ec\\.europa\\.eu/qr/\\d+/?$")
                || trimmed.matches("(?i)^EPREL:\\s*\\d+$")
                || trimmed.matches("^\\d{5,10}$")) {
            return EprelRegistry.risolviDaQrUrlOCodice(trimmed, uuidPratica);
        }

        // 2) JSON UE 2023/1669 (o compatto)
        if (trimmed.startsWith("{")) {
            return daJsonUE20231669(uuidPratica, trimmed);
        }

        // 3) Formato testuale Scheda informativa PDF EPREL
        if (trimmed.contains("1. Marchio") || trimmed.contains("21. Indice di riparabilit") || trimmed.contains("Numero di registrazione EPREL")) {
            return daTestoSchedaEPREL(uuidPratica, trimmed);
        }

        // 4) Retrocompatibilità pipe-delimited
        if (trimmed.startsWith("DPP|")) {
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
        }

        throw new IllegalArgumentException("Formato QR code DPP non riconosciuto (atteso URL EPREL, JSON UE 2023/1669, testo scheda PDF o DPP|...)");
    }

    private static DigitalProductPassport daJsonUE20231669(UUID uuidPratica, String json) {
        Map<String, Object> m = JsonUtil.parseObject(json);
        String marchio = firstString(m, "marchio", "marca");
        String modId = firstString(m, "identificativoModello", "modello");
        String titolo = firstString(m, "titolo");
        if (marchio == null || marchio.isBlank()) {
            marchio = titolo != null ? titolo.split("\\s+")[0] : "Android";
        }
        if (modId == null || modId.isBlank()) {
            modId = titolo;
        }
        if ((titolo == null || titolo.isBlank()) && marchio != null && modId != null) {
            titolo = marchio + " " + modId;
        }

        Float idx = toFloat(m.get("indiceUE"));
        if (idx == null) {
            idx = toFloat(m.get("indiceRiparabilita"));
        }
        if (idx == null && m.containsKey("riparabilita") && m.get("riparabilita") instanceof Map<?, ?> rm) {
            idx = toFloat(rm.get("indiceRiparabilita"));
        }
        if (idx == null) {
            throw new IllegalArgumentException("QR code DPP JSON privo di indice di riparabilità UE (punto 21)");
        }
        if (idx < 1.00f || idx > 5.00f) {
            throw new IllegalArgumentException("Indice UE fuori intervallo ESPR [1.00, 5.00]: " + idx);
        }

        int anno = toInt(m.get("annoProduzione"), 2026);
        String stato = firstString(m, "statoPubblicazione");
        DigitalProductPassport d = new DigitalProductPassport(
                uuidPratica, titolo, marchio, modId, anno, idx, stato != null ? stato : "PUBBLICATO", json);
        d.applyExtendedFields(m);

        if (d.getTipoDispositivo() == null || !d.getTipoDispositivo().equalsIgnoreCase("Smartphone")) {
            throw new IllegalArgumentException("Tipo dispositivo non supportato da 2Good2BeWasted: " + d.getTipoDispositivo() + " (atteso: Smartphone)");
        }
        if (d.getSistemaOperativo() == null || !d.getSistemaOperativo().equalsIgnoreCase("Android")) {
            throw new IllegalArgumentException("Sistema operativo non supportato da 2Good2BeWasted: " + d.getSistemaOperativo() + " (atteso: Android)");
        }
        Double calcolato = d.calcolaIndiceUedaSottoPunteggi();
        if (calcolato != null && Math.abs(d.getIndiceUE() - calcolato) > 0.10) {
            throw new IllegalArgumentException(String.format(Locale.ROOT,
                    "Incoerenza nei sotto-punteggi UE 2023/1669: indice dichiarato %.2f ma calcolato %.2f",
                    d.getIndiceUE(), calcolato));
        }
        return d;
    }

    /**
     * Parser per il testo estratto o copiato dalla Scheda informativa PDF EPREL (lingua italiana).
     */
    private static DigitalProductPassport daTestoSchedaEPREL(UUID uuidPratica, String text) {
        String marchio = extractAfterLabel(text, "(?im)1\\.\\s*Marchio\\s*\\R?\\s*([^\\r\\n]+)");
        String modId = extractAfterLabel(text, "(?im)2\\.\\s*Identificativo del modello\\s*\\R?\\s*([^\\r\\n]+)");
        if (marchio == null || modId == null) {
            throw new IllegalArgumentException("Impossibile estrarre Marchio (1) o Identificativo modello (2) dalla scheda EPREL");
        }
        String idxStr = extractAfterLabel(text, "(?im)21\\.\\s*Indice di riparabilit[aà]\\s+([0-9]+[.,][0-9]+|[0-9]+)");
        if (idxStr == null) {
            throw new IllegalArgumentException("Impossibile estrarre Indice di riparabilità (21) dalla scheda EPREL");
        }
        float idx = parseItFloat(idxStr);
        if (idx < 1.00f || idx > 5.00f) {
            throw new IllegalArgumentException("Indice UE fuori intervallo ESPR [1.00, 5.00]: " + idx);
        }

        String dataImm = extractAfterLabel(text, "(?im)immesso sul mercato dell'Unione da\\s+([0-9]{2}/[0-9]{2}/[0-9]{4})");
        int anno = 2026;
        if (dataImm != null && dataImm.length() >= 10) {
            anno = Integer.parseInt(dataImm.substring(6, 10));
        }

        DigitalProductPassport d = new DigitalProductPassport(
                uuidPratica, (marchio + " " + modId).trim(), marchio.trim(), modId.trim(), anno, idx, "PUBBLICATO", text);

        d.numeroRegistrazioneEPREL = extractAfterLabel(text, "(?im)Numero di registrazione EPREL:\\s*(\\d+)");
        d.qrUrlEPREL = extractAfterLabel(text, "(?im)(https://eprel\\.ec\\.europa\\.eu/qr/\\d+)");
        if (d.qrUrlEPREL == null && d.numeroRegistrazioneEPREL != null) {
            d.qrUrlEPREL = "https://eprel.ec.europa.eu/qr/" + d.numeroRegistrazioneEPREL;
        }
        d.dataImmissioneMercatoUE = dataImm;

        String tipo = extractAfterLabel(text, "(?im)4\\.\\s*Tipo di dispositivo\\s+([^\\r\\n]+)");
        if (tipo != null) d.tipoDispositivo = tipo.trim();
        String os = extractAfterLabel(text, "(?im)5\\.\\s*Sistema operativo\\s+([^\\r\\n]+)");
        if (os != null) d.sistemaOperativo = os.trim();
        String clEn = extractAfterLabel(text, "(?im)6\\.\\s*Classe di efficienza energetica\\s+([A-G])");
        if (clEn != null) d.classeEfficienzaEnergetica = clEn.trim().toUpperCase();
        String battSost = extractAfterLabel(text, "(?im)7\\.\\s*Batteria sostituibile[^\\r\\n]*?\\s+(S[iì]|No)\\b");
        if (battSost != null) d.batteriaSostituibileUtente = battSost.toLowerCase().startsWith("s");
        d.durataBatteriaPerCicloOre = parseItIntOpt(extractAfterLabel(text, "(?im)8\\.\\s*Durata della batteria per ciclo[^\\r\\n]*\\)\\s+([0-9 ]+)"));
        d.durataBatteriaCicli = parseItIntOpt(extractAfterLabel(text, "(?im)9\\.\\s*Durata della batteria in cicli[\\s\\S]{0,60}?\\[cicli\\]\\s*\\R?\\s*([0-9 ]+)"));
        d.capacitaNominaleBatteriaMah = parseItIntOpt(extractAfterLabel(text, "(?im)10\\.\\s*Capacit[aà] nominale della batteria[\\s\\S]{0,60}?\\[mAh\\]\\)\\s*\\R?\\s*([0-9 ]+)"));
        String cust = extractAfterLabel(text, "(?im)11\\.\\s*Commercializzato con custodia protettiva\\s+(S[iì]|No)\\b");
        if (cust != null) d.commercializzatoConCustodiaProtettiva = cust.toLowerCase().startsWith("s");
        d.caduteLibereSenzaDifetti = parseItIntOpt(extractAfterLabel(text, "(?im)12\\.\\s*Prova di affidabilit[aà][\\s\\S]{0,100}?\\[n\\]\\s*\\R?\\s*([0-9 ]+)"));
        d.caduteLibereStatoEsteso = parseItIntOpt(extractAfterLabel(text, "(?im)13\\.\\s*Prova di affidabilit[aà][\\s\\S]{0,140}?esteso\\s*\\[n\\]\\s*\\R?\\s*([0-9 ]+)"));
        String clCad = extractAfterLabel(text, "(?im)14\\.\\s*Classe di affidabilit[aà][\\s\\S]{0,60}?ripetuta\\s*\\R?\\s*([A-E])");
        if (clCad != null) d.classeAffidabilitaCadutaLibera = clCad.trim().toUpperCase();
        String ip = extractAfterLabel(text, "(?im)15\\.\\s*Grado di protezione[^\\r\\n]*\\s+(IP[0-9X]{2})");
        if (ip != null) d.gradoProtezioneIP = ip.trim().toUpperCase();
        d.profonditaImmersioneAcquaMetri = parseItDoubleOpt(extractAfterLabel(text, "(?im)16\\.\\s*Profondit[aà] di immersione[\\s\\S]{0,60}?\\[m\\]\\s*\\R?\\s*([0-9]+[.,][0-9]+|[0-9]+)"));
        d.resistenzaGraffiMohs = parseItIntOpt(extractAfterLabel(text, "(?im)17\\.\\s*Resistenza ai graffi[\\s\\S]{0,60}?Mohs\\s*\\R?\\s*([0-9]+)"));
        d.caricabatteriePotenzaRichiestaW = parseItIntOpt(extractAfterLabel(text, "(?im)Potenza di uscita richiesta\\s*\\[W\\]\\s+([0-9]+)"));
        String presa = extractAfterLabel(text, "(?im)Tipo di presa\\s*\\([^)]*\\)\\s*\\R?\\s*([A-Za-z0-9\\-]+)");
        if (presa != null) d.caricabatterieTipoPresa = presa.trim();
        d.anniAggiornamentiOSGarantiti = parseItIntOpt(extractAfterLabel(text, "(?im)19\\.\\s*Disponibilit[aà] minima garantita[\\s\\S]{0,140}?\\(anni\\)\\s*\\R?\\s*([0-9]+)"));
        String clRip = extractAfterLabel(text, "(?im)20\\.\\s*Classe di riparabilit[aà][\\s\\S]{0,80}?seguito\\)\\s*\\R?\\s*([A-E])");
        if (clRip != null) d.classeRiparabilitaUE = clRip.trim().toUpperCase();

        d.punteggioProfonditaSmontaggio = parseItDoubleOpt(extractAfterLabel(text, "(?im)21a\\.[\\s\\S]{0,90}?punteggio\\s*\\R?\\s*([0-9]+[.,][0-9]+|[0-9]+)"));
        d.punteggioElementiFissaggio = parseItDoubleOpt(extractAfterLabel(text, "(?im)21b\\.[\\s\\S]{0,90}?\\)\\s*\\R?\\s*([0-9]+[.,][0-9]+|[0-9]+)"));
        d.punteggioTipoAttrezzi = parseItDoubleOpt(extractAfterLabel(text, "(?im)21c\\.[\\s\\S]{0,90}?\\)\\s*([0-9]+[.,][0-9]+|[0-9]+)"));
        d.punteggioPezziRicambio = parseItDoubleOpt(extractAfterLabel(text, "(?im)21d\\.[\\s\\S]{0,90}?\\)\\s*\\R?\\s*([0-9]+[.,][0-9]+|[0-9]+)"));
        d.punteggioAggiornamentiSoftware = parseItDoubleOpt(extractAfterLabel(text, "(?im)21e\\.[\\s\\S]{0,90}?\\)\\s*\\R?\\s*([0-9]+[.,][0-9]+|[0-9]+)"));
        d.punteggioInfoRiparazione = parseItDoubleOpt(extractAfterLabel(text, "(?im)21f\\.[\\s\\S]{0,90}?\\)\\s*\\R?\\s*([0-9]+[.,][0-9]+|[0-9]+)"));

        d.linkDisponibilitaPezziRicambio = extractAfterLabel(text, "(?im)22\\.[\\s\\S]{0,120}?(https?://[^\\s]+)");
        d.linkIstruzioniRiparazione = extractAfterLabel(text, "(?im)23\\.[\\s\\S]{0,120}?(https?://[^\\s]+)");
        d.linkPrezziIndicativi = extractAfterLabel(text, "(?im)24\\.[\\s\\S]{0,120}?(https?://[^\\s]+)");
        d.durataMinimaGaranziaMesi = parseItIntOpt(extractAfterLabel(text, "(?im)25\\.[\\s\\S]{0,90}?\\[mesi\\]\\s*\\R?\\s*([0-9]+)"));

        String forn = extractAfterLabel(text, "(?im)Fornitore:\\s*([^\\r\\n]+?)(?:\\s+Sito web:|$)");
        if (forn != null) d.fornitoreNome = forn.trim();
        d.assistenzaNome = extractAfterLabel(text, "(?im)Nome:\\s*([^\\r\\n]+?)(?:\\s+Sito web:|$)");
        d.assistenzaEmail = extractAfterLabel(text, "(?im)E-mail:\\s*([^\\s]+)");
        d.assistenzaTelefono = extractAfterLabel(text, "(?im)Telefono:\\s*([^\\r\\n]+)");

        if (!d.validaQRcode()) {
            throw new IllegalArgumentException("Scheda EPREL non valida per 2Good2BeWasted (richiesto Smartphone Android con Indice UE coerente)");
        }
        return d;
    }

    private void applyExtendedFields(Map<String, Object> m) {
        if (m.containsKey("numeroRegistrazioneEPREL")) this.numeroRegistrazioneEPREL = strOrNull(m.get("numeroRegistrazioneEPREL"));
        if (m.containsKey("qrUrlEPREL")) this.qrUrlEPREL = strOrNull(m.get("qrUrlEPREL"));
        if (this.qrUrlEPREL == null && this.numeroRegistrazioneEPREL != null) {
            this.qrUrlEPREL = "https://eprel.ec.europa.eu/qr/" + this.numeroRegistrazioneEPREL;
        }
        if (m.containsKey("dataImmissioneMercatoUE")) this.dataImmissioneMercatoUE = strOrNull(m.get("dataImmissioneMercatoUE"));
        if (m.containsKey("tipoDispositivo")) this.tipoDispositivo = strOrNull(m.get("tipoDispositivo"));
        if (m.containsKey("sistemaOperativo")) this.sistemaOperativo = strOrNull(m.get("sistemaOperativo"));
        if (m.containsKey("classeEfficienzaEnergetica")) this.classeEfficienzaEnergetica = strOrNull(m.get("classeEfficienzaEnergetica"));
        if (m.containsKey("batteriaSostituibileUtente")) this.batteriaSostituibileUtente = toBool(m.get("batteriaSostituibileUtente"));
        if (m.containsKey("durataBatteriaPerCicloOre")) this.durataBatteriaPerCicloOre = toIntOpt(m.get("durataBatteriaPerCicloOre"));
        if (m.containsKey("durataBatteriaCicli")) this.durataBatteriaCicli = toIntOpt(m.get("durataBatteriaCicli"));
        if (m.containsKey("capacitaNominaleBatteriaMah")) this.capacitaNominaleBatteriaMah = toIntOpt(m.get("capacitaNominaleBatteriaMah"));
        if (m.containsKey("commercializzatoConCustodiaProtettiva")) this.commercializzatoConCustodiaProtettiva = toBool(m.get("commercializzatoConCustodiaProtettiva"));
        if (m.containsKey("caduteLibereSenzaDifetti")) this.caduteLibereSenzaDifetti = toIntOpt(m.get("caduteLibereSenzaDifetti"));
        if (m.containsKey("caduteLibereStatoEsteso")) this.caduteLibereStatoEsteso = toIntOpt(m.get("caduteLibereStatoEsteso"));
        if (m.containsKey("classeAffidabilitaCadutaLibera")) this.classeAffidabilitaCadutaLibera = strOrNull(m.get("classeAffidabilitaCadutaLibera"));
        if (m.containsKey("gradoProtezioneIP")) this.gradoProtezioneIP = strOrNull(m.get("gradoProtezioneIP"));
        if (m.containsKey("profonditaImmersioneAcquaMetri")) this.profonditaImmersioneAcquaMetri = toDoubleOpt(m.get("profonditaImmersioneAcquaMetri"));
        if (m.containsKey("resistenzaGraffiMohs")) this.resistenzaGraffiMohs = toIntOpt(m.get("resistenzaGraffiMohs"));
        if (m.containsKey("caricabatteriePotenzaRichiestaW")) this.caricabatteriePotenzaRichiestaW = toIntOpt(m.get("caricabatteriePotenzaRichiestaW"));
        if (m.containsKey("caricabatterieTipoPresa")) this.caricabatterieTipoPresa = strOrNull(m.get("caricabatterieTipoPresa"));
        if (m.containsKey("anniAggiornamentiOSGarantiti")) this.anniAggiornamentiOSGarantiti = toIntOpt(m.get("anniAggiornamentiOSGarantiti"));
        if (m.containsKey("classeRiparabilitaUE")) this.classeRiparabilitaUE = strOrNull(m.get("classeRiparabilitaUE"));

        if (m.containsKey("punteggioProfonditaSmontaggio")) this.punteggioProfonditaSmontaggio = toDoubleOpt(m.get("punteggioProfonditaSmontaggio"));
        if (this.punteggioProfonditaSmontaggio == null && m.containsKey("s_DD")) this.punteggioProfonditaSmontaggio = toDoubleOpt(m.get("s_DD"));
        if (m.containsKey("punteggioElementiFissaggio")) this.punteggioElementiFissaggio = toDoubleOpt(m.get("punteggioElementiFissaggio"));
        if (this.punteggioElementiFissaggio == null && m.containsKey("s_F")) this.punteggioElementiFissaggio = toDoubleOpt(m.get("s_F"));
        if (m.containsKey("punteggioTipoAttrezzi")) this.punteggioTipoAttrezzi = toDoubleOpt(m.get("punteggioTipoAttrezzi"));
        if (this.punteggioTipoAttrezzi == null && m.containsKey("s_T")) this.punteggioTipoAttrezzi = toDoubleOpt(m.get("s_T"));
        if (m.containsKey("punteggioPezziRicambio")) this.punteggioPezziRicambio = toDoubleOpt(m.get("punteggioPezziRicambio"));
        if (this.punteggioPezziRicambio == null && m.containsKey("s_SP")) this.punteggioPezziRicambio = toDoubleOpt(m.get("s_SP"));
        if (m.containsKey("punteggioAggiornamentiSoftware")) this.punteggioAggiornamentiSoftware = toDoubleOpt(m.get("punteggioAggiornamentiSoftware"));
        if (this.punteggioAggiornamentiSoftware == null && m.containsKey("s_SU")) this.punteggioAggiornamentiSoftware = toDoubleOpt(m.get("s_SU"));
        if (m.containsKey("punteggioInfoRiparazione")) this.punteggioInfoRiparazione = toDoubleOpt(m.get("punteggioInfoRiparazione"));
        if (this.punteggioInfoRiparazione == null && m.containsKey("s_RI")) this.punteggioInfoRiparazione = toDoubleOpt(m.get("s_RI"));

        if (m.containsKey("linkDisponibilitaPezziRicambio")) this.linkDisponibilitaPezziRicambio = strOrNull(m.get("linkDisponibilitaPezziRicambio"));
        if (m.containsKey("linkIstruzioniRiparazione")) this.linkIstruzioniRiparazione = strOrNull(m.get("linkIstruzioniRiparazione"));
        if (m.containsKey("linkPrezziIndicativi")) this.linkPrezziIndicativi = strOrNull(m.get("linkPrezziIndicativi"));
        if (m.containsKey("durataMinimaGaranziaMesi")) this.durataMinimaGaranziaMesi = toIntOpt(m.get("durataMinimaGaranziaMesi"));

        if (m.containsKey("fornitoreNome")) this.fornitoreNome = strOrNull(m.get("fornitoreNome"));
        if (m.containsKey("fornitoreSitoWeb")) this.fornitoreSitoWeb = strOrNull(m.get("fornitoreSitoWeb"));
        if (m.containsKey("assistenzaNome")) this.assistenzaNome = strOrNull(m.get("assistenzaNome"));
        if (m.containsKey("assistenzaEmail")) this.assistenzaEmail = strOrNull(m.get("assistenzaEmail"));
        if (m.containsKey("assistenzaTelefono")) this.assistenzaTelefono = strOrNull(m.get("assistenzaTelefono"));
        if (m.containsKey("assistenzaIndirizzo")) this.assistenzaIndirizzo = strOrNull(m.get("assistenzaIndirizzo"));
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("uuid", uuid != null ? uuid.toString() : null);
        m.put("formatoNormativo", "REGOLAMENTO DELEGATO (UE) 2023/1669");
        m.put("numeroRegistrazioneEPREL", numeroRegistrazioneEPREL);
        m.put("qrUrlEPREL", qrUrlEPREL);
        m.put("dataImmissioneMercatoUE", dataImmissioneMercatoUE);
        m.put("titolo", titolo);
        m.put("marchio", marchio);
        m.put("marca", marchio);
        m.put("identificativoModello", identificativoModello);
        m.put("modello", identificativoModello);
        m.put("annoProduzione", annoProduzione);

        // Parametri generali (4–18)
        m.put("tipoDispositivo", tipoDispositivo);
        m.put("sistemaOperativo", sistemaOperativo);
        m.put("classeEfficienzaEnergetica", classeEfficienzaEnergetica);
        m.put("batteriaSostituibileUtente", batteriaSostituibileUtente);
        m.put("durataBatteriaPerCicloOre", durataBatteriaPerCicloOre);
        m.put("durataBatteriaCicli", durataBatteriaCicli);
        m.put("capacitaNominaleBatteriaMah", capacitaNominaleBatteriaMah);
        m.put("commercializzatoConCustodiaProtettiva", commercializzatoConCustodiaProtettiva);
        m.put("caduteLibereSenzaDifetti", caduteLibereSenzaDifetti);
        m.put("caduteLibereStatoEsteso", caduteLibereStatoEsteso);
        m.put("classeAffidabilitaCadutaLibera", classeAffidabilitaCadutaLibera);
        m.put("gradoProtezioneIP", gradoProtezioneIP);
        m.put("profonditaImmersioneAcquaMetri", profonditaImmersioneAcquaMetri);
        m.put("resistenzaGraffiMohs", resistenzaGraffiMohs);
        m.put("caricabatteriePotenzaRichiestaW", caricabatteriePotenzaRichiestaW);
        m.put("caricabatterieTipoPresa", caricabatterieTipoPresa);

        // Riparabilità (19–24)
        m.put("anniAggiornamentiOSGarantiti", anniAggiornamentiOSGarantiti);
        m.put("classeRiparabilitaUE", classeRiparabilitaUE);
        m.put("indiceUE", indiceUE);
        m.put("indiceUECalcolato", calcolaIndiceUedaSottoPunteggi());
        m.put("punteggioProfonditaSmontaggio", punteggioProfonditaSmontaggio);
        m.put("punteggioElementiFissaggio", punteggioElementiFissaggio);
        m.put("punteggioTipoAttrezzi", punteggioTipoAttrezzi);
        m.put("punteggioPezziRicambio", punteggioPezziRicambio);
        m.put("punteggioAggiornamentiSoftware", punteggioAggiornamentiSoftware);
        m.put("punteggioInfoRiparazione", punteggioInfoRiparazione);
        m.put("linkDisponibilitaPezziRicambio", linkDisponibilitaPezziRicambio);
        m.put("linkIstruzioniRiparazione", linkIstruzioniRiparazione);
        m.put("linkPrezziIndicativi", linkPrezziIndicativi);

        // Informazioni supplementari (25) e fornitore
        m.put("durataMinimaGaranziaMesi", durataMinimaGaranziaMesi);
        m.put("fornitoreNome", fornitoreNome);
        m.put("fornitoreSitoWeb", fornitoreSitoWeb);
        m.put("assistenzaNome", assistenzaNome);
        m.put("assistenzaEmail", assistenzaEmail);
        m.put("assistenzaTelefono", assistenzaTelefono);
        m.put("assistenzaIndirizzo", assistenzaIndirizzo);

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
        d.titolo = strOrNull(m.get("titolo"));
        d.marchio = firstString(m, "marchio", "marca");
        d.identificativoModello = firstString(m, "identificativoModello", "modello");
        d.annoProduzione = toInt(m.get("annoProduzione"), 2026);
        d.indiceUE = toFloat(m.get("indiceUE"));
        d.statoPubblicazione = firstString(m, "statoPubblicazione");
        if (d.statoPubblicazione == null) d.statoPubblicazione = "PUBBLICATO";
        if (m.get("createdAt") instanceof Number n) d.createdAt = n.longValue();
        if (m.get("updatedAt") instanceof Number n) d.updatedAt = n.longValue();
        d.rawQrPayload = strOrNull(m.get("rawQrPayload"));
        d.applyExtendedFields(m);
        if (d.classeRiparabilitaUE == null && d.indiceUE != null) {
            d.classeRiparabilitaUE = calcolaClasseDaIndice(d.indiceUE);
        }
        return d;
    }

    // ---- Helper parsing ----
    private static String extractAfterLabel(String text, String regex) {
        Matcher mat = Pattern.compile(regex).matcher(text);
        return mat.find() ? mat.group(1).trim() : null;
    }

    private static float parseItFloat(String s) {
        return Float.parseFloat(s.replace(" ", "").replace(',', '.'));
    }

    private static Double parseItDoubleOpt(String s) {
        if (s == null || s.isBlank()) return null;
        return Double.parseDouble(s.replace(" ", "").replace(',', '.'));
    }

    private static Integer parseItIntOpt(String s) {
        if (s == null || s.isBlank()) return null;
        return Integer.parseInt(s.replace(" ", "").trim());
    }

    private static String firstString(Map<String, Object> m, String... keys) {
        for (String k : keys) {
            Object v = m.get(k);
            if (v != null && !String.valueOf(v).isBlank()) return String.valueOf(v);
        }
        return null;
    }

    private static String strOrNull(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private static Float toFloat(Object v) {
        if (v instanceof Number n) return n.floatValue();
        if (v instanceof String s && !s.isBlank()) return parseItFloat(s);
        return null;
    }

    private static Double toDoubleOpt(Object v) {
        if (v instanceof Number n) return n.doubleValue();
        if (v instanceof String s && !s.isBlank()) return parseItDoubleOpt(s);
        return null;
    }

    private static Integer toIntOpt(Object v) {
        if (v instanceof Number n) return n.intValue();
        if (v instanceof String s && !s.isBlank()) return parseItIntOpt(s);
        return null;
    }

    private static int toInt(Object v, int def) {
        Integer opt = toIntOpt(v);
        return opt != null ? opt : def;
    }

    private static boolean toBool(Object v) {
        if (v instanceof Boolean b) return b;
        if (v instanceof String s) {
            String low = s.trim().toLowerCase();
            return low.equals("true") || low.equals("si") || low.equals("sì") || low.equals("1");
        }
        return false;
    }

    private static float round2Float(float v) {
        return Math.round(v * 100.0f) / 100.0f;
    }

    // ---- Getter / Setter ----
    public UUID getUuid() { return uuid; }
    public void setUuid(UUID uuid) { this.uuid = uuid; }
    public String getTitolo() { return titolo; }
    public Float getIndiceUE() { return indiceUE; }
    public String getStatoPubblicazione() { return statoPubblicazione; }
    public long getCreatedAt() { return createdAt; }
    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }
    public String getRawQrPayload() { return rawQrPayload; }

    public String getNumeroRegistrazioneEPREL() { return numeroRegistrazioneEPREL; }
    public void setNumeroRegistrazioneEPREL(String v) { this.numeroRegistrazioneEPREL = v; }
    public String getQrUrlEPREL() { return qrUrlEPREL; }
    public void setQrUrlEPREL(String v) { this.qrUrlEPREL = v; }
    public String getDataImmissioneMercatoUE() { return dataImmissioneMercatoUE; }
    public void setDataImmissioneMercatoUE(String v) { this.dataImmissioneMercatoUE = v; }

    public String getMarchio() { return marchio; }
    public String getMarca() { return marchio; }
    public String getIdentificativoModello() { return identificativoModello; }
    public String getModello() { return identificativoModello; }
    public int getAnnoProduzione() { return annoProduzione; }

    public String getTipoDispositivo() { return tipoDispositivo; }
    public void setTipoDispositivo(String v) { this.tipoDispositivo = v; }
    public String getSistemaOperativo() { return sistemaOperativo; }
    public void setSistemaOperativo(String v) { this.sistemaOperativo = v; }
    public String getClasseEfficienzaEnergetica() { return classeEfficienzaEnergetica; }
    public void setClasseEfficienzaEnergetica(String v) { this.classeEfficienzaEnergetica = v; }
    public boolean isBatteriaSostituibileUtente() { return batteriaSostituibileUtente; }
    public void setBatteriaSostituibileUtente(boolean v) { this.batteriaSostituibileUtente = v; }
    public Integer getDurataBatteriaPerCicloOre() { return durataBatteriaPerCicloOre; }
    public void setDurataBatteriaPerCicloOre(Integer v) { this.durataBatteriaPerCicloOre = v; }
    public Integer getDurataBatteriaCicli() { return durataBatteriaCicli; }
    public void setDurataBatteriaCicli(Integer v) { this.durataBatteriaCicli = v; }
    public Integer getCapacitaNominaleBatteriaMah() { return capacitaNominaleBatteriaMah; }
    public void setCapacitaNominaleBatteriaMah(Integer v) { this.capacitaNominaleBatteriaMah = v; }
    public boolean isCommercializzatoConCustodiaProtettiva() { return commercializzatoConCustodiaProtettiva; }
    public void setCommercializzatoConCustodiaProtettiva(boolean v) { this.commercializzatoConCustodiaProtettiva = v; }
    public Integer getCaduteLibereSenzaDifetti() { return caduteLibereSenzaDifetti; }
    public void setCaduteLibereSenzaDifetti(Integer v) { this.caduteLibereSenzaDifetti = v; }
    public Integer getCaduteLibereStatoEsteso() { return caduteLibereStatoEsteso; }
    public void setCaduteLibereStatoEsteso(Integer v) { this.caduteLibereStatoEsteso = v; }
    public String getClasseAffidabilitaCadutaLibera() { return classeAffidabilitaCadutaLibera; }
    public void setClasseAffidabilitaCadutaLibera(String v) { this.classeAffidabilitaCadutaLibera = v; }
    public String getGradoProtezioneIP() { return gradoProtezioneIP; }
    public void setGradoProtezioneIP(String v) { this.gradoProtezioneIP = v; }
    public Double getProfonditaImmersioneAcquaMetri() { return profonditaImmersioneAcquaMetri; }
    public void setProfonditaImmersioneAcquaMetri(Double v) { this.profonditaImmersioneAcquaMetri = v; }
    public Integer getResistenzaGraffiMohs() { return resistenzaGraffiMohs; }
    public void setResistenzaGraffiMohs(Integer v) { this.resistenzaGraffiMohs = v; }
    public Integer getCaricabatteriePotenzaRichiestaW() { return caricabatteriePotenzaRichiestaW; }
    public void setCaricabatteriePotenzaRichiestaW(Integer v) { this.caricabatteriePotenzaRichiestaW = v; }
    public String getCaricabatterieTipoPresa() { return caricabatterieTipoPresa; }
    public void setCaricabatterieTipoPresa(String v) { this.caricabatterieTipoPresa = v; }

    public Integer getAnniAggiornamentiOSGarantiti() { return anniAggiornamentiOSGarantiti; }
    public void setAnniAggiornamentiOSGarantiti(Integer v) { this.anniAggiornamentiOSGarantiti = v; }
    public String getClasseRiparabilitaUE() { return classeRiparabilitaUE; }
    public void setClasseRiparabilitaUE(String v) { this.classeRiparabilitaUE = v; }
    public Double getPunteggioProfonditaSmontaggio() { return punteggioProfonditaSmontaggio; }
    public void setPunteggioProfonditaSmontaggio(Double v) { this.punteggioProfonditaSmontaggio = v; }
    public Double getPunteggioElementiFissaggio() { return punteggioElementiFissaggio; }
    public void setPunteggioElementiFissaggio(Double v) { this.punteggioElementiFissaggio = v; }
    public Double getPunteggioTipoAttrezzi() { return punteggioTipoAttrezzi; }
    public void setPunteggioTipoAttrezzi(Double v) { this.punteggioTipoAttrezzi = v; }
    public Double getPunteggioPezziRicambio() { return punteggioPezziRicambio; }
    public void setPunteggioPezziRicambio(Double v) { this.punteggioPezziRicambio = v; }
    public Double getPunteggioAggiornamentiSoftware() { return punteggioAggiornamentiSoftware; }
    public void setPunteggioAggiornamentiSoftware(Double v) { this.punteggioAggiornamentiSoftware = v; }
    public Double getPunteggioInfoRiparazione() { return punteggioInfoRiparazione; }
    public void setPunteggioInfoRiparazione(Double v) { this.punteggioInfoRiparazione = v; }
    public String getLinkDisponibilitaPezziRicambio() { return linkDisponibilitaPezziRicambio; }
    public void setLinkDisponibilitaPezziRicambio(String v) { this.linkDisponibilitaPezziRicambio = v; }
    public String getLinkIstruzioniRiparazione() { return linkIstruzioniRiparazione; }
    public void setLinkIstruzioniRiparazione(String v) { this.linkIstruzioniRiparazione = v; }
    public String getLinkPrezziIndicativi() { return linkPrezziIndicativi; }
    public void setLinkPrezziIndicativi(String v) { this.linkPrezziIndicativi = v; }
    public Integer getDurataMinimaGaranziaMesi() { return durataMinimaGaranziaMesi; }
    public void setDurataMinimaGaranziaMesi(Integer v) { this.durataMinimaGaranziaMesi = v; }

    public String getFornitoreNome() { return fornitoreNome; }
    public void setFornitoreNome(String v) { this.fornitoreNome = v; }
    public String getFornitoreSitoWeb() { return fornitoreSitoWeb; }
    public void setFornitoreSitoWeb(String v) { this.fornitoreSitoWeb = v; }
    public String getAssistenzaNome() { return assistenzaNome; }
    public void setAssistenzaNome(String v) { this.assistenzaNome = v; }
    public String getAssistenzaEmail() { return assistenzaEmail; }
    public void setAssistenzaEmail(String v) { this.assistenzaEmail = v; }
    public String getAssistenzaTelefono() { return assistenzaTelefono; }
    public void setAssistenzaTelefono(String v) { this.assistenzaTelefono = v; }
    public String getAssistenzaIndirizzo() { return assistenzaIndirizzo; }
    public void setAssistenzaIndirizzo(String v) { this.assistenzaIndirizzo = v; }
}
