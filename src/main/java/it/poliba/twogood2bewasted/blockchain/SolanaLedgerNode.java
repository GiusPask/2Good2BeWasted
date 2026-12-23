package it.poliba.twogood2bewasted.blockchain;

import it.poliba.twogood2bewasted.crypto.ServizioCrittografia;
import it.poliba.twogood2bewasted.model.enums.RuoloAttore;
import it.poliba.twogood2bewasted.storage.JsonUtil;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Nodo RPC Solana deterministico locale con:
 * - Verifica obbligatoria firma Ed25519 su ogni transazione (RNF-04)
 * - Derivazione PDA deterministica e ispezionabilità pubblica (RNF-06)
 * - Persistenza JSON trasparente su disco (nessuna PII in chiaro, RNF-05)
 * - Tracciamento latenza in ms per verifica RNF-01 (< 2000 ms)
 */
public class SolanaLedgerNode {
    public static final long MAX_CONFIRMATION_LATENCY_MS = 2000L;

    private final ServizioCrittografia crypto;
    private final Path ledgerFile;
    private final AtomicLong currentSlot = new AtomicLong(1000L);
    private final Map<String, PdaRecord> devicePdas = new ConcurrentHashMap<>();
    private final Map<String, Map<String, Object>> actorRecords = new ConcurrentHashMap<>();
    private final List<SolanaTransaction> transactions = Collections.synchronizedList(new ArrayList<>());

    public SolanaLedgerNode(ServizioCrittografia crypto, Path ledgerFile) {
        this.crypto = crypto;
        this.ledgerFile = ledgerFile;
        loadFromDisk();
    }

    public synchronized SolanaTransaction submitSignedTransaction(
            String programId,
            String instruction,
            String pdaAddress,
            byte[] canonicalPayload,
            String signatureBase58,
            PublicKey signerPublicKey) {
        long startNs = System.nanoTime();
        if (signerPublicKey == null || signatureBase58 == null || signatureBase58.isBlank()) {
            throw new SecurityException("Transazione rifiutata: firma crittografica Ed25519 mancante (RNF-04)");
        }
        if (!crypto.verificaFirma(canonicalPayload, signatureBase58, signerPublicKey)) {
            throw new SecurityException("Transazione rifiutata: firma Ed25519 non valida (RNF-04)");
        }
        long slot = currentSlot.incrementAndGet();
        long now = System.currentTimeMillis();
        long latencyMs = Math.max(0L, (System.nanoTime() - startNs) / 1_000_000L);
        String digest = crypto.calcolaHashSHA256(canonicalPayload);
        String signerBase58 = crypto.estraiPublicKeyBase58(signerPublicKey);

        SolanaTransaction tx = new SolanaTransaction(
                signatureBase58,
                programId,
                instruction,
                pdaAddress,
                signerBase58,
                digest,
                slot,
                now,
                latencyMs,
                "CONFIRMED"
        );
        transactions.add(tx);
        persistToDisk();
        return tx;
    }

    /**
     * Helper usato dagli Smart Contract: firma ed invia la transazione verificandola sul nodo.
     */
    public SolanaTransaction signAndSubmit(
            String programId,
            String instruction,
            String pdaAddress,
            byte[] canonicalPayload,
            PrivateKey signerPrivateKey,
            PublicKey signerPublicKey) {
        if (signerPrivateKey == null || signerPublicKey == null) {
            throw new SecurityException("Chiavi Ed25519 obbligatorie per invocare lo Smart Contract (RNF-04)");
        }
        String signature = crypto.firmaTransazione(canonicalPayload, signerPrivateKey);
        return submitSignedTransaction(programId, instruction, pdaAddress, canonicalPayload, signature, signerPublicKey);
    }

    public synchronized void putDevicePda(PdaRecord record) {
        devicePdas.put(record.getPdaAddress(), record);
        persistToDisk();
    }

    public PdaRecord getDevicePda(String pdaAddress) {
        return devicePdas.get(pdaAddress);
    }

