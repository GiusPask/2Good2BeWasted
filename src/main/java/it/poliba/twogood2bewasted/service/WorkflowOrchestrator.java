package it.poliba.twogood2bewasted.service;

import it.poliba.twogood2bewasted.blockchain.PdaRecord;
import it.poliba.twogood2bewasted.blockchain.SmartContractDataDestruction;
import it.poliba.twogood2bewasted.blockchain.SmartContractRegistration;
import it.poliba.twogood2bewasted.blockchain.SmartContractWasteManagement;
import it.poliba.twogood2bewasted.blockchain.SolanaLedgerNode;
import it.poliba.twogood2bewasted.crypto.ServizioCrittografia;
import it.poliba.twogood2bewasted.model.Amministratore;
import it.poliba.twogood2bewasted.model.AnalisiComputerVision;
import it.poliba.twogood2bewasted.model.Attore;
import it.poliba.twogood2bewasted.model.CertificatoSanitizzazione;
import it.poliba.twogood2bewasted.model.DigitalProductPassport;
import it.poliba.twogood2bewasted.model.DispositivoAndroid;
import it.poliba.twogood2bewasted.model.IndiceRiparabilita;
import it.poliba.twogood2bewasted.model.QuestionarioStato;
import it.poliba.twogood2bewasted.model.Riciclatore;
import it.poliba.twogood2bewasted.model.Ricondizionatore;
import it.poliba.twogood2bewasted.model.Spedizione;
import it.poliba.twogood2bewasted.model.enums.Componente;
import it.poliba.twogood2bewasted.model.enums.PercorsoSmaltimento;
import it.poliba.twogood2bewasted.model.enums.RuoloAttore;
import it.poliba.twogood2bewasted.model.enums.StatoDispositivo;
import it.poliba.twogood2bewasted.storage.JsonUtil;
import it.poliba.twogood2bewasted.storage.RepositoryIPFS;
import it.poliba.twogood2bewasted.storage.RepositoryPostgreSQL;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Orchestratore centrale dei 4 flussi di sequenza 2Good2BeWasted (CU-01..CU-20).
 */
public class WorkflowOrchestrator {
    private final Path dataDir;
    private final ServizioCrittografia crypto;
    private final RepositoryPostgreSQL postgresRepo;
    private final RepositoryIPFS ipfsRepo;
    private final SolanaLedgerNode solanaLedger;
    private final SmartContractRegistration scRegistration;
    private final SmartContractDataDestruction scDataDestruction;
    private final SmartContractWasteManagement scWasteManagement;

    private final Map<String, Attore> usersByUsername = new ConcurrentHashMap<>();
    private final Map<String, KeyPair> keyPairsByUsername = new ConcurrentHashMap<>();
    private final Map<UUID, DispositivoAndroid> dispositivi = new ConcurrentHashMap<>();
    private final List<NotificaSistema> notifiche = Collections.synchronizedList(new ArrayList<>());

    public WorkflowOrchestrator(Path dataDir) {
        this.dataDir = dataDir;
        this.crypto = new ServizioCrittografia();
        this.postgresRepo = new RepositoryPostgreSQL(dataDir.resolve("postgres_jsonb"));
        this.ipfsRepo = new RepositoryIPFS(crypto, dataDir.resolve("ipfs"));
        this.solanaLedger = new SolanaLedgerNode(crypto, dataDir.resolve("solana_ledger.json"));
        this.scRegistration = new SmartContractRegistration(solanaLedger, crypto);
        this.scDataDestruction = new SmartContractDataDestruction(solanaLedger, crypto);
        this.scWasteManagement = new SmartContractWasteManagement(solanaLedger, crypto);
        loadUsersFromDisk();
        loadDevicesFromDisk();
        loadNotificationsFromDisk();
    }

