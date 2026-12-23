package it.poliba.twogood2bewasted.service;

import it.poliba.twogood2bewasted.model.DigitalProductPassport;
import it.poliba.twogood2bewasted.storage.JsonUtil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Registro locale delle Schede informative del prodotto ufficiali EPREL
 * (Regolamento Delegato UE 2023/1669).
 *
 * Include come riferimento primario la scheda ufficiale Samsung SM-F976B (EPREL 2600776).
 */
public final class EprelRegistry {
    private static final Map<String, Map<String, Object>> CATALOG = new LinkedHashMap<>();

    static {
        // 1. Samsung SM-F976B — EPREL 2600776 (tutti i 25 campi dal PDF ufficiale allegato)
        Map<String, Object> smF976b = new LinkedHashMap<>();
        smF976b.put("numeroRegistrazioneEPREL", "2600776");
        smF976b.put("qrUrlEPREL", "https://eprel.ec.europa.eu/qr/2600776");
        smF976b.put("dataImmissioneMercatoUE", "22/07/2026");
        smF976b.put("marchio", "Samsung");
        smF976b.put("identificativoModello", "SM-F976B");
        smF976b.put("titolo", "Samsung SM-F976B");
        smF976b.put("annoProduzione", 2026);
        smF976b.put("tipoDispositivo", "Smartphone");
        smF976b.put("sistemaOperativo", "Android");
        smF976b.put("classeEfficienzaEnergetica", "A");
        smF976b.put("batteriaSostituibileUtente", true);
        smF976b.put("durataBatteriaPerCicloOre", 51);
        smF976b.put("durataBatteriaCicli", 1200);
        smF976b.put("capacitaNominaleBatteriaMah", 4854);
        smF976b.put("commercializzatoConCustodiaProtettiva", false);
        smF976b.put("caduteLibereSenzaDifetti", 210);
        smF976b.put("caduteLibereStatoEsteso", 45);
        smF976b.put("classeAffidabilitaCadutaLibera", "A");
        smF976b.put("gradoProtezioneIP", "IP48");
        smF976b.put("profonditaImmersioneAcquaMetri", 1.50);
        smF976b.put("resistenzaGraffiMohs", 1);
        smF976b.put("caricabatteriePotenzaRichiestaW", 10);
        smF976b.put("caricabatterieTipoPresa", "USB-C");
        smF976b.put("anniAggiornamentiOSGarantiti", 5);
        smF976b.put("classeRiparabilitaUE", "C");
        smF976b.put("indiceUE", 2.78);
        smF976b.put("punteggioProfonditaSmontaggio", 1.63);
        smF976b.put("punteggioElementiFissaggio", 3.00);
        smF976b.put("punteggioTipoAttrezzi", 2.86);
        smF976b.put("punteggioPezziRicambio", 4.00);
        smF976b.put("punteggioAggiornamentiSoftware", 1.00);
        smF976b.put("punteggioInfoRiparazione", 5.00);
        smF976b.put("linkDisponibilitaPezziRicambio", "https://www.samsung.com/uk/support/self-repair-and-spare-parts/");
        smF976b.put("linkIstruzioniRiparazione", "https://www.samsung.com");
        smF976b.put("linkPrezziIndicativi", "https://www.samsung.com/uk/support/self-repair-and-spare-parts/");
        smF976b.put("durataMinimaGaranziaMesi", 24);
        smF976b.put("fornitoreNome", "SAMSUNG ELECTRONICS (UK) LIMITED (Fabbricante)");
        smF976b.put("fornitoreSitoWeb", "");
        smF976b.put("assistenzaNome", "Public Contact");
        smF976b.put("assistenzaEmail", "eprel@samsung.com");
        smF976b.put("assistenzaTelefono", "n/a");
        smF976b.put("assistenzaIndirizzo", "PO Box 12987, Dublin, Irlanda");
        smF976b.put("statoPubblicazione", "PUBBLICATO");
        CATALOG.put("2600776", smF976b);

        // 2. Fairphone 5 5G — Classe A (Indice UE 4,60)
        Map<String, Object> fp5 = new LinkedHashMap<>();
        fp5.put("numeroRegistrazioneEPREL", "2601105");
        fp5.put("qrUrlEPREL", "https://eprel.ec.europa.eu/qr/2601105");
        fp5.put("dataImmissioneMercatoUE", "14/09/2025");
        fp5.put("marchio", "Fairphone");
        fp5.put("identificativoModello", "FP5");
        fp5.put("titolo", "Fairphone 5 5G");
        fp5.put("annoProduzione", 2025);
        fp5.put("tipoDispositivo", "Smartphone");
        fp5.put("sistemaOperativo", "Android");
        fp5.put("classeEfficienzaEnergetica", "B");
        fp5.put("batteriaSostituibileUtente", true);
        fp5.put("durataBatteriaPerCicloOre", 46);
        fp5.put("durataBatteriaCicli", 1000);
        fp5.put("capacitaNominaleBatteriaMah", 4200);
        fp5.put("commercializzatoConCustodiaProtettiva", false);
        fp5.put("caduteLibereSenzaDifetti", 180);
        fp5.put("caduteLibereStatoEsteso", null);
        fp5.put("classeAffidabilitaCadutaLibera", "A");
        fp5.put("gradoProtezioneIP", "IP55");
        fp5.put("profonditaImmersioneAcquaMetri", null);
        fp5.put("resistenzaGraffiMohs", 5);
        fp5.put("caricabatteriePotenzaRichiestaW", 15);
        fp5.put("caricabatterieTipoPresa", "USB-C");
        fp5.put("anniAggiornamentiOSGarantiti", 8);
        fp5.put("classeRiparabilitaUE", "A");
        fp5.put("indiceUE", 4.60);
        fp5.put("punteggioProfonditaSmontaggio", 4.80);
        fp5.put("punteggioElementiFissaggio", 4.60);
        fp5.put("punteggioTipoAttrezzi", 4.50);
        fp5.put("punteggioPezziRicambio", 4.50);
        fp5.put("punteggioAggiornamentiSoftware", 4.50);
        fp5.put("punteggioInfoRiparazione", 4.60);
        fp5.put("linkDisponibilitaPezziRicambio", "https://shop.fairphone.com/spare-parts");
        fp5.put("linkIstruzioniRiparazione", "https://support.fairphone.com");
        fp5.put("linkPrezziIndicativi", "https://shop.fairphone.com/spare-parts");
        fp5.put("durataMinimaGaranziaMesi", 60);
        fp5.put("fornitoreNome", "Fairphone B.V.");
        fp5.put("fornitoreSitoWeb", "https://www.fairphone.com");
        fp5.put("assistenzaNome", "Fairphone Customer Support");
        fp5.put("assistenzaEmail", "support@fairphone.com");
        fp5.put("assistenzaTelefono", "n/a");
        fp5.put("assistenzaIndirizzo", "Jollemanhof 17, Amsterdam, Paesi Bassi");
        fp5.put("statoPubblicazione", "PUBBLICATO");
        CATALOG.put("2601105", fp5);

        // 3. Google Pixel 8 — Classe B (Indice UE 4,10)
        Map<String, Object> pixel8 = new LinkedHashMap<>();
        pixel8.put("numeroRegistrazioneEPREL", "2600891");
        pixel8.put("qrUrlEPREL", "https://eprel.ec.europa.eu/qr/2600891");
        pixel8.put("dataImmissioneMercatoUE", "12/10/2025");
        pixel8.put("marchio", "Google");
        pixel8.put("identificativoModello", "GKWS6");
        pixel8.put("titolo", "Google Pixel 8");
        pixel8.put("annoProduzione", 2025);
        pixel8.put("tipoDispositivo", "Smartphone");
        pixel8.put("sistemaOperativo", "Android");
        pixel8.put("classeEfficienzaEnergetica", "B");
        pixel8.put("batteriaSostituibileUtente", false);
        pixel8.put("durataBatteriaPerCicloOre", 42);
        pixel8.put("durataBatteriaCicli", 1000);
        pixel8.put("capacitaNominaleBatteriaMah", 4575);
        pixel8.put("commercializzatoConCustodiaProtettiva", false);
        pixel8.put("caduteLibereSenzaDifetti", 190);
        pixel8.put("caduteLibereStatoEsteso", null);
        pixel8.put("classeAffidabilitaCadutaLibera", "A");
        pixel8.put("gradoProtezioneIP", "IP68");
        pixel8.put("profonditaImmersioneAcquaMetri", 1.50);
        pixel8.put("resistenzaGraffiMohs", 5);
        pixel8.put("caricabatteriePotenzaRichiestaW", 27);
        pixel8.put("caricabatterieTipoPresa", "USB-C");
        pixel8.put("anniAggiornamentiOSGarantiti", 7);
        pixel8.put("classeRiparabilitaUE", "B");
        pixel8.put("indiceUE", 4.10);
        pixel8.put("punteggioProfonditaSmontaggio", 3.80);
        pixel8.put("punteggioElementiFissaggio", 4.00);
        pixel8.put("punteggioTipoAttrezzi", 4.20);
        pixel8.put("punteggioPezziRicambio", 4.00);
        pixel8.put("punteggioAggiornamentiSoftware", 4.50);
        pixel8.put("punteggioInfoRiparazione", 4.30);
        pixel8.put("linkDisponibilitaPezziRicambio", "https://store.google.com/repair");
        pixel8.put("linkIstruzioniRiparazione", "https://support.google.com/pixelphone");
        pixel8.put("linkPrezziIndicativi", "https://www.ifixit.com/Parts/Google_Pixel_8");
        pixel8.put("durataMinimaGaranziaMesi", 24);
        pixel8.put("fornitoreNome", "Google Commerce Limited");
        fp5.putIfAbsent("fornitoreSitoWeb", "");
        pixel8.put("fornitoreSitoWeb", "https://store.google.com");
        pixel8.put("assistenzaNome", "Google Hardware Support");
        pixel8.put("assistenzaEmail", "eprel-compliance@google.com");
        pixel8.put("assistenzaTelefono", "n/a");
        pixel8.put("assistenzaIndirizzo", "Gordon House, Barrow Street, Dublin, Irlanda");
        pixel8.put("statoPubblicazione", "PUBBLICATO");
        CATALOG.put("2600891", pixel8);

        // 4. Samsung Galaxy S24 — Classe B (Indice UE 3,75)
        Map<String, Object> s24 = new LinkedHashMap<>();
        s24.put("numeroRegistrazioneEPREL", "2600412");
        s24.put("qrUrlEPREL", "https://eprel.ec.europa.eu/qr/2600412");
        s24.put("dataImmissioneMercatoUE", "31/01/2025");
        s24.put("marchio", "Samsung");
        s24.put("identificativoModello", "SM-S921B");
        s24.put("titolo", "Samsung Galaxy S24");
        s24.put("annoProduzione", 2025);
        s24.put("tipoDispositivo", "Smartphone");
        s24.put("sistemaOperativo", "Android");
        s24.put("classeEfficienzaEnergetica", "B");
        s24.put("batteriaSostituibileUtente", false);
        s24.put("durataBatteriaPerCicloOre", 44);
        s24.put("durataBatteriaCicli", 1200);
        s24.put("capacitaNominaleBatteriaMah", 4000);
        s24.put("commercializzatoConCustodiaProtettiva", false);
        s24.put("caduteLibereSenzaDifetti", 195);
        s24.put("caduteLibereStatoEsteso", null);
        s24.put("classeAffidabilitaCadutaLibera", "A");
        s24.put("gradoProtezioneIP", "IP68");
        s24.put("profonditaImmersioneAcquaMetri", 1.50);
        s24.put("resistenzaGraffiMohs", 5);
        s24.put("caricabatteriePotenzaRichiestaW", 25);
        s24.put("caricabatterieTipoPresa", "USB-C");
        s24.put("anniAggiornamentiOSGarantiti", 7);
        s24.put("classeRiparabilitaUE", "B");
        s24.put("indiceUE", 3.75);
        s24.put("punteggioProfonditaSmontaggio", 3.20);
        s24.put("punteggioElementiFissaggio", 3.60);
        s24.put("punteggioTipoAttrezzi", 3.80);
        s24.put("punteggioPezziRicambio", 4.00);
        s24.put("punteggioAggiornamentiSoftware", 4.20);
        s24.put("punteggioInfoRiparazione", 4.00);
        s24.put("linkDisponibilitaPezziRicambio", "https://www.samsung.com/uk/support/self-repair-and-spare-parts/");
        s24.put("linkIstruzioniRiparazione", "https://www.samsung.com");
        s24.put("linkPrezziIndicativi", "https://www.samsung.com/uk/support/self-repair-and-spare-parts/");
        s24.put("durataMinimaGaranziaMesi", 24);
        s24.put("fornitoreNome", "SAMSUNG ELECTRONICS (UK) LIMITED (Fabbricante)");
        s24.put("fornitoreSitoWeb", "");
        s24.put("assistenzaNome", "Public Contact");
        s24.put("assistenzaEmail", "eprel@samsung.com");
        s24.put("assistenzaTelefono", "n/a");
        s24.put("assistenzaIndirizzo", "PO Box 12987, Dublin, Irlanda");
        s24.put("statoPubblicazione", "PUBBLICATO");
        CATALOG.put("2600412", s24);

        // 5. Xiaomi Redmi Note 13 — Classe C (Indice UE 3,05)
        Map<String, Object> rn13 = new LinkedHashMap<>();
        rn13.put("numeroRegistrazioneEPREL", "2600530");
        rn13.put("qrUrlEPREL", "https://eprel.ec.europa.eu/qr/2600530");
        rn13.put("dataImmissioneMercatoUE", "15/01/2025");
        rn13.put("marchio", "Xiaomi");
        rn13.put("identificativoModello", "23129RAA4G");
        rn13.put("titolo", "Xiaomi Redmi Note 13");
        rn13.put("annoProduzione", 2025);
        rn13.put("tipoDispositivo", "Smartphone");
        rn13.put("sistemaOperativo", "Android");
        rn13.put("classeEfficienzaEnergetica", "C");
        rn13.put("batteriaSostituibileUtente", false);
        rn13.put("durataBatteriaPerCicloOre", 48);
        rn13.put("durataBatteriaCicli", 1000);
        rn13.put("capacitaNominaleBatteriaMah", 5000);
        rn13.put("commercializzatoConCustodiaProtettiva", true);
        rn13.put("caduteLibereSenzaDifetti", 120);
        rn13.put("caduteLibereStatoEsteso", null);
        rn13.put("classeAffidabilitaCadutaLibera", "B");
        rn13.put("gradoProtezioneIP", "IP54");
        rn13.put("profonditaImmersioneAcquaMetri", null);
        rn13.put("resistenzaGraffiMohs", 4);
        rn13.put("caricabatteriePotenzaRichiestaW", 33);
        rn13.put("caricabatterieTipoPresa", "USB-C");
        rn13.put("anniAggiornamentiOSGarantiti", 4);
        rn13.put("classeRiparabilitaUE", "C");
        rn13.put("indiceUE", 3.05);
        rn13.put("punteggioProfonditaSmontaggio", 2.40);
        rn13.put("punteggioElementiFissaggio", 3.00);
        rn13.put("punteggioTipoAttrezzi", 3.10);
        rn13.put("punteggioPezziRicambio", 3.50);
        rn13.put("punteggioAggiornamentiSoftware", 2.80);
        rn13.put("punteggioInfoRiparazione", 4.00);
        rn13.put("linkDisponibilitaPezziRicambio", "https://www.mi.com/it/support/spare-parts/");
        rn13.put("linkIstruzioniRiparazione", "https://www.mi.com/it/support/");
        rn13.put("linkPrezziIndicativi", "https://www.mi.com/it/support/spare-parts/");
        rn13.put("durataMinimaGaranziaMesi", 24);
        rn13.put("fornitoreNome", "Xiaomi Technology Netherlands B.V.");
        rn13.put("fornitoreSitoWeb", "https://www.mi.com");
        rn13.put("assistenzaNome", "Xiaomi EU Compliance");
        rn13.put("assistenzaEmail", "contact@xiaomi.eu");
        rn13.put("assistenzaTelefono", "n/a");
        rn13.put("assistenzaIndirizzo", "Prinses Beatrixlaan 582, The Hague, Paesi Bassi");
        rn13.put("statoPubblicazione", "PUBBLICATO");
        CATALOG.put("2600530", rn13);
    }

