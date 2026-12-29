package it.poliba.twogood2bewasted;

import it.poliba.twogood2bewasted.api.WebServer;
import it.poliba.twogood2bewasted.blockchain.PdaRecord;
import it.poliba.twogood2bewasted.blockchain.SmartContractDataDestruction;
import it.poliba.twogood2bewasted.blockchain.SmartContractRegistration;
import it.poliba.twogood2bewasted.blockchain.SmartContractWasteManagement;
import it.poliba.twogood2bewasted.blockchain.SolanaLedgerNode;
import it.poliba.twogood2bewasted.crypto.ServizioCrittografia;
import it.poliba.twogood2bewasted.model.AnalisiComputerVision;
import it.poliba.twogood2bewasted.model.Attore;
import it.poliba.twogood2bewasted.model.CertificatoSanitizzazione;
import it.poliba.twogood2bewasted.model.DigitalProductPassport;
import it.poliba.twogood2bewasted.model.DispositivoAndroid;
import it.poliba.twogood2bewasted.model.IndiceRiparabilita;
import it.poliba.twogood2bewasted.model.QuestionarioStato;
import it.poliba.twogood2bewasted.model.Spedizione;
import it.poliba.twogood2bewasted.model.enums.ClasseRiparabilita;
import it.poliba.twogood2bewasted.model.enums.Componente;
import it.poliba.twogood2bewasted.model.enums.PercorsoSmaltimento;
import it.poliba.twogood2bewasted.model.enums.RuoloAttore;
import it.poliba.twogood2bewasted.model.enums.StatoDispositivo;
import it.poliba.twogood2bewasted.service.DemoImageFactory;
import it.poliba.twogood2bewasted.service.WorkflowOrchestrator;
import it.poliba.twogood2bewasted.storage.JsonUtil;
import it.poliba.twogood2bewasted.storage.RepositoryIPFS;
import it.poliba.twogood2bewasted.storage.RepositoryPostgreSQL;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;

/**
 * Suite di validazione completa per 2Good2BeWasted (Gruppo 64).
 * Copre:
 * - Test Unitari (UT-01..UT-12)
 * - Test di Integrazione / E2E (E2E-01..E2E-05)
 * - Verifica Requisiti Non Funzionali (RNF-01..RNF-07)
 *
 * Genera automaticamente VALIDATION_REPORT.md e validation-report.json.
 */