    /**
     * Inizializza gli account dimostrativi e 5 dispositivi di esempio solo se non già presenti.
     * Preserva sempre gli account creati dall'utente e salvati su disco tra un riavvio e l'altro.
     */
    public void seedDemoData() {
        if (usersByUsername.isEmpty()) {
            registraAttore("utente", "utente@2good2bewasted.it", "password123", RuoloAttore.UTENTE);
            registraAttore("operatore", "operatore@2good2bewasted.it", "password123", RuoloAttore.OPERATORE);
            registraAttore("admin", "admin@2good2bewasted.it", "password123", RuoloAttore.AMMINISTRATORE);
            registraAttore("ricondizionatore", "loopA@2good2bewasted.it", "password123", RuoloAttore.RICONDIZIONATORE_LOOP_A);
            registraAttore("riciclatore", "loopB@2good2bewasted.it", "password123", RuoloAttore.RICICLATORE_LOOP_B);
        }

        if (!dispositivi.isEmpty()) return;

        Attore utente = findDemoOrByRole("utente", RuoloAttore.UTENTE);
        Attore operatore = findDemoOrByRole("operatore", RuoloAttore.OPERATORE);
        Attore ricond = findDemoOrByRole("ricondizionatore", RuoloAttore.RICONDIZIONATORE_LOOP_A);
        Attore ricicl = findDemoOrByRole("riciclatore", RuoloAttore.RICICLATORE_LOOP_B);
        if (utente == null || operatore == null || ricond == null || ricicl == null) {
            return;
        }

        // Demo 1: Fairphone 5 (EPREL 2601105) -> Classe A -> Loop A -> COMPLETATO
        String qr1 = "https://eprel.ec.europa.eu/qr/2601105";
        String q1 = "{\"accensione\":\"SI\",\"schermo\":\"INTEGRO\",\"batteria\":\"BUONO\",\"schedaMadre\":\"INTEGRO\",\"sensori\":\"OK\"}";
        DispositivoAndroid d1 = conferisciDispositivo(utente, qr1, q1);
        registraSpedizione(utente, d1.getCodiceUnivoco(), "DHL", "DHL2G2BW001A");
        confermaRicezione(operatore, d1.getCodiceUnivoco());
        eseguiDataWipingECertifica(operatore, d1.getCodiceUnivoco(), 14, false, false, 0);
        eseguiAnalisiCVeInstrada(operatore, d1.getCodiceUnivoco(),
                DemoImageFactory.generaSetCompleto(DemoImageFactory.LivelloDanno.INTEGRO,
                        Map.of(Componente.BATTERIA, DemoImageFactory.LivelloDanno.LIEVE), 1),
                Map.of());
        completaCicloLoop(ricond, d1.getCodiceUnivoco(), true, "Batteria sostituita con ricambio modulare originale. Test QC superati.");

        // Demo 2: Xiaomi Redmi Note 13 (EPREL 2600530) -> Scheda Madre critica -> Classe E -> Loop B -> COMPLETATO
        String qr2 = "https://eprel.ec.europa.eu/qr/2600530";
        String q2 = "{\"accensione\":\"NO\",\"schermo\":\"INCRINATO\",\"batteria\":\"USURATA\",\"schedaMadre\":\"DANNEGGIATA\",\"sensori\":\"NON_FUNZIONANTI\"}";
        DispositivoAndroid d2 = conferisciDispositivo(utente, qr2, q2);
        registraSpedizione(utente, d2.getCodiceUnivoco(), "GLS", "GLS2G2BW002B");
        confermaRicezione(operatore, d2.getCodiceUnivoco());
        eseguiDataWipingECertifica(operatore, d2.getCodiceUnivoco(), 22, false, false, 0);
        eseguiAnalisiCVeInstrada(operatore, d2.getCodiceUnivoco(),
                DemoImageFactory.generaSetCompleto(DemoImageFactory.LivelloDanno.MEDIO,
                        Map.of(Componente.SCHEDA_MADRE, DemoImageFactory.LivelloDanno.CRITICO,
                               Componente.SCHERMO, DemoImageFactory.LivelloDanno.CRITICO), 2),
                Map.of());
        completaCicloLoop(ricicl, d2.getCodiceUnivoco(), true, "Recuperati 0.03g oro, 14g rame e cobalto dalla batteria.");

        // Demo 3: Samsung SM-F976B (EPREL 2600776, Indice UE 2,78, Classe C) -> SPEDITO (coda OPERATORE Fasi 2-3)
        String qr3 = "https://eprel.ec.europa.eu/qr/2600776";
        String q3 = "{\"accensione\":\"SI\",\"schermo\":\"GRAFFIO_LIEVE\",\"batteria\":\"USURATA\",\"schedaMadre\":\"INTEGRO\",\"sensori\":\"OK\"}";
        DispositivoAndroid d3 = conferisciDispositivo(utente, qr3, q3);
        registraSpedizione(utente, d3.getCodiceUnivoco(), "UPS", "1Z999AA10123456784");

        // Demo 4: Google Pixel 8 (EPREL 2600891, Classe B) -> INSTRADATO_LOOP_A (coda RICONDIZIONATORE_LOOP_A)
        String qr4 = "https://eprel.ec.europa.eu/qr/2600891";
        String q4 = "{\"accensione\":\"SI\",\"schermo\":\"INTEGRO\",\"batteria\":\"USURATA\",\"schedaMadre\":\"INTEGRO\",\"sensori\":\"OK\"}";
        DispositivoAndroid d4 = conferisciDispositivo(utente, qr4, q4);
        registraSpedizione(utente, d4.getCodiceUnivoco(), "BRT", "BRT2G2BW004A");
        confermaRicezione(operatore, d4.getCodiceUnivoco());
        eseguiDataWipingECertifica(operatore, d4.getCodiceUnivoco(), 16, false, false, 0);
        eseguiAnalisiCVeInstrada(operatore, d4.getCodiceUnivoco(),
                DemoImageFactory.generaSetCompleto(DemoImageFactory.LivelloDanno.INTEGRO,
                        Map.of(Componente.BATTERIA, DemoImageFactory.LivelloDanno.MEDIO), 3),
                Map.of());

        // Demo 5: Samsung Galaxy S24 (EPREL 2600412, Classe E) -> INSTRADATO_LOOP_B (coda RICICLATORE_LOOP_B)
        String qr5 = "https://eprel.ec.europa.eu/qr/2600412";
        String q5 = "{\"accensione\":\"NO\",\"schermo\":\"INCRINATO\",\"batteria\":\"GONFIA\",\"schedaMadre\":\"DANNEGGIATA\",\"sensori\":\"NON_FUNZIONANTI\"}";
        DispositivoAndroid d5 = conferisciDispositivo(utente, qr5, q5);
        registraSpedizione(utente, d5.getCodiceUnivoco(), "FEDEX", "FDX2G2BW005B");
        confermaRicezione(operatore, d5.getCodiceUnivoco());
        eseguiDataWipingECertifica(operatore, d5.getCodiceUnivoco(), 24, false, false, 0);
        eseguiAnalisiCVeInstrada(operatore, d5.getCodiceUnivoco(),
                DemoImageFactory.generaSetCompleto(DemoImageFactory.LivelloDanno.MEDIO,
                        Map.of(Componente.SCHEDA_MADRE, DemoImageFactory.LivelloDanno.CRITICO,
                               Componente.BATTERIA, DemoImageFactory.LivelloDanno.CRITICO), 4),
                Map.of());
    }

    // ---- FASE 1: Autenticazione & Conferimento (CU-01..CU-08) ----

    private Attore creaIstanzaAttorePerRuolo(
            UUID idAttore,
            String username,
            String email,
            RuoloAttore ruolo,
            String pubBase58,
            String pwdHash,
            String pubX509Base64,
            long timestampCreazione) {
        Attore attore = switch (ruolo) {
            case AMMINISTRATORE -> new Amministratore(idAttore, username, email, pubBase58, pwdHash);
            case RICONDIZIONATORE_LOOP_A -> new Ricondizionatore(idAttore, username, email, pubBase58, pwdHash);
            case RICICLATORE_LOOP_B -> new Riciclatore(idAttore, username, email, pubBase58, pwdHash);
            default -> new Attore(idAttore, username, email, ruolo, pubBase58, pwdHash);
        };
        attore.setPublicKeyX509Base64(pubX509Base64);
        attore.setTimestampCreazione(timestampCreazione);
        return attore;
    }

    public Attore registraAttore(String username, String email, String rawPassword, RuoloAttore ruolo) {
        if (username == null || username.isBlank() || email == null || email.isBlank()) {
            throw new IllegalArgumentException("Username ed email obbligatori");
        }
        String key = username.trim().toLowerCase();
        if (usersByUsername.containsKey(key)) {
            throw new IllegalArgumentException("Username già esistente: " + username);
        }
        KeyPair kp = crypto.generaKeypairSolana();
        String pubBase58 = crypto.estraiPublicKeyBase58(kp.getPublic());
        String pwdHash = crypto.hashPassword(rawPassword);

        Attore attore = creaIstanzaAttorePerRuolo(
                UUID.randomUUID(),
                username.trim(),
                email.trim(),
                ruolo,
                pubBase58,
                pwdHash,
                crypto.serializzaPublicKeyX509(kp.getPublic()),
                System.currentTimeMillis()
        );

        scRegistration.registraIdentita(attore, kp.getPrivate(), kp.getPublic());
        usersByUsername.put(key, attore);
        keyPairsByUsername.put(key, kp);
        persistUsersToDisk();
        return attore;
    }