    private EprelRegistry() {}

    public static DigitalProductPassport risolviDaQrUrlOCodice(String input, UUID uuidPratica) {
        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException("URL o codice EPREL vuoto");
        }
        Matcher m = Pattern.compile("(\\d{5,10})").matcher(input.trim());
        if (!m.find()) {
            throw new IllegalArgumentException("Codice di registrazione EPREL non trovato in: " + input);
        }
        String code = m.group(1);
        Map<String, Object> template = CATALOG.get(code);
        if (template == null) {
            throw new IllegalArgumentException("Numero EPREL " + code + " non presente nel registro locale. Incolla il JSON o il testo completo della scheda UE 2023/1669.");
        }
        Map<String, Object> copy = new LinkedHashMap<>(template);
        UUID resolvedUuid = uuidPratica != null ? uuidPratica : UUID.randomUUID();
        copy.put("uuid", resolvedUuid.toString());
        copy.put("rawQrPayload", input.trim());
        long now = System.currentTimeMillis();
        copy.put("createdAt", now);
        copy.put("updatedAt", now);
        return DigitalProductPassport.fromMap(copy);
    }

    public static String getJsonScheda(String numeroEprel) {
        Map<String, Object> template = CATALOG.get(numeroEprel);
        if (template == null) {
            throw new IllegalArgumentException("Scheda EPREL non trovata: " + numeroEprel);
        }
        return JsonUtil.prettyPrint(template);
    }

    public static List<Map<String, Object>> listPresets() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> item : CATALOG.values()) {
            Map<String, Object> p = new LinkedHashMap<>();
            String code = String.valueOf(item.get("numeroRegistrazioneEPREL"));
            String marchio = String.valueOf(item.get("marchio"));
            String mod = String.valueOf(item.get("identificativoModello"));
            String cl = String.valueOf(item.get("classeRiparabilitaUE"));
            String idx = String.format(java.util.Locale.ROOT, "%.2f", ((Number) item.get("indiceUE")).doubleValue()).replace('.', ',');
            p.put("numeroRegistrazioneEPREL", code);
            p.put("qrUrlEPREL", item.get("qrUrlEPREL"));
            p.put("label", marchio + " " + mod + " — EPREL " + code + " (Classe " + cl + ", Indice UE " + idx + ")");
            p.put("qrPayload", JsonUtil.prettyPrint(item));
            out.add(p);
        }
        return out;
    }
}