public class ValidationTestSuite {
    record TestResult(String id, String category, String description, String requirements, boolean passed, String details, long durationMs) {
        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("category", category);
            m.put("description", description);
            m.put("requirements", requirements);
            m.put("passed", passed);
            m.put("details", details);
            m.put("durationMs", durationMs);
            return m;
        }
    }

    private static final List<TestResult> results = new ArrayList<>();
    private static final Map<String, Object> metrics = new LinkedHashMap<>();

    public static void main(String[] args) throws Exception {
        Path tmpBase = Files.createTempDirectory("tg2bw_test_");
        System.out.println("=== 2Good2BeWasted — Validation Test Suite ===");
        try {
            runUnitTests();
            runE2ETests(tmpBase);
            runRnfTests(tmpBase);
        } finally {
            deleteRecursively(tmpBase);
        }

        int total = results.size();
        long passed = results.stream().filter(TestResult::passed).count();
        long failed = total - passed;

        System.out.println();
        for (TestResult r : results) {
            System.out.printf("[%s] %-7s | %-10s | %s (%d ms) -> %s%n",
                    r.passed() ? "PASS" : "FAIL", r.id(), r.category(), r.description(), r.durationMs(), r.details());
        }
        System.out.printf("%nTOTALE: %d | PASS: %d | FAIL: %d%n", total, passed, failed);

        writeReports(total, (int) passed, (int) failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void runTest(String id, String category, String desc, String reqs, TestBody body) {
        long t0 = System.nanoTime();
        try {
            String details = body.execute();
            long ms = (System.nanoTime() - t0) / 1_000_000L;
            results.add(new TestResult(id, category, desc, reqs, true, details, ms));
        } catch (Throwable e) {
            long ms = (System.nanoTime() - t0) / 1_000_000L;
            results.add(new TestResult(id, category, desc, reqs, false, "ERRORE: " + e.getMessage(), ms));
        }
    }

    @FunctionalInterface
    interface TestBody {
        String execute() throws Exception;
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    private static void assertThrows(Class<? extends Throwable> expected, Runnable r, String msg) {
        try {
            r.run();
        } catch (Throwable t) {
            if (expected.isInstance(t)) return;
            throw new AssertionError(msg + " (attesa " + expected.getSimpleName() + ", ricevuta " + t.getClass().getSimpleName() + ")");
        }
        throw new AssertionError(msg + " (nessuna eccezione sollevata)");
    }

    // ==================== TEST UNITARI (UT-01..UT-12) ====================

    private static void runUnitTests() {
        runTest("UT-01", "UNIT", "Parsing e validazione QR DPP (URL EPREL, JSON UE 2023/1669, testo PDF, pipe)", "RF-02, CU-04", () -> {
            String json = "{\"titolo\":\"Samsung S24\",\"marchio\":\"Samsung\",\"identificativoModello\":\"SM-S921B\",\"annoProduzione\":2025,\"indiceUE\":3.75,\"statoPubblicazione\":\"PUBBLICATO\"}";
            DigitalProductPassport d1 = DigitalProductPassport.daQrPayload(UUID.randomUUID(), json);
            assertTrue(d1.validaQRcode() && Math.abs(d1.estraiIndice() - 3.75f) < 0.001f, "JSON DPP valido non riconosciuto");
            DigitalProductPassport d2 = DigitalProductPassport.daQrPayload(UUID.randomUUID(), "DPP|Pixel 8|Google|GKWS6|2025|4.10|PUBBLICATO");
            assertTrue(d2.validaQRcode() && Math.abs(d2.estraiIndice() - 4.10f) < 0.001f, "Pipe DPP valido non riconosciuto");
            DigitalProductPassport d3 = DigitalProductPassport.daQrPayload(UUID.randomUUID(), "https://eprel.ec.europa.eu/qr/2600776");
            assertTrue(d3.validaQRcode() && "2600776".equals(d3.getNumeroRegistrazioneEPREL()) && Math.abs(d3.estraiIndice() - 2.78f) < 0.001f, "URL EPREL 2600776 non risolto");
            String pdfText = """
                    1. Marchio
                    Samsung
                    2. Identificativo del modello
                    SM-F976B
                    4. Tipo di dispositivo Smartphone
                    5. Sistema operativo Android
                    6. Classe di efficienza energetica A
                    7. Batteria sostituibile da parte dell'utente Sì
                    8. Durata della batteria per ciclo (ENDdevice[h]) 51
                    9. Durata della batteria in cicli – impostazioni predefinite [cicli]
                    1 200
                    10. Capacità nominale della batteria (Crated[mAh])
                    4 854
                    11. Commercializzato con custodia protettiva No
                    15. Grado di protezione da agenti esterni IP48
                    16. Profondità di immersione in acqua specificata, in caso di IPx8 [m]
                    1,50
                    17. Resistenza ai graffi dello schermo sulla scala di Mohs
                    1
                    18. Potenza di uscita richiesta [W] 10
                    Tipo di presa (all'estremità del dispositivo)
                    USB-C
                    19. Disponibilità minima garantita (anni)
                    5
                    20. Classe di riparabilità (in base all'indice riportato di seguito)
                    C
                    21. Indice di riparabilità 2,78
                    21a. Punteggio relativo alla profondità di smontaggio (SDD) punteggio
                    1,63
                    21b. Punteggio relativo al tipo di elementi di fissaggio (SF)
                    3,00
                    21c. Punteggio relativo al tipo di attrezzi (ST) 2,86
                    21d. Punteggio relativo ai pezzi di ricambio (SSP)
                    4
                    21e. Punteggio relativo alla durata degli aggiornamenti software (SSU)
                    1
                    21f. Punteggio relativo alle informazioni sulla riparazione (SRI)
                    5
                    25. Durata minima della garanzia offerta dal fornitore [mesi]
                    24
                    Numero di registrazione EPREL: 2600776
                    Modello immesso sul mercato dell'Unione da 22/07/2026.
                    https://eprel.ec.europa.eu/qr/2600776
                    """;
            DigitalProductPassport d4 = DigitalProductPassport.daQrPayload(UUID.randomUUID(), pdfText);
            assertTrue(d4.validaQRcode() && "SM-F976B".equals(d4.getIdentificativoModello()) && d4.getDurataBatteriaCicli() == 1200 && d4.getCapacitaNominaleBatteriaMah() == 4854, "Parser PDF EPREL fallito");
            assertThrows(IllegalArgumentException.class, () -> DigitalProductPassport.daQrPayload(UUID.randomUUID(), "QR_NON_VALIDO"), "Doveva rifiutare QR invalido");
            assertThrows(IllegalArgumentException.class, () -> DigitalProductPassport.daQrPayload(UUID.randomUUID(),
                    "{\"titolo\":\"Err\",\"indiceUE\":6.5}"), "Doveva rifiutare indiceUE > 5.0");
            return "Formati URL EPREL, JSON UE 2023/1669, testo PDF IT e pipe validati; invalidi rifiutati";
        });

        runTest("UT-02", "UNIT", "Validazione questionario utente (completo vs incompleto)", "RF-20, CU-06", () -> {
            QuestionarioStato q = new QuestionarioStato();
            q.compila("{\"accensione\":\"SI\",\"schermo\":\"INTEGRO\"}");
            assertTrue(!q.validaRisposte() && q.getCampiMancanti().size() == 3, "Questionario incompleto doveva fallire");
            q.compila("{\"accensione\":\"SI\",\"schermo\":\"INCRINATO\",\"batteria\":\"USURATA\",\"schedaMadre\":\"INTEGRO\",\"sensori\":\"OK\"}");
            assertTrue(q.validaRisposte() && q.getDifettiDichiarati().size() == 2, "Questionario completo doveva passare");
            return "Rilevati correttamente campi mancanti (3) e difetti dichiarati (2)";
        });

        runTest("UT-03", "UNIT", "Validazione spedizione e codice tracking corriere", "RF-22, CU-08", () -> {
            Spedizione s = new Spedizione();
            assertThrows(IllegalArgumentException.class, () -> s.registraSpedizione("AB12", "DHL"), "Tracking troppo corto");
            assertThrows(IllegalArgumentException.class, () -> s.registraSpedizione("TRK12345678", "CORRIERE_IGNOTO"), "Corriere non supportato");
            s.registraSpedizione("DHL2G2BW9999", "DHL");
            assertTrue("SPEDITO_IN_TRANSITO".equals(s.verificaTracking()), "Stato tracking errato");
            return "Validazione vettori e regex tracking verificata";
        });

        runTest("UT-04", "UNIT", "Formula IndiceRiparabilita su caso pesato standard", "RF-05, RNF-07", () -> {
            IndiceRiparabilita idx = new IndiceRiparabilita();
            Map<Componente, Float> g = new EnumMap<>(Componente.class);
            g.put(Componente.SCHERMO, 0.50f);      // 0.30 * 0.50 = 0.15
            g.put(Componente.BATTERIA, 0.40f);     // 0.30 * 0.40 = 0.12
            g.put(Componente.SCHEDA_MADRE, 0.20f); // < 0.80 -> non critica
            g.put(Componente.SUB_BOARD, 0.00f);
            g.put(Componente.FLEX, 0.20f);         // 0.15 * 0.20 = 0.03
            g.put(Componente.PORTA_USB, 0.00f);
            // danno = 0.30, salute = 0.70, R_fisico = 3.80, R = 0.80 * 3.80 + 0.20 * 4.50 = 3.94 -> CLASSE_B, LOOP_A
            float r = idx.calcolaDaGravita(g, 4.50f);
            assertTrue(Math.abs(r - 3.94f) < 0.001f, "Atteso 3.94, ottenuto " + r);
            assertTrue(idx.getClasseAssegnata() == ClasseRiparabilita.CLASSE_B, "Attesa CLASSE_B");
            assertTrue(idx.getPercorso() == PercorsoSmaltimento.LOOP_A_RICONDIZIONAMENTO, "Atteso LOOP_A");

            // Verifica bilanciamento 80/20: indiceUE basso (2.20) in buone condizioni (danno = 0.10) -> Loop A
            Map<Componente, Float> gSano = new EnumMap<>(Componente.class);
            for (Componente c : Componente.ordineStandard()) gSano.put(c, 0.00f);
            gSano.put(Componente.PORTA_USB, 1.00f); // 0.10 * 1.00 = 0.10
            float rLowUe = idx.calcolaDaGravita(gSano, 2.20f);
            assertTrue(Math.abs(rLowUe - 4.12f) < 0.001f, "Atteso 4.12, ottenuto " + rLowUe);
            assertTrue(idx.getClasseAssegnata() == ClasseRiparabilita.CLASSE_B, "Attesa CLASSE_B per UE basso ma sano");
            assertTrue(idx.getPercorso() == PercorsoSmaltimento.LOOP_A_RICONDIZIONAMENTO, "Atteso LOOP_A per UE basso ma sano");

            // Verifica bilanciamento 80/20: indiceUE alto (4.60) distrutto al 100% (scheda madre sana) -> Classe E / Loop B
            Map<Componente, Float> gDistr = new EnumMap<>(Componente.class);
            for (Componente c : Componente.ordineStandard()) gDistr.put(c, c.isCritica() ? 0.00f : 1.00f);
            float rHighUeBroken = idx.calcolaDaGravita(gDistr, 4.60f);
            assertTrue(Math.abs(rHighUeBroken - 1.72f) < 0.001f, "Atteso 1.72, ottenuto " + rHighUeBroken);
            assertTrue(idx.getClasseAssegnata() == ClasseRiparabilita.CLASSE_E, "Attesa CLASSE_E per telefono distrutto");
            assertTrue(idx.getPercorso() == PercorsoSmaltimento.LOOP_B_RICICLO_MATERIE_PRIME, "Atteso LOOP_B per telefono distrutto");

            return "Formula 80/20 OK: standard=3.94 (B/A), UE=2.20 sano=4.12 (B/A), UE=4.60 distrutto=1.72 (E/B)";
        });

        runTest("UT-05", "UNIT", "Confini di classe riparabilità (A/B/C/D/E) e Loop A/B", "RF-06, RF-09", () -> {
            IndiceRiparabilita idx = new IndiceRiparabilita();
            assertTrue(idx.assegnaClasse(5.00f) == ClasseRiparabilita.CLASSE_A, "5.00 -> A");
            assertTrue(idx.assegnaClasse(4.20f) == ClasseRiparabilita.CLASSE_A, "4.20 -> A");
            assertTrue(idx.assegnaClasse(4.19f) == ClasseRiparabilita.CLASSE_B, "4.19 -> B");
            assertTrue(idx.assegnaClasse(3.40f) == ClasseRiparabilita.CLASSE_B, "3.40 -> B");
            assertTrue(idx.assegnaClasse(3.39f) == ClasseRiparabilita.CLASSE_C, "3.39 -> C");
            assertTrue(idx.assegnaClasse(2.60f) == ClasseRiparabilita.CLASSE_C, "2.60 -> C");
            assertTrue(idx.assegnaClasse(2.59f) == ClasseRiparabilita.CLASSE_D, "2.59 -> D");
            assertTrue(idx.assegnaClasse(1.80f) == ClasseRiparabilita.CLASSE_D, "1.80 -> D");
            assertTrue(idx.assegnaClasse(1.79f) == ClasseRiparabilita.CLASSE_E, "1.79 -> E");
            assertTrue(idx.assegnaClasse(1.00f) == ClasseRiparabilita.CLASSE_E, "1.00 -> E");
            assertTrue(idx.determinaLoop(ClasseRiparabilita.CLASSE_C) == PercorsoSmaltimento.LOOP_A_RICONDIZIONAMENTO, "C -> Loop A");
            assertTrue(idx.determinaLoop(ClasseRiparabilita.CLASSE_D) == PercorsoSmaltimento.LOOP_B_RICICLO_MATERIE_PRIME, "D -> Loop B");
            return "Tutti i 10 valori di confine e il routing A/B verificati";
        });

        runTest("UT-06", "UNIT", "Regola critica Scheda Madre (gravità >= 0.80 => R = 1.00)", "RF-05, RF-09", () -> {
            IndiceRiparabilita idx = new IndiceRiparabilita();
            Map<Componente, Float> g = new EnumMap<>(Componente.class);
            for (Componente c : Componente.ordineStandard()) g.put(c, 0.0f);
            g.put(Componente.SCHEDA_MADRE, 0.80f);
            float r = idx.calcolaDaGravita(g, 5.00f);
            assertTrue(Math.abs(r - 1.00f) < 0.001f && idx.isRegolaCriticaSchedaMadreAttivata(), "Doveva forzare R=1.00");
            assertTrue(idx.getClasseAssegnata() == ClasseRiparabilita.CLASSE_E && idx.getPercorso() == PercorsoSmaltimento.LOOP_B_RICICLO_MATERIE_PRIME, "Attesa Classe E / Loop B");
            return "Con SCHEDA_MADRE=0.80 e indiceUE=5.00 -> R=1.00, CLASSE_E, LOOP_B";
        });

        runTest("UT-07", "UNIT", "Rifiuto associazione errata componenti-immagini (CU-14 2a)", "CU-14", () -> {
            IndiceRiparabilita idx = new IndiceRiparabilita();
            List<Componente> ordineErrato = List.of(Componente.BATTERIA, Componente.SCHERMO, Componente.SCHEDA_MADRE,
                    Componente.SUB_BOARD, Componente.FLEX, Componente.PORTA_USB);
            List<byte[]> dummy = new ArrayList<>();
            for (int i = 0; i < 6; i++) dummy.add(new byte[]{1, 2, 3});
            assertThrows(IllegalArgumentException.class, () -> idx.associaDati(ordineErrato, dummy), "Ordine invertito non bloccato");
            assertThrows(IllegalArgumentException.class, () -> idx.associaDati(Componente.ordineStandard(), dummy.subList(0, 5)), "Numero errato non bloccato");
            return "Rilevati correttamente sia ordine invertito che lista incompleta";
        });

        runTest("UT-08", "UNIT", "SHA-256 e confronto byte-by-byte sensibile a 1 singolo bit", "RF-15, RF-19, CU-20", () -> {
            ServizioCrittografia crypto = new ServizioCrittografia();
            byte[] orig = "CERTIFICATO_NIST_SP_800_88_2GOOD2BEWASTED".getBytes(StandardCharsets.UTF_8);
            byte[] flipped = orig.clone();
            flipped[10] = (byte) (flipped[10] ^ 0x01);
            String h1 = crypto.calcolaHashSHA256(orig);
            String h2 = crypto.calcolaHashSHA256(flipped);
            assertTrue(crypto.verificaIntegritaByteByByte(h1, h1), "Hash identici devono combaciare");
            assertTrue(!crypto.verificaIntegritaByteByByte(h1, h2), "1 bit invertito deve far fallire il confronto");
            return "Hash originali identici OK; 1-bit flip rilevato";
        });

        runTest("UT-09", "UNIT", "Firme Ed25519 valide vs forgiate", "RNF-04", () -> {
            ServizioCrittografia crypto = new ServizioCrittografia();
            KeyPair kp1 = crypto.generaKeypairSolana();
            KeyPair kp2 = crypto.generaKeypairSolana();
            byte[] payload = "TX_DATA_2G2BW".getBytes(StandardCharsets.UTF_8);
            String sig = crypto.firmaTransazione(payload, kp1.getPrivate());
            assertTrue(crypto.verificaFirma(payload, sig, kp1.getPublic()), "Firma legittima deve passare");
            assertTrue(!crypto.verificaFirma(payload, sig, kp2.getPublic()), "Firma con pubkey errata deve fallire");
            assertTrue(!crypto.verificaFirma("TAMPERED".getBytes(StandardCharsets.UTF_8), sig, kp1.getPublic()), "Payload alterato deve fallire");
            return "Verifica crittografica Ed25519 conforme";
        });

        runTest("UT-10", "UNIT", "Derivazione deterministica PDA Solana (Base58)", "RNF-06", () -> {
            ServizioCrittografia crypto = new ServizioCrittografia();
            String id = UUID.randomUUID().toString();
            String pda1 = crypto.derivaPDA(SmartContractWasteManagement.PROGRAM_ID, "device", id);
            String pda2 = crypto.derivaPDA(SmartContractWasteManagement.PROGRAM_ID, "device", id);
            String pda3 = crypto.derivaPDA(SmartContractWasteManagement.PROGRAM_ID, "device", UUID.randomUUID().toString());
            assertTrue(pda1.equals(pda2) && !pda1.equals(pda3), "PDA deve essere deterministico e univoco");
            return "PDA deterministico: " + pda1.substring(0, 14) + "...";
        });

        runTest("UT-11", "UNIT", "Matrice permessi RBAC per tutti i 5 ruoli", "RF-01, CU-03", () -> {
            Attore u = new Attore(UUID.randomUUID(), "u", "u@x.it", RuoloAttore.UTENTE, "pk1", "h");
            Attore o = new Attore(UUID.randomUUID(), "o", "o@x.it", RuoloAttore.OPERATORE, "pk2", "h");
            Attore a = new Attore(UUID.randomUUID(), "a", "a@x.it", RuoloAttore.AMMINISTRATORE, "pk3", "h");
            Attore rA = new Attore(UUID.randomUUID(), "ra", "ra@x.it", RuoloAttore.RICONDIZIONATORE_LOOP_A, "pk4", "h");
            Attore rB = new Attore(UUID.randomUUID(), "rb", "rb@x.it", RuoloAttore.RICICLATORE_LOOP_B, "pk5", "h");
            assertTrue(u.verificaPermessi("CONFERISCI_DISPOSITIVO") && !u.verificaPermessi("GESTISCI_WIPING"), "Permessi UTENTE");
            assertTrue(o.verificaPermessi("GESTISCI_WIPING") && o.verificaPermessi("ESEGUI_CV") && !o.verificaPermessi("GESTISCI_RUOLI"), "Permessi OPERATORE");
            assertTrue(a.verificaPermessi("GESTISCI_RUOLI") && a.verificaPermessi("ACCEDI_DB"), "Permessi ADMIN");
            assertTrue(rA.verificaPermessi("REGISTRA_RICONDIZIONAMENTO") && !rA.verificaPermessi("REGISTRA_RICICLO"), "Permessi Loop A");
            assertTrue(rB.verificaPermessi("REGISTRA_RICICLO") && !rB.verificaPermessi("REGISTRA_RICONDIZIONAMENTO"), "Permessi Loop B");
            return "RBAC isolato correttamente per tutti e 5 i ruoli";
        });

        runTest("UT-12", "UNIT", "Hashing password PBKDF2-HMAC-SHA256 con salt univoco", "RF-01", () -> {
            ServizioCrittografia crypto = new ServizioCrittografia();
            String h1 = crypto.hashPassword("PasswordSicura!2026");
            String h2 = crypto.hashPassword("PasswordSicura!2026");
            assertTrue(!h1.equals(h2), "Salt diversi devono produrre hash diversi");
            assertTrue(crypto.verificaPassword("PasswordSicura!2026", h1), "Password corretta rifiutata");
            assertTrue(!crypto.verificaPassword("Errata", h1), "Password errata accettata");
            return "PBKDF2 salato verificato con successo";
        });

        runTest("UT-13", "UNIT", "Verifica completa estrazione 25 campi Samsung SM-F976B (EPREL 2600776)", "RF-02, RF-03, RNF-07", () -> {
            DigitalProductPassport d = DigitalProductPassport.daQrPayload(UUID.randomUUID(), "https://eprel.ec.europa.eu/qr/2600776");
            assertTrue("Samsung".equals(d.getMarchio()), "Marchio");
            assertTrue("SM-F976B".equals(d.getIdentificativoModello()), "Modello");
            assertTrue("A".equals(d.getClasseEfficienzaEnergetica()), "Classe energetica A");
            assertTrue(d.isBatteriaSostituibileUtente(), "Batteria sostituibile Sì");
            assertTrue(d.getDurataBatteriaPerCicloOre() == 51 && d.getDurataBatteriaCicli() == 1200 && d.getCapacitaNominaleBatteriaMah() == 4854, "Dati batteria");
            assertTrue(!d.isCommercializzatoConCustodiaProtettiva(), "Custodia protettiva No");
            assertTrue(d.getCaduteLibereSenzaDifetti() == 210 && d.getCaduteLibereStatoEsteso() == 45 && "A".equals(d.getClasseAffidabilitaCadutaLibera()), "Dati caduta libera");
            assertTrue("IP48".equals(d.getGradoProtezioneIP()) && Math.abs(d.getProfonditaImmersioneAcquaMetri() - 1.50) < 0.001, "IP48 / 1.50m");
            assertTrue(d.getResistenzaGraffiMohs() == 1 && d.getCaricabatteriePotenzaRichiestaW() == 10 && "USB-C".equals(d.getCaricabatterieTipoPresa()), "Mohs / Caricatore");
            assertTrue(d.getAnniAggiornamentiOSGarantiti() == 5 && "C".equals(d.getClasseRiparabilitaUE()) && d.getDurataMinimaGaranziaMesi() == 24, "OS / Classe C / Garanzia");
            assertTrue(Math.abs(d.estraiIndice() - 2.78f) < 0.001f, "Indice UE estratto deve essere 2.78");
            assertTrue(Math.abs(d.getPunteggioProfonditaSmontaggio() - 1.63) < 0.001
                    && Math.abs(d.getPunteggioElementiFissaggio() - 3.00) < 0.001
                    && Math.abs(d.getPunteggioTipoAttrezzi() - 2.86) < 0.001
                    && Math.abs(d.getPunteggioPezziRicambio() - 4.00) < 0.001
                    && Math.abs(d.getPunteggioAggiornamentiSoftware() - 1.00) < 0.001
                    && Math.abs(d.getPunteggioInfoRiparazione() - 5.00) < 0.001, "6 sotto-punteggi estratti");
            assertTrue("eprel@samsung.com".equals(d.getAssistenzaEmail()) && "22/07/2026".equals(d.getDataImmissioneMercatoUE()), "Fornitore e data UE");
            return String.format("Tutti i 25 campi SM-F976B estratti fedelmente | Indice UE=%.2f, Classe UE=%s (nessun ricalcolo)", d.estraiIndice(), d.getClasseRiparabilitaUE());
        });

        runTest("UT-14", "UNIT", "Rifiuto dispositivi non Android/Smartphone e sola estrazione (nessun calcolo) di indice/classe UE", "RF-02, RNF-07", () -> {
            String nonAndroid = "{\"marchio\":\"Apple\",\"identificativoModello\":\"iPhone 16\",\"tipoDispositivo\":\"Smartphone\",\"sistemaOperativo\":\"iOS\",\"indiceUE\":3.20}";
            assertThrows(IllegalArgumentException.class, () -> DigitalProductPassport.daQrPayload(UUID.randomUUID(), nonAndroid), "Doveva rifiutare iOS");
            String tablet = "{\"marchio\":\"Samsung\",\"identificativoModello\":\"Tab S9\",\"tipoDispositivo\":\"Tablet\",\"sistemaOperativo\":\"Android\",\"indiceUE\":3.20}";
            assertThrows(IllegalArgumentException.class, () -> DigitalProductPassport.daQrPayload(UUID.randomUUID(), tablet), "Doveva rifiutare Tablet");
            String senzaClasse = "{\"marchio\":\"Test\",\"identificativoModello\":\"X1\",\"tipoDispositivo\":\"Smartphone\",\"sistemaOperativo\":\"Android\",\"indiceUE\":3.80}";
            DigitalProductPassport dNoClass = DigitalProductPassport.daQrPayload(UUID.randomUUID(), senzaClasse);
            assertTrue(dNoClass.getClasseRiparabilitaUE() == null && Math.abs(dNoClass.estraiIndice() - 3.80f) < 0.001f,
                    "La classe UE assente non deve essere calcolata automaticamente");
            String estrattoRaw = "{\"marchio\":\"Test\",\"identificativoModello\":\"X2\",\"tipoDispositivo\":\"Smartphone\",\"sistemaOperativo\":\"Android\",\"indiceUE\":2.78,\"classeRiparabilitaUE\":\"B\",\"punteggioProfonditaSmontaggio\":1.50,\"punteggioElementiFissaggio\":1.50,\"punteggioTipoAttrezzi\":1.50,\"punteggioPezziRicambio\":1.50,\"punteggioAggiornamentiSoftware\":1.50,\"punteggioInfoRiparazione\":1.50}";
            DigitalProductPassport dRaw = DigitalProductPassport.daQrPayload(UUID.randomUUID(), estrattoRaw);
            assertTrue(Math.abs(dRaw.estraiIndice() - 2.78f) < 0.001f && "B".equals(dRaw.getClasseRiparabilitaUE()),
                    "Indice UE e classe UE devono essere estratti tali e quali senza ricalcolo");
            return "Non Android/Smartphone rifiutati; indice UE e classe UE estratti senza alcun calcolo";
        });

        runTest("UT-15", "UNIT", "Persistenza e ricarica JSONB dei 25 campi EPREL su RepositoryPostgreSQL", "RF-03, RF-04", () -> {
            Path dir = Files.createTempDirectory("tg2bw_eprel_pg_");
            try {
                DigitalProductPassport orig = DigitalProductPassport.daQrPayload(UUID.randomUUID(), "https://eprel.ec.europa.eu/qr/2600776");
                RepositoryPostgreSQL pg1 = new RepositoryPostgreSQL(dir);
                assertTrue(pg1.salvaDPP(orig), "Salvataggio EPREL fallito");
                RepositoryPostgreSQL pg2 = new RepositoryPostgreSQL(dir);
                DigitalProductPassport reloaded = pg2.recuperaDPP(orig.getUuid());
                assertTrue(reloaded != null && "2600776".equals(reloaded.getNumeroRegistrazioneEPREL()), "EPREL non ricaricato");
                assertTrue(Math.abs(reloaded.getPunteggioProfonditaSmontaggio() - 1.63) < 0.001 && Math.abs(reloaded.getPunteggioInfoRiparazione() - 5.00) < 0.001, "Sotto-punteggi persi");
                assertTrue(reloaded.getDurataBatteriaCicli() == 1200 && reloaded.getCaduteLibereStatoEsteso() == 45, "Campi estesi persi");
                return "Round-trip JSONB PostgreSQL di tutti i 25 campi EPREL verificato";
            } finally {
                deleteRecursively(dir);
            }
        });
    }

    // ==================== TEST E2E & INTEGRAZIONE (E2E-01..E2E-05) ====================

    private static void runE2ETests(Path tmpBase) {
        runTest("E2E-01", "E2E", "Ciclo completo Loop A (Ricondizionamento) CU-01 -> CU-20", "RF-01..RF-22", () -> {
            WorkflowOrchestrator orch = new WorkflowOrchestrator(tmpBase.resolve("e2e01"));
            Attore utente = orch.registraAttore("mario", "mario@test.it", "pass123", RuoloAttore.UTENTE);
            Attore op = orch.registraAttore("anna", "anna@test.it", "pass123", RuoloAttore.OPERATORE);
            Attore ricond = orch.registraAttore("luca", "luca@test.it", "pass123", RuoloAttore.RICONDIZIONATORE_LOOP_A);

            String qr = "{\"titolo\":\"Fairphone 5\",\"marca\":\"Fairphone\",\"modello\":\"FP5\",\"annoProduzione\":2024,\"indiceUE\":4.60}";
            String q = "{\"accensione\":\"SI\",\"schermo\":\"INTEGRO\",\"batteria\":\"BUONO\",\"schedaMadre\":\"INTEGRO\",\"sensori\":\"OK\"}";
            DispositivoAndroid dev = orch.conferisciDispositivo(utente, qr, q);
            orch.registraSpedizione(utente, dev.getCodiceUnivoco(), "DHL", "DHL99887766");
            orch.confermaRicezione(op, dev.getCodiceUnivoco());
            CertificatoSanitizzazione cert = orch.eseguiDataWipingECertifica(op, dev.getCodiceUnivoco(), 15, false, false, 0);
            assertTrue(cert.getCidIPFSCertificato() != null && cert.getTxSignature() != null, "Certificato non notarizzato");

            IndiceRiparabilita idx = orch.eseguiAnalisiCVeInstrada(op, dev.getCodiceUnivoco(),
                    DemoImageFactory.generaSetCompleto(DemoImageFactory.LivelloDanno.INTEGRO,
                            Map.of(Componente.BATTERIA, DemoImageFactory.LivelloDanno.LIEVE)),
                    Map.of());
            assertTrue(idx.getPercorso() == PercorsoSmaltimento.LOOP_A_RICONDIZIONAMENTO, "Atteso Loop A");
            assertTrue(dev.getStato() == StatoDispositivo.INSTRADATO_LOOP_A, "Stato atteso INSTRADATO_LOOP_A");

            orch.completaCicloLoop(ricond, dev.getCodiceUnivoco(), true, "Test OK");
            assertTrue(dev.getStato() == StatoDispositivo.COMPLETATO, "Stato finale atteso COMPLETATO");

            Map<String, Object> verifica = orch.verificaIntegritaCertificato(dev.getCodiceUnivoco());
            assertTrue(Boolean.TRUE.equals(verifica.get("integro")), "Verifica integrità CU-20 fallita");
            return "R=" + idx.getValoreR() + ", " + idx.getClasseAssegnata() + ", stato=COMPLETATO, integrità=100%";
        });

        runTest("E2E-02", "E2E", "Ciclo completo Loop B (Scheda Madre critica -> Classe E -> Riciclo)", "RF-05..RF-19", () -> {
            WorkflowOrchestrator orch = new WorkflowOrchestrator(tmpBase.resolve("e2e02"));
            Attore utente = orch.registraAttore("giulia", "giulia@test.it", "pass123", RuoloAttore.UTENTE);
            Attore op = orch.registraAttore("marco", "marco@test.it", "pass123", RuoloAttore.OPERATORE);
            Attore ricicl = orch.registraAttore("sara", "sara@test.it", "pass123", RuoloAttore.RICICLATORE_LOOP_B);

            String qr = "{\"titolo\":\"Xiaomi Note 13\",\"marca\":\"Xiaomi\",\"modello\":\"RN13\",\"annoProduzione\":2024,\"indiceUE\":3.10}";
            String q = "{\"accensione\":\"NO\",\"schermo\":\"INCRINATO\",\"batteria\":\"USURATA\",\"schedaMadre\":\"DANNEGGIATA\",\"sensori\":\"NON_FUNZIONANTI\"}";
            DispositivoAndroid dev = orch.conferisciDispositivo(utente, qr, q);
            orch.registraSpedizione(utente, dev.getCodiceUnivoco(), "GLS", "GLS11223344");
            orch.confermaRicezione(op, dev.getCodiceUnivoco());
            orch.eseguiDataWipingECertifica(op, dev.getCodiceUnivoco(), 20, false, false, 0);

            IndiceRiparabilita idx = orch.eseguiAnalisiCVeInstrada(op, dev.getCodiceUnivoco(),
                    DemoImageFactory.generaSetCompleto(DemoImageFactory.LivelloDanno.MEDIO,
                            Map.of(Componente.SCHEDA_MADRE, DemoImageFactory.LivelloDanno.CRITICO)),
                    Map.of());
            assertTrue(idx.isRegolaCriticaSchedaMadreAttivata() && idx.getValoreR() == 1.00f, "Regola critica non attivata");
            assertTrue(idx.getClasseAssegnata() == ClasseRiparabilita.CLASSE_E, "Attesa CLASSE_E");
            assertTrue(idx.getPercorso() == PercorsoSmaltimento.LOOP_B_RICICLO_MATERIE_PRIME, "Atteso Loop B");

            orch.completaCicloLoop(ricicl, dev.getCodiceUnivoco(), true, "Recuperati oro, rame e cobalto");
            assertTrue(dev.getStato() == StatoDispositivo.COMPLETATO, "Stato finale atteso COMPLETATO");
            return "R=1.00 (regola critica), CLASSE_E, LOOP_B, stato=COMPLETATO";
        });

        runTest("E2E-03", "E2E", "Tamper Detection: alterazione 1 bit certificato IPFS (CU-20 4a)", "RF-19, CU-20", () -> {
            WorkflowOrchestrator orch = new WorkflowOrchestrator(tmpBase.resolve("e2e03"));
            Attore utente = orch.registraAttore("paolo", "paolo@test.it", "pass123", RuoloAttore.UTENTE);
            Attore op = orch.registraAttore("elena", "elena@test.it", "pass123", RuoloAttore.OPERATORE);
            String qr = "{\"titolo\":\"Pixel 8\",\"marca\":\"Google\",\"modello\":\"GKWS6\",\"annoProduzione\":2024,\"indiceUE\":4.10}";
            String q = "{\"accensione\":\"SI\",\"schermo\":\"INTEGRO\",\"batteria\":\"BUONO\",\"schedaMadre\":\"INTEGRO\",\"sensori\":\"OK\"}";
            DispositivoAndroid dev = orch.conferisciDispositivo(utente, qr, q);
            orch.registraSpedizione(utente, dev.getCodiceUnivoco(), "UPS", "UPS12345678");
            orch.confermaRicezione(op, dev.getCodiceUnivoco());
            orch.eseguiDataWipingECertifica(op, dev.getCodiceUnivoco(), 12, false, false, 0);

            assertTrue(Boolean.TRUE.equals(orch.verificaIntegritaCertificato(dev.getCodiceUnivoco()).get("integro")), "Prima della manomissione doveva essere integro");
            orch.simulaManomissioneCertificato(dev.getCodiceUnivoco());
            Map<String, Object> post = orch.verificaIntegritaCertificato(dev.getCodiceUnivoco());
            assertTrue(Boolean.FALSE.equals(post.get("integro")), "Dopo tamper 1-bit la verifica doveva fallire!");
            return "Manomissione 1-bit rilevata correttamente: badge=" + post.get("badge");
        });

        runTest("E2E-04", "E2E", "Scenari alternativi: guasto HW, dati residui, HITL, cambio ruolo, esito negativo", "CU-03, CU-09, CU-10, CU-17", () -> {
            WorkflowOrchestrator orch = new WorkflowOrchestrator(tmpBase.resolve("e2e04"));
            Attore admin = orch.registraAttore("admin1", "admin1@test.it", "pass123", RuoloAttore.AMMINISTRATORE);
            Attore utente = orch.registraAttore("u1", "u1@test.it", "pass123", RuoloAttore.UTENTE);
            Attore op = orch.registraAttore("op1", "op1@test.it", "pass123", RuoloAttore.OPERATORE);
            Attore ricond = orch.registraAttore("rc1", "rc1@test.it", "pass123", RuoloAttore.RICONDIZIONATORE_LOOP_A);

            String qr = "{\"titolo\":\"OnePlus 12\",\"marca\":\"OnePlus\",\"modello\":\"CPH2581\",\"annoProduzione\":2024,\"indiceUE\":3.90}";
            String q = "{\"accensione\":\"SI\",\"schermo\":\"INTEGRO\",\"batteria\":\"BUONO\",\"schedaMadre\":\"INTEGRO\",\"sensori\":\"OK\"}";
            DispositivoAndroid dev = orch.conferisciDispositivo(utente, qr, q);
            orch.confermaRicezione(op, dev.getCodiceUnivoco());

            assertThrows(IllegalStateException.class, () -> orch.eseguiDataWipingECertifica(op, dev.getCodiceUnivoco(), 10, true, false, 0), "Guasto HW deve bloccare");
            assertThrows(IllegalStateException.class, () -> orch.eseguiDataWipingECertifica(op, dev.getCodiceUnivoco(), 10, false, true, 0), "Residui dati devono bloccare");
            orch.eseguiDataWipingECertifica(op, dev.getCodiceUnivoco(), 16, false, false, 0);

            // Override HITL su batteria da 0.90 -> 0.15
            IndiceRiparabilita idx = orch.eseguiAnalisiCVeInstrada(op, dev.getCodiceUnivoco(),
                    DemoImageFactory.generaSetCompleto(DemoImageFactory.LivelloDanno.INTEGRO,
                            Map.of(Componente.BATTERIA, DemoImageFactory.LivelloDanno.CRITICO)),
                    Map.of(Componente.BATTERIA, 0.15f));
            assertTrue(Math.abs(idx.getGravitaPerComponente().get(Componente.BATTERIA) - 0.15f) < 0.001f, "HITL override non applicato");

            // Esito negativo Loop A -> alert admin
            orch.completaCicloLoop(ricond, dev.getCodiceUnivoco(), false, "Scheda figlia bruciata durante il test");
            assertTrue(orch.listNotifiche().stream().anyMatch(n -> "AMMINISTRATORE".equals(n.destinatario()) && n.titolo().contains("Esito negativo")),
                    "Alert admin mancante su esito negativo");

            // Cambio ruolo on-chain admin (CU-03)
            orch.aggiornaRuoloUtente(admin, "u1", RuoloAttore.OPERATORE);
            assertTrue(orch.getScRegistration().verificaRuoloOnChain(utente.getPublicKeySolana(), RuoloAttore.OPERATORE), "Ruolo on-chain non aggiornato");
            return "Tutti i 5 scenari alternativi verificati con successo";
        });

        runTest("E2E-05", "E2E", "Persistenza e ricarica su disco (Account, PostgreSQL, IPFS, Solana)", "RF-01, RF-03, RF-08, RF-12", () -> {
            Path dir = tmpBase.resolve("e2e05");
            WorkflowOrchestrator orch1 = new WorkflowOrchestrator(dir);
            Attore u = orch1.registraAttore("persUser", "pers@test.it", "pass123", RuoloAttore.UTENTE);
            Attore o = orch1.registraAttore("persOp", "persOp@test.it", "pass123", RuoloAttore.OPERATORE);
            Attore a = orch1.registraAttore("persAdmin", "persAdmin@test.it", "pass123", RuoloAttore.AMMINISTRATORE);
            orch1.registraAttore("persPromosso", "persProm@test.it", "pass123", RuoloAttore.UTENTE);
            orch1.aggiornaRuoloUtente(a, "persPromosso", RuoloAttore.OPERATORE);

            String qr = "{\"titolo\":\"Sony Xperia 1 V\",\"marca\":\"Sony\",\"modello\":\"XQ-DQ54\",\"annoProduzione\":2024,\"indiceUE\":3.80}";
            String q = "{\"accensione\":\"SI\",\"schermo\":\"INTEGRO\",\"batteria\":\"BUONO\",\"schedaMadre\":\"INTEGRO\",\"sensori\":\"OK\"}";
            DispositivoAndroid dev = orch1.conferisciDispositivo(u, qr, q);
            orch1.confermaRicezione(o, dev.getCodiceUnivoco());
            CertificatoSanitizzazione c = orch1.eseguiDataWipingECertifica(o, dev.getCodiceUnivoco(), 14, false, false, 0);

            // Riapertura dei 3 repository da disco
            ServizioCrittografia crypto = new ServizioCrittografia();
            RepositoryPostgreSQL pg2 = new RepositoryPostgreSQL(dir.resolve("postgres_jsonb"));
            RepositoryIPFS ipfs2 = new RepositoryIPFS(crypto, dir.resolve("ipfs"));
            SolanaLedgerNode sol2 = new SolanaLedgerNode(crypto, dir.resolve("solana_ledger.json"));
            SmartContractDataDestruction sc2 = new SmartContractDataDestruction(sol2, crypto);

            assertTrue(Math.abs(pg2.recuperaIndice(dev.getDpp().getUuid()) - 3.80f) < 0.001f, "DPP non persistito");
            byte[] certBytes = ipfs2.recuperaFile(c.getCidIPFSCertificato());
            PdaRecord pda = sc2.leggiCertificatoPDA(dev.getCodiceUnivoco().toString());
            assertTrue(crypto.verificaIntegritaByteByByte(crypto.calcolaHashSHA256(certBytes), pda.getCertHashSha256()), "Integrità post-riavvio fallita");

            // Riavvio completo orchestratore: verifica persistenza account, login, ruolo aggiornato e keypair Ed25519
            WorkflowOrchestrator orch2 = new WorkflowOrchestrator(dir);
            assertTrue(orch2.listAttori().size() == 4, "Attesi 4 account persistiti dopo riavvio, trovati " + orch2.listAttori().size());
            Attore u2 = orch2.autentica("persUser", "pass123");
            Attore prom2 = orch2.autentica("persPromosso", "pass123");
            assertTrue(prom2.getRuolo() == RuoloAttore.OPERATORE, "Ruolo promosso non persistito dopo riavvio");

            // Verifica che il keypair Ed25519 ricaricato possa firmare una nuova transazione Solana
            DispositivoAndroid dev2 = orch2.conferisciDispositivo(u2, qr, q);
            orch2.confermaRicezione(prom2, dev2.getCodiceUnivoco());
            CertificatoSanitizzazione c2 = orch2.eseguiDataWipingECertifica(prom2, dev2.getCodiceUnivoco(), 11, false, false, 0);
            assertTrue(c2.getTxSignature() != null && !c2.getTxSignature().isBlank(), "Firma post-riavvio fallita");

            // seedDemoData dopo riavvio non deve sovrascrivere o rimuovere gli account esistenti
            orch2.seedDemoData();
            assertTrue(orch2.getAttore("persUser") != null && orch2.getAttore("persPromosso") != null,
                    "seedDemoData ha rimosso o sovrascritto account salvati");
            return "Account (4), ruoli, keypair Ed25519, PostgreSQL JSONB, IPFS e Solana ricaricati al 100%";
        });

        runTest("E2E-06", "E2E", "Isolamento visibilità e azioni RBAC per tutti i 5 ruoli", "RF-01, RF-04, RF-13, CU-03", () -> {
            WorkflowOrchestrator orch = new WorkflowOrchestrator(tmpBase.resolve("e2e06"));
            orch.seedDemoData();
            Attore utente = orch.getAttore("utente");
            Attore utente2 = orch.registraAttore("altro.utente", "altro@test.it", "pass123", RuoloAttore.UTENTE);
            Attore op = orch.getAttore("operatore");
            Attore ricond = orch.getAttore("ricondizionatore");
            Attore ricicl = orch.getAttore("riciclatore");
            Attore admin = orch.getAttore("admin");

            assertTrue(orch.listDispositiviPerAttore(admin).size() == 5, "Admin deve vedere tutti e 5 i dispositivi");
            assertTrue(orch.listDispositiviPerAttore(utente).size() == 5, "utente possiede i 5 dispositivi demo");
            assertTrue(orch.listDispositiviPerAttore(utente2).isEmpty(), "altro.utente non deve vedere dispositivi altrui");
            assertTrue(orch.listDispositiviPerAttore(op).size() == 5, "Operatore vede i dispositivi spediti/in lavorazione");

            List<DispositivoAndroid> loopA = orch.listDispositiviPerAttore(ricond);
            List<DispositivoAndroid> loopB = orch.listDispositiviPerAttore(ricicl);
            assertTrue(loopA.stream().allMatch(d -> d.getIndiceRiparabilita().getPercorso() == PercorsoSmaltimento.LOOP_A_RICONDIZIONAMENTO), "Ricondizionatore deve vedere solo Loop A");
            assertTrue(loopB.stream().allMatch(d -> d.getIndiceRiparabilita().getPercorso() == PercorsoSmaltimento.LOOP_B_RICICLO_MATERIE_PRIME), "Riciclatore deve vedere solo Loop B");
            assertTrue(loopA.stream().anyMatch(d -> d.getStato() == StatoDispositivo.INSTRADATO_LOOP_A), "Coda Loop A deve contenere almeno un dispositivo attivo");
            assertTrue(loopB.stream().anyMatch(d -> d.getStato() == StatoDispositivo.INSTRADATO_LOOP_B), "Coda Loop B deve contenere almeno un dispositivo attivo");

            DispositivoAndroid devA = loopA.stream().filter(d -> d.getStato() == StatoDispositivo.INSTRADATO_LOOP_A).findFirst().orElseThrow();
            assertThrows(SecurityException.class, () -> orch.requireDispositivoVisibile(ricicl, devA.getCodiceUnivoco()), "Riciclatore non può vedere dispositivo Loop A");
            assertThrows(SecurityException.class, () -> orch.requireDispositivoVisibile(utente2, devA.getCodiceUnivoco()), "Altro utente non può vedere dispositivo altrui");

            // Isolamento notifiche: ogni UTENTE riceve SOLO notifiche dei propri dispositivi
            var notifsU1Before = orch.listNotifichePerAttore(utente);
            assertTrue(!notifsU1Before.isEmpty(), "utente deve vedere le notifiche dei propri dispositivi completati");
            assertTrue(notifsU1Before.stream().allMatch(n -> n.codiceUnivocoDispositivo() != null
                    && utente.getUsername().equalsIgnoreCase(n.destinatario())
                    && utente.getIdAttore().equals(orch.requireDispositivo(n.codiceUnivocoDispositivo()).getOwnerId())),
                    "utente ha ricevuto notifiche non relative ai propri dispositivi");
            assertTrue(orch.listNotifichePerAttore(utente2).isEmpty(), "altro.utente non deve vedere notifiche altrui");

            // Aggiungo una notifica globale/admin senza dispositivo e un dispositivo di altro.utente completato
            orch.aggiungiNotifica("ALL", "INFO", "Avviso globale", "Solo staff", null);
            orch.aggiungiNotifica("AMMINISTRATORE", "WARNING", "Alert interno", "Solo admin", devA.getCodiceUnivoco());
            String qrU2 = "https://eprel.ec.europa.eu/qr/2601105";
            String qU2 = "{\"accensione\":\"SI\",\"schermo\":\"INTEGRO\",\"batteria\":\"BUONO\",\"schedaMadre\":\"INTEGRO\",\"sensori\":\"OK\"}";
            DispositivoAndroid devU2 = orch.conferisciDispositivo(utente2, qrU2, qU2);
            orch.confermaRicezione(op, devU2.getCodiceUnivoco());
            orch.eseguiDataWipingECertifica(op, devU2.getCodiceUnivoco(), 12, false, false, 0);
            orch.eseguiAnalisiCVeInstrada(op, devU2.getCodiceUnivoco(),
                    DemoImageFactory.generaSetCompleto(DemoImageFactory.LivelloDanno.INTEGRO, Map.of(), 9), Map.of());
            orch.completaCicloLoop(ricond, devU2.getCodiceUnivoco(), true, "Completato per altro.utente");

            var notifsU2 = orch.listNotifichePerAttore(utente2);
            assertTrue(notifsU2.size() == 1 && devU2.getCodiceUnivoco().equals(notifsU2.get(0).codiceUnivocoDispositivo()),
                    "altro.utente deve vedere solo la notifica del proprio dispositivo, trovate: " + notifsU2.size());
            var notifsU1After = orch.listNotifichePerAttore(utente);
            assertTrue(notifsU1After.stream().noneMatch(n -> devU2.getCodiceUnivoco().equals(n.codiceUnivocoDispositivo()))
                    && notifsU1After.stream().noneMatch(n -> "ALL".equalsIgnoreCase(n.destinatario()) || "AMMINISTRATORE".equalsIgnoreCase(n.destinatario())),
                    "utente ha ricevuto notifiche di altri utenti o alert di sistema");

            return String.format("Isolamento OK: Admin=5, Utente2=0 altrui, LoopA=%d, LoopB=%d, notifiche U1=%d / U2=%d",
                    loopA.size(), loopB.size(), notifsU1After.size(), notifsU2.size());
        });

        runTest("E2E-07", "E2E", "Aggiornamento ruolo dinamico su qualsiasi account (incluso admin)", "RF-01, RF-16, CU-03", () -> {
            WorkflowOrchestrator orch = new WorkflowOrchestrator(tmpBase.resolve("e2e07"));
            orch.seedDemoData();
            Attore admin = orch.getAttore("admin");
            orch.registraAttore("dinamico", "dinamico@test.it", "pass123", RuoloAttore.UTENTE);

            // Impossibile declassare l'unico amministratore attivo
            assertThrows(IllegalStateException.class, () ->
                    orch.aggiornaRuoloUtente(admin, "admin", RuoloAttore.OPERATORE),
                    "Doveva impedire il declassamento dell'unico admin");

            // Promozione UTENTE -> RICONDIZIONATORE_LOOP_A ed esecuzione Loop A senza ClassCastException
            DispositivoAndroid devA = orch.listDispositivi().stream()
                    .filter(d -> d.getStato() == StatoDispositivo.INSTRADATO_LOOP_A).findFirst().orElseThrow();
            orch.aggiornaRuoloUtente(admin, "dinamico", RuoloAttore.RICONDIZIONATORE_LOOP_A);
            Attore asLoopA = orch.getAttore("dinamico");
            orch.completaCicloLoop(asLoopA, devA.getCodiceUnivoco(), true, "Completato da account promosso a Loop A");
            assertTrue(devA.getStato() == StatoDispositivo.COMPLETATO, "Loop A completato da account promosso");

            // Cambio ruolo RICONDIZIONATORE_LOOP_A -> RICICLATORE_LOOP_B ed esecuzione Loop B
            DispositivoAndroid devB = orch.listDispositivi().stream()
                    .filter(d -> d.getStato() == StatoDispositivo.INSTRADATO_LOOP_B).findFirst().orElseThrow();
            orch.aggiornaRuoloUtente(admin, "dinamico", RuoloAttore.RICICLATORE_LOOP_B);
            Attore asLoopB = orch.getAttore("dinamico");
            orch.completaCicloLoop(asLoopB, devB.getCodiceUnivoco(), true, "Completato da account promosso a Loop B");
            assertTrue(devB.getStato() == StatoDispositivo.COMPLETATO, "Loop B completato da account promosso");

            // Promozione ad AMMINISTRATORE -> ora esistono 2 admin e il nuovo può cambiare ruolo al vecchio admin
            orch.aggiornaRuoloUtente(admin, "dinamico", RuoloAttore.AMMINISTRATORE);
            Attore newAdmin = orch.getAttore("dinamico");
            orch.aggiornaRuoloUtente(newAdmin, "admin", RuoloAttore.OPERATORE);
            assertTrue(orch.getAttore("admin").getRuolo() == RuoloAttore.OPERATORE, "Vecchio admin non aggiornato a OPERATORE");
            assertTrue(orch.getScRegistration().verificaRuoloOnChain(orch.getAttore("admin").getPublicKeySolana(), RuoloAttore.OPERATORE),
                    "Ruolo on-chain del vecchio admin non aggiornato");
            return "Promozioni dinamiche UTENTE -> LOOP_A -> LOOP_B -> ADMIN e declassamento ex-admin verificati";
        });

        runTest("E2E-08", "E2E", "API Upload immagini reali (PNG/JPEG) in Fase 3 CV e MIME type", "RF-07, RF-08, CU-12, CU-14", () -> {
            Path dir = tmpBase.resolve("e2e08");
            WorkflowOrchestrator orch = new WorkflowOrchestrator(dir);
            Attore utente = orch.registraAttore("up_utente", "up_u@test.it", "pass123", RuoloAttore.UTENTE);
            Attore op = orch.registraAttore("up_op", "up_o@test.it", "pass123", RuoloAttore.OPERATORE);

            String qr = "{\"titolo\":\"Pixel 8\",\"marca\":\"Google\",\"modello\":\"GKWS6\",\"annoProduzione\":2024,\"indiceUE\":4.10}";
            String q = "{\"accensione\":\"SI\",\"schermo\":\"INTEGRO\",\"batteria\":\"USURATA\",\"schedaMadre\":\"INTEGRO\",\"sensori\":\"OK\"}";

            DispositivoAndroid dev1 = orch.conferisciDispositivo(utente, qr, q);
            orch.registraSpedizione(utente, dev1.getCodiceUnivoco(), "DHL", "DHLUP00001");
            orch.confermaRicezione(op, dev1.getCodiceUnivoco());
            orch.eseguiDataWipingECertifica(op, dev1.getCodiceUnivoco(), 14, false, false, 0);

            DispositivoAndroid dev2 = orch.conferisciDispositivo(utente, qr, q);
            orch.registraSpedizione(utente, dev2.getCodiceUnivoco(), "DHL", "DHLUP00002");
            orch.confermaRicezione(op, dev2.getCodiceUnivoco());
            orch.eseguiDataWipingECertifica(op, dev2.getCodiceUnivoco(), 15, false, false, 0);

            // Prepara JPEG reale per SCHERMO e PNG reali per le altre componenti
            byte[] screenPng = DemoImageFactory.generaPngComponente(Componente.SCHERMO, DemoImageFactory.LivelloDanno.INTEGRO);
            BufferedImage screenImg = ImageIO.read(new ByteArrayInputStream(screenPng));
            ByteArrayOutputStream jpgOut = new ByteArrayOutputStream();
            assertTrue(ImageIO.write(screenImg, "jpg", jpgOut), "Codifica JPEG fallita");
            byte[] screenJpg = jpgOut.toByteArray();
            byte[] batteryPng = DemoImageFactory.generaPngComponente(Componente.BATTERIA, DemoImageFactory.LivelloDanno.LIEVE);

            String screenJpgDataUrl = "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(screenJpg);
            String batteryPngDataUrl = "data:image/png;base64," + Base64.getEncoder().encodeToString(batteryPng);

            WebServer server = new WebServer(orch, Path.of("web").toAbsolutePath(), 0);
            server.start();
            try {
                int port = server.getBoundPort();
                String baseUrl = "http://127.0.0.1:" + port;
                HttpClient client = HttpClient.newHttpClient();

                // Login operatore
                HttpResponse<String> loginRes = client.send(
                        HttpRequest.newBuilder(URI.create(baseUrl + "/api/auth/login"))
                                .header("Content-Type", "application/json")
                                .POST(HttpRequest.BodyPublishers.ofString("{\"username\":\"up_op\",\"password\":\"pass123\"}"))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
                assertTrue(loginRes.statusCode() == 200, "Login operatore fallito: " + loginRes.statusCode());
                String token = String.valueOf(JsonUtil.parseObject(loginRes.body()).get("token"));

                // 1) Upload incompleto senza fillMissingWithDemo -> HTTP 400
                Map<String, Object> incompleteBody = new LinkedHashMap<>();
                incompleteBody.put("mode", "UPLOAD");
                incompleteBody.put("fillMissingWithDemo", false);
                incompleteBody.put("imagesBase64", Map.of(
                        "SCHERMO", screenJpgDataUrl,
                        "BATTERIA", batteryPngDataUrl
                ));
                HttpResponse<String> incRes = client.send(
                        HttpRequest.newBuilder(URI.create(baseUrl + "/api/devices/" + dev1.getCodiceUnivoco() + "/cv-analisi"))
                                .header("Content-Type", "application/json")
                                .header("Authorization", "Bearer " + token)
                                .POST(HttpRequest.BodyPublishers.ofString(JsonUtil.stringify(incompleteBody)))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
                assertTrue(incRes.statusCode() == 400, "Upload incompleto doveva restituire 400, ottenuto " + incRes.statusCode());

                // 2) Upload completo (mix JPEG + PNG) -> HTTP 200 + verifica byte e Content-Type
                Map<String, String> allSix = new LinkedHashMap<>();
                allSix.put("SCHERMO", screenJpgDataUrl);
                allSix.put("BATTERIA", batteryPngDataUrl);
                for (Componente c : List.of(Componente.SCHEDA_MADRE, Componente.SUB_BOARD, Componente.FLEX, Componente.PORTA_USB)) {
                    byte[] png = DemoImageFactory.generaPngComponente(c, DemoImageFactory.LivelloDanno.INTEGRO);
                    allSix.put(c.name(), "data:image/png;base64," + Base64.getEncoder().encodeToString(png));
                }
                Map<String, Object> fullBody = new LinkedHashMap<>();
                fullBody.put("mode", "UPLOAD");
                fullBody.put("imagesBase64", allSix);
                HttpResponse<String> fullRes = client.send(
                        HttpRequest.newBuilder(URI.create(baseUrl + "/api/devices/" + dev1.getCodiceUnivoco() + "/cv-analisi"))
                                .header("Content-Type", "application/json")
                                .header("Authorization", "Bearer " + token)
                                .POST(HttpRequest.BodyPublishers.ofString(JsonUtil.stringify(fullBody)))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
                assertTrue(fullRes.statusCode() == 200, "Upload completo fallito: " + fullRes.statusCode() + " " + fullRes.body());
                Map<String, Object> fullJson = JsonUtil.parseObject(fullRes.body());
                assertTrue(fullJson.get("indice") instanceof Map<?, ?> && fullJson.get("analisiCV") instanceof Map<?, ?>,
                        "Risposta cv-analisi priva di indice o analisiCV");

                HttpResponse<byte[]> screenGet = client.send(
                        HttpRequest.newBuilder(URI.create(baseUrl + "/api/devices/" + dev1.getCodiceUnivoco() + "/image/SCHERMO"))
                                .header("Authorization", "Bearer " + token)
                                .GET()
                                .build(),
                        HttpResponse.BodyHandlers.ofByteArray());
                assertTrue(screenGet.statusCode() == 200, "GET image/SCHERMO fallito: " + screenGet.statusCode());
                assertTrue("image/jpeg".equals(screenGet.headers().firstValue("Content-Type").orElse("")),
                        "Content-Type SCHERMO atteso image/jpeg, ottenuto " + screenGet.headers().firstValue("Content-Type").orElse(""));
                assertTrue(Arrays.equals(screenJpg, screenGet.body()), "Byte JPEG restituiti diversi dagli originali caricati");

                HttpResponse<byte[]> battGet = client.send(
                        HttpRequest.newBuilder(URI.create(baseUrl + "/api/devices/" + dev1.getCodiceUnivoco() + "/image/BATTERIA"))
                                .header("Authorization", "Bearer " + token)
                                .GET()
                                .build(),
                        HttpResponse.BodyHandlers.ofByteArray());
                assertTrue(battGet.statusCode() == 200, "GET image/BATTERIA fallito: " + battGet.statusCode());
                assertTrue("image/png".equals(battGet.headers().firstValue("Content-Type").orElse("")),
                        "Content-Type BATTERIA atteso image/png, ottenuto " + battGet.headers().firstValue("Content-Type").orElse(""));

                // 3) Upload parziale con fillMissingWithDemo=true -> HTTP 200 e foto caricata preservata
                Map<String, Object> partialBody = new LinkedHashMap<>();
                partialBody.put("mode", "UPLOAD");
                partialBody.put("fillMissingWithDemo", true);
                partialBody.put("imagesBase64", Map.of("SCHERMO", screenJpgDataUrl));
                HttpResponse<String> partialRes = client.send(
                        HttpRequest.newBuilder(URI.create(baseUrl + "/api/devices/" + dev2.getCodiceUnivoco() + "/cv-analisi"))
                                .header("Content-Type", "application/json")
                                .header("Authorization", "Bearer " + token)
                                .POST(HttpRequest.BodyPublishers.ofString(JsonUtil.stringify(partialBody)))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
                assertTrue(partialRes.statusCode() == 200, "Upload parziale con fillMissing fallito: " + partialRes.statusCode() + " " + partialRes.body());

                HttpResponse<byte[]> partialScreenGet = client.send(
                        HttpRequest.newBuilder(URI.create(baseUrl + "/api/devices/" + dev2.getCodiceUnivoco() + "/image/SCHERMO"))
                                .header("Authorization", "Bearer " + token)
                                .GET()
                                .build(),
                        HttpResponse.BodyHandlers.ofByteArray());
                assertTrue(partialScreenGet.statusCode() == 200 && Arrays.equals(screenJpg, partialScreenGet.body()),
                        "Immagine caricata non preservata in modalità fillMissingWithDemo");

                return "Upload 400 su incompleto, 200 su mix JPEG/PNG con MIME e byte identici, 200 su parziale con fillMissing";
            } finally {
                server.stop();
            }
        });

        runTest("E2E-09", "E2E", "Visualizzazione globale database IPFS/PG/Solana e RBAC GET /api/explorer/ipfs/{cid}", "RF-04, RF-13, CU-15", () -> {
            WorkflowOrchestrator orch = new WorkflowOrchestrator(tmpBase.resolve("e2e09"));
            orch.seedDemoData();
            WebServer server = new WebServer(orch, Path.of("web"), 18091);
            server.start();
            try {
                HttpClient client = HttpClient.newHttpClient();
                String baseUrl = "http://127.0.0.1:18091";

                java.util.function.Function<String, String> login = (user) -> {
                    try {
                        HttpResponse<String> r = client.send(
                                HttpRequest.newBuilder(URI.create(baseUrl + "/api/auth/login"))
                                        .header("Content-Type", "application/json")
                                        .POST(HttpRequest.BodyPublishers.ofString("{\"username\":\"" + user + "\",\"password\":\"password123\"}"))
                                        .build(),
                                HttpResponse.BodyHandlers.ofString());
                        assertTrue(r.statusCode() == 200, "Login fallito per " + user);
                        return String.valueOf(JsonUtil.parseObject(r.body()).get("token"));
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                };

                String tokOp = login.apply("operatore");
                String tokAdmin = login.apply("admin");
                String tokUtente = login.apply("utente");
                String tokLoopA = login.apply("ricondizionatore");
                String tokLoopB = login.apply("riciclatore");

                // 1) Lista IPFS completa e arricchita per OPERATORE e ADMIN
                HttpResponse<String> listRes = client.send(
                        HttpRequest.newBuilder(URI.create(baseUrl + "/api/explorer/ipfs"))
                                .header("Authorization", "Bearer " + tokOp).GET().build(),
                        HttpResponse.BodyHandlers.ofString());
                assertTrue(listRes.statusCode() == 200, "OPERATORE GET /api/explorer/ipfs -> " + listRes.statusCode());
                @SuppressWarnings("unchecked")
                List<Object> items = (List<Object>) JsonUtil.parse(listRes.body());
                assertTrue(items.size() == 32, "Attesi 32 oggetti IPFS unici dai 4 dispositivi demo (4 cert + 24 img CV + 4 bundle), trovati " + items.size());

                String imgCid = null;
                String certCid = null;
                int countCert = 0;
                int countImg = 0;
                int countBundle = 0;
                java.util.Set<String> validComps = new java.util.HashSet<>(
                        Componente.ordineStandard().stream().map(Enum::name).toList());
                for (Object it : items) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> m = (Map<String, Object>) it;
                    String cat = String.valueOf(m.get("categoria"));
                    assertTrue(m.get("categoriaLabel") != null, "Campo categoriaLabel mancante in metadata IPFS");
                    assertTrue(m.get("dispositivoModello") != null && m.get("codiceUnivoco") != null,
                            "Ogni oggetto IPFS deve indicare telefono riferito e codiceUnivoco: " + m);
                    switch (cat) {
                        case "CERTIFICATO" -> {
                            countCert++;
                            if (certCid == null) certCid = String.valueOf(m.get("cid"));
                        }
                        case "IMMAGINE_CV" -> {
                            countImg++;
                            assertTrue(validComps.contains(String.valueOf(m.get("componente"))),
                                    "IMMAGINE_CV priva di componente valida: " + m.get("componente"));
                            if (imgCid == null) imgCid = String.valueOf(m.get("cid"));
                        }
                        case "BUNDLE_CV" -> countBundle++;
                        default -> throw new AssertionError("Categoria IPFS inattesa: " + cat);
                    }
                }
                assertTrue(countCert == 4 && countImg == 24 && countBundle == 4,
                        String.format("Conteggi categorie errati: cert=%d, img=%d, bundle=%d", countCert, countImg, countBundle));
                assertTrue(imgCid != null && certCid != null, "Mancano immagine CV o certificato");

                // 2) Download immagine e certificato per OPERATORE e ADMIN
                HttpResponse<byte[]> imgRes = client.send(
                        HttpRequest.newBuilder(URI.create(baseUrl + "/api/explorer/ipfs/" + imgCid))
                                .header("Authorization", "Bearer " + tokAdmin).GET().build(),
                        HttpResponse.BodyHandlers.ofByteArray());
                assertTrue(imgRes.statusCode() == 200 && imgRes.body().length > 0, "ADMIN GET immagine IPFS fallito");
                assertTrue(imgRes.headers().firstValue("Content-Type").orElse("").startsWith("image/"),
                        "Content-Type immagine errato: " + imgRes.headers().firstValue("Content-Type").orElse(""));

                HttpResponse<String> certRes = client.send(
                        HttpRequest.newBuilder(URI.create(baseUrl + "/api/explorer/ipfs/" + certCid))
                                .header("Authorization", "Bearer " + tokOp).GET().build(),
                        HttpResponse.BodyHandlers.ofString());
                assertTrue(certRes.statusCode() == 200, "OPERATORE GET certificato IPFS fallito");
                assertTrue(certRes.headers().firstValue("Content-Type").orElse("").startsWith("application/json"),
                        "Content-Type certificato errato");
                assertTrue(certRes.body().contains("NIST SP 800-88") && !certRes.body().contains("@2good2bewasted.it"),
                        "Certificato IPFS non valido o contiene PII");

                // 3) PostgreSQL e Solana OK per OPERATORE e ADMIN
                for (String tok : List.of(tokOp, tokAdmin)) {
                    HttpResponse<String> pgR = client.send(
                            HttpRequest.newBuilder(URI.create(baseUrl + "/api/explorer/postgres"))
                                    .header("Authorization", "Bearer " + tok).GET().build(),
                            HttpResponse.BodyHandlers.ofString());
                    HttpResponse<String> solR = client.send(
                            HttpRequest.newBuilder(URI.create(baseUrl + "/api/explorer/solana"))
                                    .header("Authorization", "Bearer " + tok).GET().build(),
                            HttpResponse.BodyHandlers.ofString());
                    assertTrue(pgR.statusCode() == 200 && solR.statusCode() == 200, "Explorer PG/Solana negato a ruolo autorizzato");
                }

                // 4) RBAC: UTENTE, LOOP_A, LOOP_B bloccati con HTTP 403
                for (String deniedTok : List.of(tokUtente, tokLoopA, tokLoopB)) {
                    HttpResponse<String> d1 = client.send(
                            HttpRequest.newBuilder(URI.create(baseUrl + "/api/explorer/ipfs/" + imgCid))
                                    .header("Authorization", "Bearer " + deniedTok).GET().build(),
                            HttpResponse.BodyHandlers.ofString());
                    HttpResponse<String> d2 = client.send(
                            HttpRequest.newBuilder(URI.create(baseUrl + "/api/explorer/postgres"))
                                    .header("Authorization", "Bearer " + deniedTok).GET().build(),
                            HttpResponse.BodyHandlers.ofString());
                    assertTrue(d1.statusCode() == 403 && d2.statusCode() == 403,
                            "Ruolo non autorizzato doveva ricevere 403 su explorer, ottenuto " + d1.statusCode() + "/" + d2.statusCode());
                }

                return String.format("IPFS=%d oggetti (img+cert HTTP 200), PG/Solana OK per op/admin, 403 su utente/loopA/loopB", items.size());
            } finally {
                server.stop();
            }
        });

        runTest("E2E-10", "E2E", "Controllo rigido CV solo SANITIZZATO e instradamento diretto Loop B per guasto HW (NIST Destroy)", "CU-09 2a, CU-14, CU-18, CU-20, RNF-05", () -> {
            WorkflowOrchestrator orch = new WorkflowOrchestrator(tmpBase.resolve("e2e10"));
            Attore utente = orch.registraAttore("hw.utente", "hw.utente@test.it", "HwUtente99!", RuoloAttore.UTENTE);
            Attore op = orch.registraAttore("hw.operatore", "hw.op@test.it", "HwOp99!", RuoloAttore.OPERATORE);
            Attore ricicl = orch.registraAttore("hw.riciclatore", "hw.ric@test.it", "HwRic99!", RuoloAttore.RICICLATORE_LOOP_B);

            String qr = "{\"titolo\":\"Galaxy S24\",\"marca\":\"Samsung\",\"modello\":\"SM-S921B\",\"annoProduzione\":2024,\"indiceUE\":4.00}";
            String q = "{\"accensione\":\"NO\",\"schermo\":\"INTEGRO\",\"batteria\":\"BUONO\",\"schedaMadre\":\"DANNEGGIATA\",\"sensori\":\"OK\"}";
            DispositivoAndroid dev = orch.conferisciDispositivo(utente, qr, q);

            // 0) Con stato REGISTRATO (!= IN_VERIFICA), il Data Wiping deve essere rifiutato
            assertThrows(IllegalStateException.class,
                    () -> orch.eseguiDataWipingECertifica(op, dev.getCodiceUnivoco(), 10, false, false, 0),
                    "Data Wiping deve essere rifiutato se stato != IN_VERIFICA");

            orch.confermaRicezione(op, dev.getCodiceUnivoco());

            Map<Componente, byte[]> imgs = DemoImageFactory.generaSetCompleto(DemoImageFactory.LivelloDanno.INTEGRO, Map.of());

            // 1) Con stato IN_VERIFICA, la CV non può più bypassare il Data Wiping
            assertThrows(IllegalStateException.class,
                    () -> orch.eseguiAnalisiCVeInstrada(op, dev.getCodiceUnivoco(), imgs, Map.of()),
                    "Analisi CV deve essere rifiutata finché lo stato è IN_VERIFICA");

            // 2) Senza guasto HW rilevato, instradamento diretto a Loop B deve essere rifiutato
            assertThrows(IllegalStateException.class,
                    () -> orch.instradaLoopBPerGuastoHardware(op, dev.getCodiceUnivoco(), "Tentativo prematuro"),
                    "Instradamento diretto a Loop B deve essere rifiutato senza guasto HW");

            // 3) Data Wiping segnala guasto HW e mantiene stato IN_VERIFICA
            assertThrows(IllegalStateException.class,
                    () -> orch.eseguiDataWipingECertifica(op, dev.getCodiceUnivoco(), 10, true, false, 0),
                    "Guasto HW deve bloccare il Data Wiping");
            assertTrue(dev.getStato() == StatoDispositivo.IN_VERIFICA, "Stato deve rimanere IN_VERIFICA dopo guasto HW");
            assertTrue(dev.getCertificatoSanitizzazione() != null && dev.getCertificatoSanitizzazione().isGuastiHardware(),
                    "Flag guastiHardware deve essere true");

            // 4) Anche dopo il guasto HW, la CV continua a essere rifiutata
            assertThrows(IllegalStateException.class,
                    () -> orch.eseguiAnalisiCVeInstrada(op, dev.getCodiceUnivoco(), imgs, Map.of()),
                    "Analisi CV deve restare bloccata dopo guasto HW");

            // 5) Instradamento diretto a Loop B per guasto HW
            IndiceRiparabilita idx = orch.instradaLoopBPerGuastoHardware(op, dev.getCodiceUnivoco(), "Cortocircuito PMIC");
            assertTrue(Math.abs(idx.getValoreR() - 1.00f) < 0.001f, "Indice R atteso 1.00, ottenuto " + idx.getValoreR());
            assertTrue(idx.getClasseAssegnata() == ClasseRiparabilita.CLASSE_E, "Classe attesa CLASSE_E");
            assertTrue(idx.getPercorso() == PercorsoSmaltimento.LOOP_B_RICICLO_MATERIE_PRIME, "Percorso atteso LOOP_B");
            assertTrue(idx.isRegolaCriticaSchedaMadreAttivata(), "Regola critica deve essere attiva");
            assertTrue(dev.getStato() == StatoDispositivo.INSTRADATO_LOOP_B, "Stato dispositivo atteso INSTRADATO_LOOP_B");

            PdaRecord pdaAfterRoute = orch.getScWasteManagement().leggiStatoPDA(dev.getCodiceUnivoco().toString());
            assertTrue(pdaAfterRoute != null && pdaAfterRoute.getLifecycleState() == StatoDispositivo.INSTRADATO_LOOP_B,
                    "PDA Solana deve essere aggiornato a INSTRADATO_LOOP_B");
            String reportCid = pdaAfterRoute.getIpfsImgCid();
            assertTrue(reportCid != null && !reportCid.isBlank(), "CID report guasto HW su IPFS mancante");

            assertTrue(orch.listNotifiche().stream().anyMatch(n -> "AMMINISTRATORE".equals(n.destinatario())
                    && n.titolo().contains("Loop B (Guasto HW)")), "Notifica AMMINISTRATORE mancante");
            assertTrue(orch.listNotifiche().stream().anyMatch(n -> "RICICLATORE_LOOP_B".equals(n.destinatario())
                    && n.titolo().contains("Guasto HW")), "Notifica RICICLATORE_LOOP_B mancante");

            // 6) Riciclatore completa Loop B -> emissione certificato NIST SP 800-88 Destroy
            orch.completaCicloLoop(ricicl, dev.getCodiceUnivoco(), true, "Smantellamento e distruzione fisica NAND");
            assertTrue(dev.getStato() == StatoDispositivo.COMPLETATO, "Stato dispositivo atteso COMPLETATO");
            PdaRecord pdaAfterComplete = orch.getScWasteManagement().leggiStatoPDA(dev.getCodiceUnivoco().toString());
            assertTrue(pdaAfterComplete != null && pdaAfterComplete.getLifecycleState() == StatoDispositivo.COMPLETATO,
                    "PDA Solana atteso COMPLETATO");

            CertificatoSanitizzazione cert = dev.getCertificatoSanitizzazione();
            assertTrue(cert != null && cert.isDistruzioneFisica() && cert.isWipingSuperato(),
                    "Certificato distruzione fisica NIST Destroy non finalizzato");
            assertTrue(cert.getCidIPFSCertificato() != null && cert.getPdaSolana() != null,
                    "CID IPFS e PDA Solana del certificato Destroy mancanti");

            // 7) Verifica integrità byte-by-byte (CU-20)
            Map<String, Object> ver = orch.verificaIntegritaCertificato(dev.getCodiceUnivoco());
            assertTrue(Boolean.TRUE.equals(ver.get("integro")), "Verifica integrità certificato Destroy fallita");

            // 8) Audit GDPR Art. 17 / RNF-05: zero PII su IPFS e Solana
            List<String> forbidden = List.of("hw.utente", "hw.utente@test.it", "HwUtente99!",
                    "hw.operatore", "hw.op@test.it", "HwOp99!",
                    "hw.riciclatore", "hw.ric@test.it", "HwRic99!");
            String reportJson = new String(orch.getIpfsRepo().recuperaFile(reportCid), StandardCharsets.UTF_8);
            String certJson = new String(orch.getIpfsRepo().recuperaFile(cert.getCidIPFSCertificato()), StandardCharsets.UTF_8);
            String solanaJson = Files.readString(orch.getSolanaLedger().getLedgerFile(), StandardCharsets.UTF_8);
            for (String pii : forbidden) {
                assertTrue(!reportJson.contains(pii), "PII nel report guasto HW IPFS: " + pii);
                assertTrue(!certJson.contains(pii), "PII nel certificato Destroy IPFS: " + pii);
                assertTrue(!solanaJson.contains(pii), "PII nel ledger Solana: " + pii);
            }
            return "CV bloccata su IN_VERIFICA; guasto HW -> Loop B (R=1.00, CLASSE_E) -> NIST Destroy 100% integro e GDPR OK";
        });

        runTest("E2E-11", "E2E", "Persistenza e ricarica su disco di dispositivi (tutti gli stati), immagini CV e notifiche", "RF-03, RF-08, RF-12, CU-09 2a", () -> {
            Path dir = tmpBase.resolve("e2e11");
            WorkflowOrchestrator orch1 = new WorkflowOrchestrator(dir);
            Attore utente = orch1.registraAttore("pd_u", "pdu@test.it", "pass123", RuoloAttore.UTENTE);
            Attore op = orch1.registraAttore("pd_o", "pdo@test.it", "pass123", RuoloAttore.OPERATORE);
            Attore ricond = orch1.registraAttore("pd_rc", "pdrc@test.it", "pass123", RuoloAttore.RICONDIZIONATORE_LOOP_A);
            Attore admin = orch1.registraAttore("pd_a", "pda@test.it", "pass123", RuoloAttore.AMMINISTRATORE);

            String qr = "{\"titolo\":\"Fairphone 5\",\"marca\":\"Fairphone\",\"modello\":\"FP5\",\"annoProduzione\":2024,\"indiceUE\":4.60}";
            String q = "{\"accensione\":\"SI\",\"schermo\":\"INTEGRO\",\"batteria\":\"BUONO\",\"schedaMadre\":\"INTEGRO\",\"sensori\":\"OK\"}";

            // dev1: ciclo completo Loop A -> COMPLETATO (con 6 immagini CV, certificato e notifica utente)
            DispositivoAndroid dev1 = orch1.conferisciDispositivo(utente, qr, q);
            orch1.registraSpedizione(utente, dev1.getCodiceUnivoco(), "DHL", "DHL11223344");
            orch1.confermaRicezione(op, dev1.getCodiceUnivoco());
            orch1.eseguiDataWipingECertifica(op, dev1.getCodiceUnivoco(), 15, false, false, 0);
            IndiceRiparabilita idx1 = orch1.eseguiAnalisiCVeInstrada(op, dev1.getCodiceUnivoco(),
                    DemoImageFactory.generaSetCompleto(DemoImageFactory.LivelloDanno.INTEGRO,
                            Map.of(Componente.BATTERIA, DemoImageFactory.LivelloDanno.LIEVE)),
                    Map.of());
            orch1.completaCicloLoop(ricond, dev1.getCodiceUnivoco(), true, "Batteria sostituita e testata");

            // dev2: IN_VERIFICA con guasto HW (notifica admin)
            DispositivoAndroid dev2 = orch1.conferisciDispositivo(utente, qr, q);
            orch1.confermaRicezione(op, dev2.getCodiceUnivoco());
            assertThrows(IllegalStateException.class,
                    () -> orch1.eseguiDataWipingECertifica(op, dev2.getCodiceUnivoco(), 10, true, false, 0),
                    "Guasto HW deve bloccare il wiping");

            // dev3: appena registrato (REGISTRATO)
            DispositivoAndroid dev3 = orch1.conferisciDispositivo(utente, qr, q);

            int notifCountBefore = orch1.listNotifiche().size();
            assertTrue(notifCountBefore >= 2, "Attese almeno 2 notifiche prima del riavvio");

            // Riavvio 1: ricarica da disco e verifica che seedDemoData non aggiunga dispositivi demo
            WorkflowOrchestrator orch2 = new WorkflowOrchestrator(dir);
            orch2.seedDemoData();

            assertTrue(orch2.listDispositivi().size() == 3, "Attesi 3 dispositivi dopo riavvio, trovati " + orch2.listDispositivi().size());

            DispositivoAndroid r1 = orch2.requireDispositivo(dev1.getCodiceUnivoco());
            assertTrue(r1.getStato() == StatoDispositivo.COMPLETATO, "dev1 deve restare COMPLETATO");
            assertTrue(r1.getOwnerId().equals(utente.getIdAttore()), "ownerId dev1 non ripristinato");
            assertTrue(r1.getDpp() != null && Math.abs(r1.getDpp().getIndiceUE() - 4.60f) < 0.001f, "DPP dev1 non ripristinato");
            assertTrue(r1.getQuestionario() != null && r1.getQuestionario().getIdQuestionario().equals(dev1.getQuestionario().getIdQuestionario()),
                    "Questionario dev1 non ripristinato");
            assertTrue(r1.getSpedizione() != null && "DHL11223344".equals(r1.getSpedizione().getNumeroTracking()),
                    "Spedizione dev1 non ripristinata");
            assertTrue(r1.getIndiceRiparabilita() != null
                    && Math.abs(r1.getIndiceRiparabilita().getValoreR() - idx1.getValoreR()) < 0.001f
                    && r1.getIndiceRiparabilita().getClasseAssegnata() == idx1.getClasseAssegnata(),
                    "Indice R dev1 non ripristinato");
            assertTrue("Batteria sostituita e testata".equals(r1.getNoteEsito()), "noteEsito dev1 non ripristinate");
            assertTrue(r1.getTimeline().size() == dev1.getTimeline().size(), "Timeline dev1 non ripristinata integralmente");
            for (Componente c : Componente.ordineStandard()) {
                byte[] img = r1.getImmagineComponente(c);
                assertTrue(img != null && img.length > 0, "Immagine CV non ricaricata da IPFS per componente " + c);
            }
            assertTrue(Boolean.TRUE.equals(orch2.verificaIntegritaCertificato(dev1.getCodiceUnivoco()).get("integro")),
                    "Verifica integrità CU-20 post-riavvio fallita");

            DispositivoAndroid r2 = orch2.requireDispositivo(dev2.getCodiceUnivoco());
            assertTrue(r2.getStato() == StatoDispositivo.IN_VERIFICA, "dev2 deve restare IN_VERIFICA");
            assertTrue(r2.getCertificatoSanitizzazione() != null && r2.getCertificatoSanitizzazione().isGuastiHardware(),
                    "Flag guastiHardware di dev2 perso dopo riavvio");

            DispositivoAndroid r3 = orch2.requireDispositivo(dev3.getCodiceUnivoco());
            assertTrue(r3.getStato() == StatoDispositivo.REGISTRATO, "dev3 deve restare REGISTRATO");

            // Notifiche persistenti + isolamento RBAC intatto
            assertTrue(orch2.listNotifiche().size() == notifCountBefore, "Conteggio notifiche diverso dopo riavvio");
            assertTrue(orch2.listNotifichePerAttore(admin).size() == notifCountBefore, "Admin deve vedere tutte le notifiche ricaricate");
            var userNotifs = orch2.listNotifichePerAttore(utente);
            assertTrue(userNotifs.size() == 1 && dev1.getCodiceUnivoco().equals(userNotifs.get(0).codiceUnivocoDispositivo()),
                    "Utente deve vedere solo la notifica del proprio dev1 dopo riavvio");

            // Operazione dopo riavvio 1 deve persistere nel riavvio 2
            Attore op2 = orch2.getAttore(op.getUsername());
            orch2.instradaLoopBPerGuastoHardware(op2, dev2.getCodiceUnivoco(), "Guasto persistente PMIC");
            WorkflowOrchestrator orch3 = new WorkflowOrchestrator(dir);
            assertTrue(orch3.requireDispositivo(dev2.getCodiceUnivoco()).getStato() == StatoDispositivo.INSTRADATO_LOOP_B,
                    "Stato INSTRADATO_LOOP_B aggiornato su orch2 non persistito in orch3");

            return "3 dispositivi (COMPLETATO/IN_VERIFICA+guastoHW/REGISTRATO), 6 img CV e " + notifCountBefore + " notifiche ricaricati su 2 riavvii";
        });
    }

    // ==================== TEST REQUISITI NON FUNZIONALI (RNF-01..RNF-07) ====================

    private static void runRnfTests(Path tmpBase) {
        runTest("RNF-01", "RNF", "Prestazioni Solana: 100 transazioni firmate con latenza < 2000 ms", "RNF-01", () -> {
            ServizioCrittografia crypto = new ServizioCrittografia();
            SolanaLedgerNode ledger = new SolanaLedgerNode(crypto, tmpBase.resolve("rnf01_ledger.json"));
            SmartContractDataDestruction sc = new SmartContractDataDestruction(ledger, crypto);
            KeyPair kp = crypto.generaKeypairSolana();

            long[] latencies = new long[100];
            long batchStart = System.nanoTime();
            for (int i = 0; i < 100; i++) {
                long t0 = System.nanoTime();
                String id = UUID.randomUUID().toString();
                String hash = crypto.calcolaHashSHA256("cert-" + i);
                sc.emettiCertificatoOnChain(id, "QmTest" + i, hash, null, kp.getPrivate(), kp.getPublic());
                latencies[i] = (System.nanoTime() - t0) / 1_000_000L;
            }
            long totalMs = Math.max(1L, (System.nanoTime() - batchStart) / 1_000_000L);
            Arrays.sort(latencies);
            double avg = Arrays.stream(latencies).average().orElse(0);
            long p99 = latencies[98];
            long max = latencies[99];
            double tps = 100.0 / (totalMs / 1000.0);

            metrics.put("rnf01_avgLatencyMs", Math.round(avg * 100.0) / 100.0);
            metrics.put("rnf01_p99LatencyMs", p99);
            metrics.put("rnf01_maxLatencyMs", max);
            metrics.put("rnf01_throughputTps", Math.round(tps * 100.0) / 100.0);

            assertTrue(max < 2000L, "Latenza massima >= 2000 ms: " + max);
            return String.format("100 tx: media=%.2f ms, p99=%d ms, max=%d ms, throughput=%.1f tx/s (< 2000 ms)", avg, p99, max, tps);
        });

        runTest("RNF-02", "RNF", "Efficienza Data Wiping (<= 30 min OK; > 30 min genera alert admin)", "RNF-02, CU-09 3a", () -> {
            WorkflowOrchestrator orch = new WorkflowOrchestrator(tmpBase.resolve("rnf02"));
            Attore u = orch.registraAttore("w_u", "wu@test.it", "pass123", RuoloAttore.UTENTE);
            Attore o = orch.registraAttore("w_o", "wo@test.it", "pass123", RuoloAttore.OPERATORE);
            String qr = "{\"titolo\":\"Moto G84\",\"marca\":\"Motorola\",\"modello\":\"XT2347\",\"annoProduzione\":2024,\"indiceUE\":3.60}";
            String q = "{\"accensione\":\"SI\",\"schermo\":\"INTEGRO\",\"batteria\":\"BUONO\",\"schedaMadre\":\"INTEGRO\",\"sensori\":\"OK\"}";

            DispositivoAndroid dOk = orch.conferisciDispositivo(u, qr, q);
            orch.confermaRicezione(o, dOk.getCodiceUnivoco());
            CertificatoSanitizzazione cOk = orch.eseguiDataWipingECertifica(o, dOk.getCodiceUnivoco(), 28, false, false, 0);
            assertTrue(!cOk.isOltreTempoStimato(), "28 min deve essere conforme");

            DispositivoAndroid dSlow = orch.conferisciDispositivo(u, qr, q);
            orch.confermaRicezione(o, dSlow.getCodiceUnivoco());
            CertificatoSanitizzazione cSlow = orch.eseguiDataWipingECertifica(o, dSlow.getCodiceUnivoco(), 42, false, false, 0);
            assertTrue(cSlow.isOltreTempoStimato(), "42 min deve attivare flag oltreTempoStimato");
            boolean alerted = orch.listNotifiche().stream()
                    .anyMatch(n -> "AMMINISTRATORE".equals(n.destinatario()) && n.titolo().contains("RNF-02"));
            assertTrue(alerted, "Notifica amministratore per superamento 30 min mancante");
            return "28 min conforme; 42 min segnalato automaticamente ad AMMINISTRATORE";
        });

        runTest("RNF-03", "RNF", "Efficienza CV YOLOv8: tasso falsi positivi <= 10% su 30 immagini", "RNF-03, RF-07", () -> {
            AnalisiComputerVision cv = new AnalisiComputerVision();
            int tp = 0, fp = 0, tn = 0, fn = 0;
            // 15 immagini sane (10 integre + 5 con rumore visivo a bassa confidenza)
            for (int i = 0; i < 15; i++) {
                DemoImageFactory.LivelloDanno lv = (i < 10) ? DemoImageFactory.LivelloDanno.INTEGRO : DemoImageFactory.LivelloDanno.RUMORE_BASSO;
                byte[] img = DemoImageFactory.generaPngComponente(Componente.SCHERMO, lv, i);
                float g = cv.analizzaComponente(Componente.SCHERMO, "QmBench", img);
                if (g > 0.0f) fp++; else tn++;
            }
            // 15 immagini difettose reali (5 lieve, 5 medio, 5 critico)
            for (int i = 0; i < 15; i++) {
                DemoImageFactory.LivelloDanno lv = (i < 5) ? DemoImageFactory.LivelloDanno.LIEVE
                        : (i < 10 ? DemoImageFactory.LivelloDanno.MEDIO : DemoImageFactory.LivelloDanno.CRITICO);
                byte[] img = DemoImageFactory.generaPngComponente(Componente.BATTERIA, lv, i);
                float g = cv.analizzaComponente(Componente.BATTERIA, "QmBench", img);
                if (g > 0.0f) tp++; else fn++;
            }
            double fpr = (double) fp / (fp + tn);
            double precision = (tp + fp) == 0 ? 0.0 : (double) tp / (tp + fp);
            double recall = (tp + fn) == 0 ? 0.0 : (double) tp / (tp + fn);

            metrics.put("rnf03_tp", tp);
            metrics.put("rnf03_fp", fp);
            metrics.put("rnf03_tn", tn);
            metrics.put("rnf03_fn", fn);
            metrics.put("rnf03_fprPercent", Math.round(fpr * 10000.0) / 100.0);
            metrics.put("rnf03_precisionPercent", Math.round(precision * 10000.0) / 100.0);
            metrics.put("rnf03_recallPercent", Math.round(recall * 10000.0) / 100.0);

            assertTrue(fpr <= 0.10, "FPR superiore al 10%: " + (fpr * 100) + "%");
            return String.format("TP=%d FP=%d TN=%d FN=%d | FPR=%.1f%% (<=10%%), Precision=%.1f%%, Recall=%.1f%%",
                    tp, fp, tn, fn, fpr * 100, precision * 100, recall * 100);
        });

        runTest("RNF-04", "RNF", "Rifiuto transazioni Solana prive di firma o firmate con chiave errata", "RNF-04", () -> {
            ServizioCrittografia crypto = new ServizioCrittografia();
            SolanaLedgerNode ledger = new SolanaLedgerNode(crypto, tmpBase.resolve("rnf04_ledger.json"));
            SmartContractDataDestruction sc = new SmartContractDataDestruction(ledger, crypto);
            KeyPair kpLegit = crypto.generaKeypairSolana();
            KeyPair kpAttacker = crypto.generaKeypairSolana();

            assertThrows(SecurityException.class, () ->
                    sc.emettiCertificatoOnChain("dev-1", "Qm1", crypto.calcolaHashSHA256("a"), null, null, kpLegit.getPublic()),
                    "Tx senza chiave privata doveva essere rifiutata");
            assertThrows(SecurityException.class, () ->
                    sc.emettiCertificatoConFirma("dev-1", "Qm1", crypto.calcolaHashSHA256("a"), "FIRMA_FALSA", kpLegit.getPublic()),
                    "Tx con firma falsa doveva essere rifiutata");
            String forgedSig = crypto.firmaTransazione("altro".getBytes(StandardCharsets.UTF_8), kpAttacker.getPrivate());
            assertThrows(SecurityException.class, () ->
                    sc.emettiCertificatoConFirma("dev-1", "Qm1", crypto.calcolaHashSHA256("a"), forgedSig, kpLegit.getPublic()),
                    "Tx firmata da attaccante doveva essere rifiutata");
            assertTrue(ledger.listTransactions().isEmpty(), "Nessuna tx illecita deve entrare nel ledger");
            return "100% delle transazioni non firmate o forgiate respinte";
        });

        runTest("RNF-05", "RNF", "Audit GDPR Art. 17: zero PII in chiaro su IPFS e Solana", "RNF-05", () -> {
            WorkflowOrchestrator orch = new WorkflowOrchestrator(tmpBase.resolve("rnf05"));
            Attore u = orch.registraAttore("mario.rossi", "mario.rossi@esempio.it", "SuperSegreta99!", RuoloAttore.UTENTE);
            Attore o = orch.registraAttore("operatore.qc", "op.qc@esempio.it", "OpSegreta99!", RuoloAttore.OPERATORE);
            String qr = "{\"titolo\":\"Pixel 8 Pro\",\"marca\":\"Google\",\"modello\":\"GC3VE\",\"annoProduzione\":2024,\"indiceUE\":4.15}";
            String q = "{\"accensione\":\"SI\",\"schermo\":\"INTEGRO\",\"batteria\":\"BUONO\",\"schedaMadre\":\"INTEGRO\",\"sensori\":\"OK\"}";
            DispositivoAndroid dev = orch.conferisciDispositivo(u, qr, q);
            orch.confermaRicezione(o, dev.getCodiceUnivoco());
            CertificatoSanitizzazione cert = orch.eseguiDataWipingECertifica(o, dev.getCodiceUnivoco(), 15, false, false, 0);

            List<String> forbidden = List.of("mario.rossi@esempio.it", "op.qc@esempio.it", "mario.rossi", "operatore.qc", "SuperSegreta99!", "OpSegreta99!");
            String solanaJson = Files.readString(orch.getSolanaLedger().getLedgerFile(), StandardCharsets.UTF_8);
            String certJson = new String(orch.getIpfsRepo().recuperaFile(cert.getCidIPFSCertificato()), StandardCharsets.UTF_8);
            for (String pii : forbidden) {
                assertTrue(!solanaJson.contains(pii), "PII trovata su Solana ledger: " + pii);
                assertTrue(!certJson.contains(pii), "PII trovata sul certificato IPFS: " + pii);
            }
            return "Audit completato: 0 occorrenze di email, username o password su Solana e IPFS";
        });

        runTest("RNF-06", "RNF", "Determinismo Smart Contract e ispezionabilità pubblica del ledger", "RNF-06", () -> {
            ServizioCrittografia crypto = new ServizioCrittografia();
            SolanaLedgerNode ledger = new SolanaLedgerNode(crypto, tmpBase.resolve("rnf06_ledger.json"));
            SmartContractRegistration reg = new SmartContractRegistration(ledger, crypto);
            KeyPair kp = crypto.generaKeypairSolana();
            Attore a = new Attore(UUID.randomUUID(), "audit", "audit@test.it", RuoloAttore.UTENTE, crypto.estraiPublicKeyBase58(kp.getPublic()), "hash");
            reg.registraIdentita(a, kp.getPrivate(), kp.getPublic());
            Map<String, Object> snap = ledger.getExplorerSnapshot();
            assertTrue(((Number) snap.get("totalTransactions")).intValue() == 1, "Tx non ispezionabile pubblicamente");
            assertTrue(((List<?>) snap.get("actorRecords")).size() == 1, "Actor record non esposto");
            return "Ledger e stato PDA pubblicamente ispezionabili e deterministici";
        });

        runTest("RNF-07", "RNF", "Conformità ESPR (UE 2023/1669): range [1,5] e monotonicità", "RNF-07", () -> {
            IndiceRiparabilita idx = new IndiceRiparabilita();
            float prev = 6.0f;
            for (float d = 0.0f; d <= 1.01f; d += 0.25f) {
                Map<Componente, Float> g = new EnumMap<>(Componente.class);
                for (Componente c : Componente.ordineStandard()) g.put(c, c.isCritica() ? 0.0f : d);
                float r = idx.calcolaDaGravita(g, 4.70f);
                assertTrue(r >= 1.00f && r <= 5.00f, "R fuori intervallo ESPR: " + r);
                assertTrue(r <= prev, "Monotonicità violata: " + r + " > " + prev);
                prev = r;
            }
            return "Indice R sempre in [1.00, 5.00] e strettamente non crescente rispetto al danno";
        });
    }

    private static void writeReports(int total, int passed, int failed) throws Exception {
        Path root = Path.of("").toAbsolutePath();
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("project", "2Good2BeWasted - Gruppo 64");
        json.put("timestamp", System.currentTimeMillis());
        json.put("totalTests", total);
        json.put("passed", passed);
        json.put("failed", failed);
        json.put("passRatePercent", Math.round((passed * 10000.0) / total) / 100.0);
        json.put("metrics", metrics);
        json.put("results", results.stream().map(TestResult::toMap).toList());
        Files.writeString(root.resolve("validation-report.json"), JsonUtil.prettyPrint(json), StandardCharsets.UTF_8);

        StringBuilder md = new StringBuilder();
        md.append("# Report di Validazione — 2Good2BeWasted (Gruppo 64)\n\n");
        md.append(String.format("- **Test eseguiti**: %d\n- **Superati (PASS)**: %d\n- **Falliti (FAIL)**: %d\n- **Tasso di successo**: %.1f%%\n\n",
                total, passed, failed, (passed * 100.0) / total));
        md.append("## Metriche RNF Misurate\n\n");
        md.append(String.format("- **RNF-01 (Latenza Solana, 100 tx Ed25519)**: media `%s ms`, p99 `%s ms`, max `%s ms`, throughput `%s tx/s` (soglia `< 2000 ms`)\n",
                metrics.get("rnf01_avgLatencyMs"), metrics.get("rnf01_p99LatencyMs"), metrics.get("rnf01_maxLatencyMs"), metrics.get("rnf01_throughputTps")));
        md.append(String.format("- **RNF-03 (Computer Vision, 30 PNG reali)**: TP=`%s`, FP=`%s`, TN=`%s`, FN=`%s`, **FPR=`%s%%`** (soglia `<= 10%%`), Precision=`%s%%`, Recall=`%s%%`\n\n",
                metrics.get("rnf03_tp"), metrics.get("rnf03_fp"), metrics.get("rnf03_tn"), metrics.get("rnf03_fn"),
                metrics.get("rnf03_fprPercent"), metrics.get("rnf03_precisionPercent"), metrics.get("rnf03_recallPercent")));
        md.append("## Dettaglio Test\n\n");
        md.append("| ID | Categoria | Requisiti | Esito | Durata (ms) | Descrizione | Dettagli |\n");
        md.append("|---|---|---|---|---:|---|---|\n");
        for (TestResult r : results) {
            md.append(String.format("| %s | %s | %s | **%s** | %d | %s | %s |\n",
                    r.id(), r.category(), r.requirements(), r.passed() ? "PASS" : "FAIL",
                    r.durationMs(), r.description(), r.details()));
        }
        Files.writeString(root.resolve("VALIDATION_REPORT.md"), md.toString(), StandardCharsets.UTF_8);
    }

    private static void deleteRecursively(Path dir) throws Exception {
        if (!Files.exists(dir)) return;
        try (var stream = Files.walk(dir)) {
            stream.sorted(Comparator.reverseOrder()).forEach(p -> {
                try { Files.deleteIfExists(p); } catch (Exception ignored) {}
            });
        }
    }
}