    public Attore autentica(String username, String rawPassword) {
        if (username == null || rawPassword == null) {
            throw new SecurityException("Credenziali mancanti");
        }
        Attore attore = usersByUsername.get(username.trim().toLowerCase());
        if (attore == null || !attore.autentica(rawPassword, crypto, scRegistration)) {
            throw new SecurityException("Credenziali non valide o chiave pubblica non autorizzata on-chain (CU-02)");
        }
        return attore;
    }

    public synchronized String aggiornaRuoloUtente(Attore admin, String targetUsername, RuoloAttore nuovoRuolo) {
        verificaPermesso(admin, "GESTISCI_RUOLI");
        if (nuovoRuolo == null) {
            throw new IllegalArgumentException("Nuovo ruolo obbligatorio");
        }
        Attore target = getAttore(targetUsername);
        if (target == null) {
            throw new IllegalArgumentException("Utente non trovato: " + targetUsername);
        }
        if (target.getRuolo() == nuovoRuolo) {
            throw new IllegalArgumentException("L'account " + target.getUsername() + " ha già il ruolo " + nuovoRuolo.name());
        }
        if (target.getRuolo() == RuoloAttore.AMMINISTRATORE && nuovoRuolo != RuoloAttore.AMMINISTRATORE) {
            long adminCount = usersByUsername.values().stream()
                    .filter(a -> a.getRuolo() == RuoloAttore.AMMINISTRATORE)
                    .count();
            if (adminCount <= 1) {
                throw new IllegalStateException(
                        "Impossibile revocare il ruolo all'unico AMMINISTRATORE attivo: promuovi prima un altro account ad AMMINISTRATORE.");
            }
        }
        KeyPair adminKp = keyPairsByUsername.get(admin.getUsername().toLowerCase());
        RuoloAttore ruoloPrecedente = target.getRuolo();
        String tx = ((Amministratore) admin).aggiornaRuoloOnChain(
                target, nuovoRuolo, adminKp.getPrivate(), adminKp.getPublic(), scRegistration);

        // Sostituisce l'istanza in memoria con la sottoclasse corretta (evita ClassCastException su ruoli promossi)
        Attore aggiornato = creaIstanzaAttorePerRuolo(
                target.getIdAttore(),
                target.getUsername(),
                target.getEmail(),
                nuovoRuolo,
                target.getPublicKeySolana(),
                target.getPassword(),
                target.getPublicKeyX509Base64(),
                target.getTimestampCreazione()
        );
        usersByUsername.put(target.getUsername().toLowerCase(), aggiornato);
        persistUsersToDisk();

        aggiungiNotifica("AMMINISTRATORE", "INFO", "Aggiornamento ruolo RBAC on-chain",
                "Il ruolo di " + target.getUsername() + " è stato aggiornato da " + ruoloPrecedente.name()
                        + " a " + nuovoRuolo.name() + " (Tx: " + tx.substring(0, Math.min(14, tx.length())) + "…)", null);
        aggiungiNotifica(target.getUsername(), "INFO", "Il tuo ruolo è cambiato",
                "Nuovo ruolo assegnato dall'amministratore " + admin.getUsername() + ": " + nuovoRuolo.name() + ".", null);
        return tx;
    }

    public DispositivoAndroid conferisciDispositivo(Attore utente, String qrPayload, String risposteJson) {
        verificaPermesso(utente, "CONFERISCI_DISPOSITIVO");
        UUID uuidPratica = UUID.randomUUID();
        DigitalProductPassport dpp = DigitalProductPassport.daQrPayload(uuidPratica, qrPayload);
        if (!dpp.validaQRcode()) {
            throw new IllegalArgumentException("QR code DPP non valido (CU-04 2b)");
        }
        QuestionarioStato questionario = new QuestionarioStato();
        questionario.compila(risposteJson);
        if (!questionario.validaRisposte()) {
            throw new IllegalArgumentException("Questionario incompleto. Campi mancanti: " + questionario.getCampiMancanti() + " (CU-06 2a)");
        }
        boolean salvato = postgresRepo.salvaDPP(dpp);
        if (!salvato) {
            throw new IllegalStateException("Impossibile salvare il DPP su PostgreSQL (CU-05 2a)");
        }

        DispositivoAndroid dev = new DispositivoAndroid(utente.getIdAttore(), utente.getUsername(), qrPayload, dpp.getTitolo());
        dev.setDpp(dpp);
        dev.setQuestionario(questionario);
        dev.setSpedizione(new Spedizione());
        dev.setPdaSolana(scWasteManagement.derivaDevicePDA(dev.getCodiceUnivoco().toString()));
        dev.aggiungiEventoTimeline("DPP salvato su PostgreSQL (UUID: " + dpp.getUuid() + ", Indice UE: " + dpp.getIndiceUE() + ")");
        dispositivi.put(dev.getCodiceUnivoco(), dev);
        persistDevicesToDisk();
        return dev;
    }

    public DispositivoAndroid registraSpedizione(Attore utente, UUID codiceUnivoco, String corriere, String tracking) {
        verificaPermesso(utente, "REGISTRA_SPEDIZIONE");
        DispositivoAndroid dev = requireDispositivo(codiceUnivoco);
        if (dev.getSpedizione() == null) {
            dev.setSpedizione(new Spedizione());
        }
        dev.getSpedizione().registraSpedizione(tracking, corriere);
        dev.aggiornaStato(StatoDispositivo.SPEDITO);
        dev.aggiungiEventoTimeline("Pacco spedito con " + dev.getSpedizione().getCorriere() + " (tracking: " + dev.getSpedizione().getNumeroTracking() + ")");
        persistDevicesToDisk();
        return dev;
    }

    // ---- FASE 2: Ricezione, Data Wiping NIST SP 800-88 e Certificazione (CU-09..CU-11) ----

    public DispositivoAndroid confermaRicezione(Attore operatore, UUID codiceUnivoco) {
        verificaPermesso(operatore, "RICEVI_DISPOSITIVO");
        DispositivoAndroid dev = requireDispositivo(codiceUnivoco);
        if (dev.getSpedizione() != null) {
            dev.getSpedizione().setStatoConsegna("CONSEGNATO_IN_SEDE");
        }
        dev.aggiornaStato(StatoDispositivo.IN_VERIFICA);
        dev.aggiungiEventoTimeline("Pacco ricevuto e verificato dall'operatore " + operatore.getUsername());
        persistDevicesToDisk();
        return dev;
    }