    public synchronized void putActorRecord(String pubkeyBase58, String pdaAddress, RuoloAttore ruolo, String authorityPubkey, String txSig) {
        Map<String, Object> rec = new LinkedHashMap<>();
        rec.put("pdaAddress", pdaAddress);
        rec.put("actorPubkey", pubkeyBase58);
        rec.put("role", ruolo.name());
        rec.put("active", true);
        rec.put("authorityPubkey", authorityPubkey);
        rec.put("updatedAt", System.currentTimeMillis());
        rec.put("lastTxSignature", txSig);
        actorRecords.put(pubkeyBase58, rec);
        persistToDisk();
    }

    public Map<String, Object> getActorRecord(String pubkeyBase58) {
        return actorRecords.get(pubkeyBase58);
    }

    public List<PdaRecord> listDevicePdas() {
        return new ArrayList<>(devicePdas.values());
    }

    public List<Map<String, Object>> listActorRecords() {
        return new ArrayList<>(actorRecords.values());
    }

    public List<SolanaTransaction> listTransactions() {
        synchronized (transactions) {
            return new ArrayList<>(transactions);
        }
    }

    public long getCurrentSlot() {
        return currentSlot.get();
    }

    public Path getLedgerFile() {
        return ledgerFile;
    }

    public synchronized Map<String, Object> getExplorerSnapshot() {
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("network", "Solana Localnet Deterministico (Ed25519 + PDA SHA-256)");
        snap.put("currentSlot", currentSlot.get());
        snap.put("totalTransactions", transactions.size());
        snap.put("totalDevicePdas", devicePdas.size());
        snap.put("totalActorRecords", actorRecords.size());

        List<Map<String, Object>> pdas = new ArrayList<>();
        for (PdaRecord r : devicePdas.values()) {
            pdas.add(r.toMap());
        }
        snap.put("devicePdas", pdas);
        snap.put("actorRecords", new ArrayList<>(actorRecords.values()));

        List<Map<String, Object>> txList = new ArrayList<>();
        synchronized (transactions) {
            for (int i = transactions.size() - 1; i >= 0; i--) {
                txList.add(transactions.get(i).toMap());
            }
        }
        snap.put("transactions", txList);
        return snap;
    }

    private synchronized void persistToDisk() {
        if (ledgerFile == null) return;
        try {
            if (ledgerFile.getParent() != null) {
                Files.createDirectories(ledgerFile.getParent());
            }
            Files.writeString(ledgerFile, JsonUtil.prettyPrint(getExplorerSnapshot()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Impossibile persistere il ledger Solana su " + ledgerFile, e);
        }
    }

    @SuppressWarnings("unchecked")
    private synchronized void loadFromDisk() {
        if (ledgerFile == null || !Files.exists(ledgerFile)) return;
        try {
            String raw = Files.readString(ledgerFile, StandardCharsets.UTF_8);
            Map<String, Object> root = JsonUtil.parseObject(raw);
            Object slotObj = root.get("currentSlot");
            if (slotObj instanceof Number n) {
                currentSlot.set(n.longValue());
            }
            Object pdasObj = root.get("devicePdas");
            if (pdasObj instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m) {
                        PdaRecord rec = PdaRecord.fromMap((Map<String, Object>) m);
                        if (rec.getPdaAddress() != null) {
                            devicePdas.put(rec.getPdaAddress(), rec);
                        }
                    }
                }
            }
            Object actorsObj = root.get("actorRecords");
            if (actorsObj instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m) {
                        Map<String, Object> map = (Map<String, Object>) m;
                        Object pk = map.get("actorPubkey");
                        if (pk instanceof String s) {
                            actorRecords.put(s, map);
                        }
                    }
                }
            }
            Object txObj = root.get("transactions");
            if (txObj instanceof List<?> list) {
                for (int i = list.size() - 1; i >= 0; i--) {
                    Object item = list.get(i);
                    if (item instanceof Map<?, ?> m) {
                        transactions.add(SolanaTransaction.fromMap((Map<String, Object>) m));
                    }
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Errore lettura ledger Solana da " + ledgerFile, e);
        }
    }
}