    public CertificatoSanitizzazione eseguiDataWipingECertifica(
            Attore operatore,
            UUID codiceUnivoco,
            int durataMinuti,
            boolean guastoHardware,
            boolean residuiDati,
            int badSectors) {
        verificaPermesso(operatore, "GESTISCI_WIPING");
        DispositivoAndroid dev = requireDispositivo(codiceUnivoco);
        if (dev.getStato() != StatoDispositivo.IN_VERIFICA) {
            throw new IllegalStateException("Il dispositivo deve essere IN_VERIFICA prima del Data Wiping (attuale: " + dev.getStato() + ")");
        }
        CertificatoSanitizzazione cert = new CertificatoSanitizzazione();
        boolean ok = cert.eseguiDataWiping(codiceUnivoco, durataMinuti, guastoHardware, residuiDati, badSectors);
        dev.setCertificatoSanitizzazione(cert);

        if (cert.isOltreTempoStimato()) {
            aggiungiNotifica("AMMINISTRATORE", "WARNING", "RNF-02: Data Wiping oltre 30 minuti",
                    "La sanitizzazione del dispositivo " + dev.getModello() + " ha richiesto " + durataMinuti + " minuti (soglia max 30 min).",
                    codiceUnivoco);
        }

        if (!ok) {
            if (guastoHardware) {
                dev.aggiungiEventoTimeline("Data Wiping interrotto: guasto hardware rilevato (CU-09 2a)");
                persistDevicesToDisk();
                aggiungiNotifica("AMMINISTRATORE", "ERROR", "Guasto HW durante Data Wiping",
                        "Impossibile avviare la sanitizzazione su " + dev.getModello() + " (" + codiceUnivoco + ").",
                        codiceUnivoco);
                throw new IllegalStateException("Impossibile avviare il Data Wiping: guasto hardware (CU-09 2a)");
            }
            dev.aggiungiEventoTimeline("Convalida sanitizzazione rifiutata: dati residui rilevati (CU-10 1a). Ripetere wiping.");
            persistDevicesToDisk();
            throw new IllegalStateException("Rilevati dati residui: certificato non generato, ripetere il Data Wiping (CU-10 1a)");
        }

        byte[] certBytes = cert.generaCertificato();
        String cid = ipfsRepo.caricaCertificato(cert.getIdCertificato(), certBytes);
        String hash = crypto.calcolaHashSHA256(certBytes);
        cert.setCidIPFSCertificato(cid);
        cert.setHashSHA256Certificato(hash);

        KeyPair opKp = keyPairsByUsername.get(operatore.getUsername().toLowerCase());
        String pda = scDataDestruction.derivaDevicePDA(codiceUnivoco.toString());
        String txSig = scDataDestruction.emettiCertificatoOnChain(
                codiceUnivoco.toString(), cid, hash, pda, opKp.getPrivate(), opKp.getPublic());
        cert.setPdaSolana(pda);
        cert.setTxSignature(txSig);
        dev.setPdaSolana(pda);
        dev.aggiornaStato(StatoDispositivo.SANITIZZATO);
        dev.aggiungiEventoTimeline("Data Wiping NIST SP 800-88 certificato (" + durataMinuti + " min). CID: " + cid.substring(0, 12) + "...");
        persistDevicesToDisk();
        return cert;
    }

    /**
     * Instrada direttamente a Loop B un dispositivo in stato IN_VERIFICA su cui
     * la Fase 2 ha rilevato un guasto hardware (CU-09 2a), evitando l'analisi CV.
     * Il report caricato su IPFS e i dati ancorati su Solana NON contengono PII (RNF-05).
     */
    public IndiceRiparabilita instradaLoopBPerGuastoHardware(Attore operatore, UUID codiceUnivoco, String motivo) {
        verificaPermesso(operatore, "GESTISCI_WIPING");
        DispositivoAndroid dev = requireDispositivo(codiceUnivoco);
        if (dev.getStato() != StatoDispositivo.IN_VERIFICA) {
            throw new IllegalStateException("Il dispositivo deve essere in stato IN_VERIFICA per l'instradamento diretto a Loop B (attuale: " + dev.getStato() + ")");
        }
        CertificatoSanitizzazione cert = dev.getCertificatoSanitizzazione();
        if (cert == null || !cert.isGuastiHardware()) {
            throw new IllegalStateException("Instradamento diretto a Loop B consentito solo dopo rilevamento di guasto hardware in Fase 2 (CU-09 2a)");
        }

        Float indiceUE = (dev.getDpp() != null) ? postgresRepo.recuperaIndice(dev.getDpp().getUuid()) : null;
        if (indiceUE == null && dev.getDpp() != null) {
            indiceUE = dev.getDpp().estraiIndice();
        }

        IndiceRiparabilita indice = new IndiceRiparabilita();
        float valoreR = indice.calcolaDaGravita(Map.of(Componente.SCHEDA_MADRE, 1.0f), indiceUE);

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("tipo", "REPORT_GUASTO_HARDWARE_LOOP_B");
        report.put("codiceUnivocoPratica", codiceUnivoco.toString());
        report.put("riferimentoCU", "CU-09 2a");
        report.put("valoreR", valoreR);
        report.put("classeAssegnata", indice.getClasseAssegnata().name());
        report.put("percorso", indice.getPercorso().name());
        report.put("sanitizzazioneRichiesta", "NIST SP 800-88 Destroy (Distruzione fisica supporti in Loop B)");
        report.put("timestampEpochMs", System.currentTimeMillis());

        byte[] reportBytes = JsonUtil.prettyPrint(report).getBytes(StandardCharsets.UTF_8);
        String cidReport = ipfsRepo.caricaFile(reportBytes, "application/json");
        String hashReport = crypto.calcolaHashSHA256(reportBytes);

        KeyPair opKp = keyPairsByUsername.get(operatore.getUsername().toLowerCase());
        String pda = scWasteManagement.derivaDevicePDA(codiceUnivoco.toString());
        String txSig = scWasteManagement.registraAnalisiEInstrada(
                codiceUnivoco.toString(),
                cidReport,
                hashReport,
                valoreR,
                indice.getClasseAssegnata(),
                indice.getPercorso(),
                pda,
                opKp.getPrivate(),
                opKp.getPublic()
        );
        indice.setTxSignature(txSig);
        dev.setIndiceRiparabilita(indice);
        dev.setPdaSolana(pda);
        dev.aggiornaStato(StatoDispositivo.INSTRADATO_LOOP_B);

        String motivoClean = (motivo != null && !motivo.isBlank()) ? motivo.trim() : null;
        String dettaglioMotivo = motivoClean != null ? " — Motivo: " + motivoClean : "";
        dev.aggiungiEventoTimeline("Instradamento diretto a Loop B per guasto hardware (CU-09 2a)" + dettaglioMotivo
                + ". Report CID: " + cidReport.substring(0, Math.min(12, cidReport.length())) + "...");
        persistDevicesToDisk();

        aggiungiNotifica("AMMINISTRATORE", "WARNING", "Instradamento diretto Loop B (Guasto HW)",
                "Il dispositivo " + dev.getModello() + " (" + codiceUnivoco + ") è stato instradato direttamente a Loop B per guasto HW"
                        + dettaglioMotivo + ".",
                codiceUnivoco);
        aggiungiNotifica("RICICLATORE_LOOP_B", "INFO", "Nuovo dispositivo Loop B (Guasto HW — NIST Destroy)",
                dev.getModello() + " (" + indice.getClasseAssegnata() + ", R=" + valoreR
                        + ") instradato direttamente per guasto hardware: richiesta distruzione fisica dei supporti di memoria.",
                codiceUnivoco);
        return indice;
    }

    // ---- FASE 3: Computer Vision YOLOv8/HITL, Indice R e Instradamento (CU-12..CU-16) ----

    public IndiceRiparabilita eseguiAnalisiCVeInstrada(
            Attore operatore,
            UUID codiceUnivoco,
            Map<Componente, byte[]> immaginiOrdinate,
            Map<Componente, Float> hitlOverrides) {
        verificaPermesso(operatore, "ESEGUI_CV");
        DispositivoAndroid dev = requireDispositivo(codiceUnivoco);
        if (dev.getStato() != StatoDispositivo.SANITIZZATO) {
            throw new IllegalStateException("Il dispositivo deve essere SANITIZZATO prima dell'analisi CV (attuale: " + dev.getStato() + ")");
        }

        List<Componente> ordine = Componente.ordineStandard();
        List<byte[]> listaImg = new ArrayList<>();
        for (Componente c : ordine) {
            byte[] img = immaginiOrdinate.get(c);
            if (img == null || img.length == 0) {
                throw new IllegalArgumentException("Immagine mancante per componente " + c + " (CU-14 2a)");
            }
            listaImg.add(img);
            dev.salvaImmagineComponente(c, img);
        }

        AnalisiComputerVision cv = new AnalisiComputerVision();
        cv.impostaImmaginiAcquisite(listaImg);
        if (hitlOverrides != null) {
            hitlOverrides.forEach((comp, grav) ->
                    cv.impostaOverrideHITL(comp, grav, "Correzione esperta operatore " + operatore.getUsername()));
        }

        IndiceRiparabilita indice = new IndiceRiparabilita(cv);
        Map<Componente, byte[]> assoc = indice.associaDati(ordine, listaImg);

        // Recupera indice UE da PostgreSQL (CU-15)
        Float indiceUE = postgresRepo.recuperaIndice(dev.getDpp().getUuid());
        if (indiceUE == null) {
            indiceUE = dev.getDpp().estraiIndice();
        }

        // Esegue inferenza CV su tutte le 6 immagini + calcolo Indice R
        float valoreR = indice.calcolaIndiceR(assoc, indiceUE);

        // Archivia bundle immagini + report su IPFS e calcola SHA-256 (CU-13)
        List<String> nomiComp = ordine.stream().map(Enum::name).toList();
        String reportJson = JsonUtil.stringify(cv.toMap());
        String cidImmagini = ipfsRepo.caricaBundleImmagini(listaImg, nomiComp, reportJson);
        byte[] bundleBytes = ipfsRepo.recuperaFile(cidImmagini);
        String hashImmagini = crypto.calcolaHashSHA256(bundleBytes);
        cv.setCidIPFSImmagini(cidImmagini);
        cv.setHashSHA256Immagini(hashImmagini);

        dev.setAnalisiComputerVision(cv);
        dev.setIndiceRiparabilita(indice);
        dev.aggiornaStato(StatoDispositivo.ANALIZZATO);

        // Registra su Smart Contract Waste Management & instrada Loop A / Loop B (CU-16)
        KeyPair opKp = keyPairsByUsername.get(operatore.getUsername().toLowerCase());
        String pda = scWasteManagement.derivaDevicePDA(codiceUnivoco.toString());
        String txSig = scWasteManagement.registraAnalisiEInstrada(
                codiceUnivoco.toString(),
                cidImmagini,
                hashImmagini,
                valoreR,
                indice.getClasseAssegnata(),
                indice.getPercorso(),
                pda,
                opKp.getPrivate(),
                opKp.getPublic()
        );
        indice.setTxSignature(txSig);
        dev.setPdaSolana(pda);

        if (indice.getPercorso() == PercorsoSmaltimento.LOOP_A_RICONDIZIONAMENTO) {
            dev.aggiornaStato(StatoDispositivo.INSTRADATO_LOOP_A);
            aggiungiNotifica("RICONDIZIONATORE_LOOP_A", "INFO", "Nuovo dispositivo instradato a Loop A",
                    dev.getModello() + " (" + indice.getClasseAssegnata() + ", R=" + valoreR + ") pronto per ricondizionamento.",
                    codiceUnivoco);
        } else {
            dev.aggiornaStato(StatoDispositivo.INSTRADATO_LOOP_B);
            aggiungiNotifica("RICICLATORE_LOOP_B", "INFO", "Nuovo dispositivo instradato a Loop B",
                    dev.getModello() + " (" + indice.getClasseAssegnata() + ", R=" + valoreR + ") destinato al recupero materie prime.",
                    codiceUnivoco);
        }
        persistDevicesToDisk();
        return indice;
    }

    // ---- Completamento Loop A / Loop B (CU-17, CU-18) ----

    public String completaCicloLoop(Attore esecutore, UUID codiceUnivoco, boolean esitoPositivo, String note) {
        DispositivoAndroid dev = requireDispositivo(codiceUnivoco);
        KeyPair kp = keyPairsByUsername.get(esecutore.getUsername().toLowerCase());
        String txSig;
        if (dev.getStato() == StatoDispositivo.INSTRADATO_LOOP_A) {
            verificaPermesso(esecutore, "REGISTRA_RICONDIZIONAMENTO");
            txSig = ((Ricondizionatore) esecutore).registraRicondizionamento(
                    dev, esitoPositivo, note, kp.getPrivate(), kp.getPublic(), scWasteManagement);
        } else if (dev.getStato() == StatoDispositivo.INSTRADATO_LOOP_B) {
            verificaPermesso(esecutore, "REGISTRA_RICICLO");
            if (esitoPositivo) {
                CertificatoSanitizzazione cert = dev.getCertificatoSanitizzazione();
                if (cert != null && cert.isGuastiHardware() && !cert.isWipingSuperato()) {
                    cert.registraDistruzioneFisica(codiceUnivoco);
                    byte[] certBytes = cert.generaCertificato();
                    String cid = ipfsRepo.caricaCertificato(cert.getIdCertificato(), certBytes);
                    String hash = crypto.calcolaHashSHA256(certBytes);
                    cert.setCidIPFSCertificato(cid);
                    cert.setHashSHA256Certificato(hash);
                    String pda = scDataDestruction.derivaDevicePDA(codiceUnivoco.toString());
                    String certTxSig = scDataDestruction.emettiCertificatoOnChain(
                            codiceUnivoco.toString(), cid, hash, pda, kp.getPrivate(), kp.getPublic());
                    cert.setPdaSolana(pda);
                    cert.setTxSignature(certTxSig);
                    dev.setPdaSolana(pda);
                    dev.aggiungiEventoTimeline("Distruzione fisica supporti di memoria certificata (NIST SP 800-88 Destroy). CID: "
                            + cid.substring(0, Math.min(12, cid.length())) + "...");
                }
            }
            txSig = ((Riciclatore) esecutore).registraRecuperoMateriali(
                    dev, esitoPositivo, note, kp.getPrivate(), kp.getPublic(), scWasteManagement);
        } else {
            throw new IllegalStateException("Dispositivo non instradato in Loop A o Loop B (attuale: " + dev.getStato() + ")");
        }

        if (esitoPositivo) {
            String riepilogo = dev.getIndiceRiparabilita() != null
                    ? (dev.getIndiceRiparabilita().getClasseAssegnata() + ", R=" + dev.getIndiceRiparabilita().getValoreR())
                    : "Loop B";
            aggiungiNotifica(dev.getOwnerUsername(), "SUCCESS", "Lavorazione completata!",
                    "Il tuo " + dev.getModello() + " ha completato il ciclo (" + riepilogo
                            + "). Verifica il certificato in-app.",
                    codiceUnivoco);
        } else {
            aggiungiNotifica("AMMINISTRATORE", "ERROR", "Esito negativo " + dev.getStato().name(),
                    "Segnalazione su " + dev.getModello() + " (" + codiceUnivoco + "): " + note,
                    codiceUnivoco);
        }
        persistDevicesToDisk();
        return txSig;
    }

    // ---- FASE 4: Verifica Crittografica Byte-by-Byte (CU-19, CU-20, RF-19) ----

    public Map<String, Object> verificaIntegritaCertificato(UUID codiceUnivoco) {
        DispositivoAndroid dev = requireDispositivo(codiceUnivoco);
        CertificatoSanitizzazione cert = dev.getCertificatoSanitizzazione();
        if (cert == null || cert.getCidIPFSCertificato() == null) {
            throw new IllegalStateException("Nessun certificato di sanitizzazione disponibile per questo dispositivo");
        }
        String cid = cert.getCidIPFSCertificato();
        byte[] ipfsBytes = ipfsRepo.recuperaFile(cid);
        if (ipfsBytes == null) {
            throw new IllegalStateException("Certificato non reperibile su IPFS (CID: " + cid + ")");
        }
        String hashLocale = crypto.calcolaHashSHA256(ipfsBytes);
        PdaRecord pdaRecord = scDataDestruction.leggiCertificatoPDA(codiceUnivoco.toString());
        if (pdaRecord == null || pdaRecord.getCertHashSha256() == null) {
            throw new IllegalStateException("Record PDA Solana non trovato per il dispositivo");
        }
        String hashOnChain = pdaRecord.getCertHashSha256();
        boolean integro = crypto.verificaIntegritaByteByByte(hashLocale, hashOnChain);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("codiceUnivoco", codiceUnivoco.toString());
        res.put("cidIPFS", cid);
        res.put("pdaAddress", pdaRecord.getPdaAddress());
        res.put("hashLocaleSHA256", hashLocale);
        res.put("hashOnChainSHA256", hashOnChain);
        res.put("integro", integro);
        res.put("badge", integro ? "Certificato Integro al 100%" : "DOCUMENTO ALTERATO — Verifica Fallita!");
        if (integro) {
            res.put("certificatoJSON", new String(ipfsBytes, StandardCharsets.UTF_8));
        }
        return res;
    }

    /**
     * Simula alterazione di 1 byte su IPFS per dimostrare in live demo / test la Tamper Detection (CU-20 4a).
     */
    public void simulaManomissioneCertificato(UUID codiceUnivoco) {
        DispositivoAndroid dev = requireDispositivo(codiceUnivoco);
        CertificatoSanitizzazione cert = dev.getCertificatoSanitizzazione();
        if (cert == null || cert.getCidIPFSCertificato() == null) {
            throw new IllegalStateException("Certificato non presente");
        }
        byte[] current = ipfsRepo.recuperaFile(cert.getCidIPFSCertificato());
        byte[] tampered = current.clone();
        // Inversione di 1 singolo bit
        tampered[tampered.length / 2] = (byte) (tampered[tampered.length / 2] ^ 0x01);
        ipfsRepo.simulaManomissioneOffChain(cert.getCidIPFSCertificato(), tampered);
        dev.aggiungiEventoTimeline("[DEMO] Simulazione manomissione di 1 bit sul certificato IPFS.");
        persistDevicesToDisk();
    }

    // ---- Utility e Getter ----

    private void verificaPermesso(Attore attore, String permesso) {
        if (attore == null || !attore.verificaPermessi(permesso)) {
            throw new SecurityException("Accesso negato: ruolo " + (attore != null ? attore.getRuolo() : "ANONIMO")
                    + " non autorizzato per " + permesso);
        }
    }

    public void aggiungiNotifica(String destinatario, String livello, String titolo, String messaggio, UUID devId) {
        synchronized (notifiche) {
            notifiche.add(0, new NotificaSistema(UUID.randomUUID(), destinatario, livello, titolo, messaggio, devId, System.currentTimeMillis()));
            persistNotificationsToDisk();
        }
    }

    public DispositivoAndroid requireDispositivo(UUID id) {
        DispositivoAndroid d = dispositivi.get(id);
        if (d == null) {
            throw new IllegalArgumentException("Dispositivo non trovato: " + id);
        }
        return d;
    }

    public Attore getAttore(String username) {
        if (username == null) return null;
        return usersByUsername.get(username.trim().toLowerCase());
    }

    public KeyPair getKeyPair(String username) {
        return keyPairsByUsername.get(username.trim().toLowerCase());
    }

    public List<Attore> listAttori() {
        List<Attore> list = new ArrayList<>(usersByUsername.values());
        list.sort((a, b) -> a.getUsername().compareToIgnoreCase(b.getUsername()));
        return list;
    }

    public List<DispositivoAndroid> listDispositivi() {
        List<DispositivoAndroid> list = new ArrayList<>(dispositivi.values());
        list.sort((a, b) -> Long.compare(
                (Long) b.toMap().get("createdAt"),
                (Long) a.toMap().get("createdAt")));
        return list;
    }

    /**
     * Filtra rigorosamente i dispositivi visibili in base al ruolo RBAC dell'attore autenticato.
     */
    public List<DispositivoAndroid> listDispositiviPerAttore(Attore attore) {
        if (attore == null) return List.of();
        List<DispositivoAndroid> all = listDispositivi();
        return switch (attore.getRuolo()) {
            case AMMINISTRATORE -> all;
            case UTENTE -> all.stream()
                    .filter(d -> attore.getIdAttore().equals(d.getOwnerId()))
                    .toList();
            case OPERATORE -> all.stream()
                    .filter(d -> d.getStato() != StatoDispositivo.REGISTRATO)
                    .toList();
            case RICONDIZIONATORE_LOOP_A -> all.stream()
                    .filter(d -> d.getStato() == StatoDispositivo.INSTRADATO_LOOP_A
                            || (d.getStato() == StatoDispositivo.COMPLETATO
                            && d.getIndiceRiparabilita() != null
                            && d.getIndiceRiparabilita().getPercorso() == PercorsoSmaltimento.LOOP_A_RICONDIZIONAMENTO))
                    .toList();
            case RICICLATORE_LOOP_B -> all.stream()
                    .filter(d -> d.getStato() == StatoDispositivo.INSTRADATO_LOOP_B
                            || (d.getStato() == StatoDispositivo.COMPLETATO
                            && d.getIndiceRiparabilita() != null
                            && d.getIndiceRiparabilita().getPercorso() == PercorsoSmaltimento.LOOP_B_RICICLO_MATERIE_PRIME))
                    .toList();
        };
    }

    public DispositivoAndroid requireDispositivoVisibile(Attore attore, UUID id) {
        DispositivoAndroid d = requireDispositivo(id);
        boolean visible = listDispositiviPerAttore(attore).stream()
                .anyMatch(item -> item.getCodiceUnivoco().equals(id));
        if (!visible) {
            throw new SecurityException("Accesso negato: il ruolo " + attore.getRuolo()
                    + " non può accedere al dispositivo " + id);
        }
        return d;
    }

    public List<NotificaSistema> listNotifiche() {     // Per debug e test, senza filtraggio RBAC
        synchronized (notifiche) {
            return new ArrayList<>(notifiche);
        }
    }

    public List<NotificaSistema> listNotifichePerAttore(Attore attore) {
        if (attore == null) return List.of();
        synchronized (notifiche) {
            if (attore.getRuolo() == RuoloAttore.AMMINISTRATORE) {
                return new ArrayList<>(notifiche);
            }
            if (attore.getRuolo() == RuoloAttore.UTENTE) {
                return notifiche.stream()
                        .filter(n -> {
                            if (n.codiceUnivocoDispositivo() == null) return false;
                            if (!attore.getUsername().equalsIgnoreCase(n.destinatario())) return false;
                            DispositivoAndroid dev = dispositivi.get(n.codiceUnivocoDispositivo());
                            return dev != null && attore.getIdAttore().equals(dev.getOwnerId());
                        })
                        .toList();
            }
            return notifiche.stream()
                    .filter(n -> attore.getUsername().equalsIgnoreCase(n.destinatario())
                            || attore.getRuolo().name().equalsIgnoreCase(n.destinatario()))
                    .toList();
        }
    }

    private Attore findDemoOrByRole(String preferredUsername, RuoloAttore ruolo) {
        Attore pref = usersByUsername.get(preferredUsername.toLowerCase());
        if (pref != null && pref.getRuolo() == ruolo && keyPairsByUsername.containsKey(preferredUsername.toLowerCase())) {
            return pref;
        }
        return usersByUsername.values().stream()
                .filter(a -> a.getRuolo() == ruolo && keyPairsByUsername.containsKey(a.getUsername().toLowerCase()))
                .findFirst()
                .orElse(null);
    }

    private Path getUsersFile() {
        return dataDir.resolve("postgres_jsonb").resolve("attori.json");
    }

    private Path getKeystoreFile() {
        return dataDir.resolve("wallets").resolve("ed25519_keystore.json");
    }

    private synchronized void persistUsersToDisk() {
        if (dataDir == null) return;
        try {
            Path usersFile = getUsersFile();
            Path keystoreFile = getKeystoreFile();
            Files.createDirectories(usersFile.getParent());
            Files.createDirectories(keystoreFile.getParent());

            List<Map<String, Object>> rows = new ArrayList<>();
            for (Attore a : listAttori()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("idAttore", a.getIdAttore().toString());
                m.put("username", a.getUsername());
                m.put("email", a.getEmail());
                m.put("ruolo", a.getRuolo().name());
                m.put("publicKeySolana", a.getPublicKeySolana());
                m.put("passwordHash", a.getPassword());
                m.put("publicKeyX509Base64", a.getPublicKeyX509Base64());
                m.put("timestampCreazione", a.getTimestampCreazione());
                rows.add(m);
            }
            Map<String, Object> table = new LinkedHashMap<>();
            table.put("table", "attori");
            table.put("engine", "PostgreSQL 16 JSONB (storage locale)");
            table.put("count", rows.size());
            table.put("rows", rows);
            Files.writeString(usersFile, JsonUtil.prettyPrint(table), StandardCharsets.UTF_8);

            Map<String, Object> keys = new LinkedHashMap<>();
            for (Map.Entry<String, KeyPair> e : keyPairsByUsername.entrySet()) {
                Map<String, Object> k = new LinkedHashMap<>();
                k.put("publicKeyX509", crypto.serializzaPublicKeyX509(e.getValue().getPublic()));
                k.put("privateKeyPkcs8", crypto.serializzaPrivateKeyPkcs8(e.getValue().getPrivate()));
                keys.put(e.getKey(), k);
            }
            Files.writeString(keystoreFile, JsonUtil.prettyPrint(keys), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Impossibile salvare gli account utente su disco", e);
        }
    }

    @SuppressWarnings("unchecked")
    private synchronized void loadUsersFromDisk() {
        if (dataDir == null) return;
        Path usersFile = getUsersFile();
        Path keystoreFile = getKeystoreFile();
        if (!Files.exists(usersFile)) return;
        try {
            if (Files.exists(keystoreFile)) {
                Map<String, Object> keys = JsonUtil.parseObject(Files.readString(keystoreFile, StandardCharsets.UTF_8));
                for (Map.Entry<String, Object> e : keys.entrySet()) {
                    if (e.getValue() instanceof Map<?, ?> km) {
                        Object pubB64 = km.get("publicKeyX509");
                        Object privB64 = km.get("privateKeyPkcs8");
                        if (pubB64 instanceof String ps && privB64 instanceof String pvs) {
                            PublicKey pub = crypto.deserializzaPublicKeyX509(ps);
                            PrivateKey priv = crypto.deserializzaPrivateKeyPkcs8(pvs);
                            keyPairsByUsername.put(e.getKey().toLowerCase(), new KeyPair(pub, priv));
                        }
                    }
                }
            }

            Map<String, Object> table = JsonUtil.parseObject(Files.readString(usersFile, StandardCharsets.UTF_8));
            if (table.get("rows") instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m) {
                        UUID id = UUID.fromString(String.valueOf(m.get("idAttore")));
                        String username = String.valueOf(m.get("username"));
                        String email = String.valueOf(m.get("email"));
                        RuoloAttore ruolo = RuoloAttore.valueOf(String.valueOf(m.get("ruolo")));
                        String pubBase58 = String.valueOf(m.get("publicKeySolana"));
                        String pwdHash = String.valueOf(m.get("passwordHash"));
                        String pubX509 = m.get("publicKeyX509Base64") != null ? String.valueOf(m.get("publicKeyX509Base64")) : null;
                        long ts = m.get("timestampCreazione") instanceof Number n ? n.longValue() : System.currentTimeMillis();

                        Attore attore = creaIstanzaAttorePerRuolo(id, username, email, ruolo, pubBase58, pwdHash, pubX509, ts);
                        String key = username.toLowerCase();
                        usersByUsername.put(key, attore);

                        KeyPair kp = keyPairsByUsername.get(key);
                        if (kp != null && scRegistration.getIdentitaOnChain(pubBase58) == null) {
                            scRegistration.registraIdentita(attore, kp.getPrivate(), kp.getPublic());
                        }
                    }
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Errore caricamento account utente da disco", e);
        }
    }

    private Path getDevicesFile() {
        return dataDir.resolve("postgres_jsonb").resolve("dispositivi.json");
    }

    private Path getNotificationsFile() {
        return dataDir.resolve("postgres_jsonb").resolve("notifiche.json");
    }

    private synchronized void persistDevicesToDisk() {
        if (dataDir == null) return;
        try {
            Path devicesFile = getDevicesFile();
            Files.createDirectories(devicesFile.getParent());
            List<Map<String, Object>> rows = new ArrayList<>();
            for (DispositivoAndroid d : listDispositivi()) {
                rows.add(d.toMap());
            }
            Map<String, Object> table = new LinkedHashMap<>();
            table.put("table", "dispositivi");
            table.put("engine", "PostgreSQL 16 JSONB (storage locale)");
            table.put("count", rows.size());
            table.put("rows", rows);
            Files.writeString(devicesFile, JsonUtil.prettyPrint(table), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Impossibile salvare i dispositivi su disco", e);
        }
    }

    @SuppressWarnings("unchecked")
    private synchronized void loadDevicesFromDisk() {
        if (dataDir == null) return;
        Path devicesFile = getDevicesFile();
        if (!Files.exists(devicesFile)) return;
        try {
            Map<String, Object> table = JsonUtil.parseObject(Files.readString(devicesFile, StandardCharsets.UTF_8));
            if (table.get("rows") instanceof List<?> list) {
                List<Componente> ordine = Componente.ordineStandard();
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m) {
                        Map<String, Object> row = (Map<String, Object>) m;
                        DigitalProductPassport dpp = null;
                        if (row.get("dppUuid") instanceof String dppIdStr && !dppIdStr.isBlank()) {
                            try {
                                dpp = postgresRepo.recuperaDPP(UUID.fromString(dppIdStr));
                            } catch (IllegalArgumentException ignored) {}
                        }
                        DispositivoAndroid dev = DispositivoAndroid.fromMap(row, dpp);
                        if (dev.getCodiceUnivoco() == null) continue;
                        if (dev.getAnalisiComputerVision() != null
                                && dev.getAnalisiComputerVision().getCidIPFSImmagini() != null) {
                            List<byte[]> imgs = ipfsRepo.recuperaBundleImmagini(
                                    dev.getAnalisiComputerVision().getCidIPFSImmagini());
                            for (int i = 0; i < Math.min(ordine.size(), imgs.size()); i++) {
                                byte[] img = imgs.get(i);
                                if (img != null && img.length > 0) {
                                    dev.salvaImmagineComponente(ordine.get(i), img);
                                }
                            }
                        }
                        dispositivi.put(dev.getCodiceUnivoco(), dev);
                    }
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Errore caricamento dispositivi da disco", e);
        }
    }

    private synchronized void persistNotificationsToDisk() {
        if (dataDir == null) return;
        try {
            Path notifFile = getNotificationsFile();
            Files.createDirectories(notifFile.getParent());
            List<Map<String, Object>> rows = new ArrayList<>();
            synchronized (notifiche) {
                for (NotificaSistema n : notifiche) {
                    rows.add(n.toMap());
                }
            }
            Map<String, Object> table = new LinkedHashMap<>();
            table.put("table", "notifiche");
            table.put("engine", "PostgreSQL 16 JSONB (storage locale)");
            table.put("count", rows.size());
            table.put("rows", rows);
            Files.writeString(notifFile, JsonUtil.prettyPrint(table), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Impossibile salvare le notifiche su disco", e);
        }
    }

    @SuppressWarnings("unchecked")
    private synchronized void loadNotificationsFromDisk() {
        if (dataDir == null) return;
        Path notifFile = getNotificationsFile();
        if (!Files.exists(notifFile)) return;
        try {
            Map<String, Object> table = JsonUtil.parseObject(Files.readString(notifFile, StandardCharsets.UTF_8));
            if (table.get("rows") instanceof List<?> list) {
                synchronized (notifiche) {
                    notifiche.clear();
                    for (Object item : list) {
                        if (item instanceof Map<?, ?> m) {
                            notifiche.add(NotificaSistema.fromMap((Map<String, Object>) m));
                        }
                    }
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Errore caricamento notifiche da disco", e);
        }
    }

    public Path getDataDir() { return dataDir; }
    public ServizioCrittografia getCrypto() { return crypto; }
    public RepositoryPostgreSQL getPostgresRepo() { return postgresRepo; }
    public RepositoryIPFS getIpfsRepo() { return ipfsRepo; }
    public SolanaLedgerNode getSolanaLedger() { return solanaLedger; }
    public SmartContractRegistration getScRegistration() { return scRegistration; }
    public SmartContractDataDestruction getScDataDestruction() { return scDataDestruction; }
    public SmartContractWasteManagement getScWasteManagement() { return scWasteManagement; }
}
