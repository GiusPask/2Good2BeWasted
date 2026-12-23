package it.poliba.twogood2bewasted.blockchain;

import it.poliba.twogood2bewasted.crypto.ServizioCrittografia;
import it.poliba.twogood2bewasted.model.Attore;
import it.poliba.twogood2bewasted.model.enums.RuoloAttore;

import java.nio.charset.StandardCharsets;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.Map;

/**
 * Smart Contract Registration su Solana (RF-16, CU-01, CU-02, CU-03).
 * Gestisce l'identità crittografica e i ruoli RBAC degli attori.
 */
public class SmartContractRegistration {
    public static final String PROGRAM_ID = "2G2BWReg11111111111111111111111111111111111";

    private final String programId = PROGRAM_ID;
    private final SolanaLedgerNode ledger;
    private final ServizioCrittografia crypto;

    public SmartContractRegistration(SolanaLedgerNode ledger, ServizioCrittografia crypto) {
        this.ledger = ledger;
        this.crypto = crypto;
    }

    public String getProgramId() {
        return programId;
    }

    public String registraIdentita(Attore attore) {
        if (attore == null || attore.getPublicKeySolana() == null || attore.getPublicKeySolana().isBlank()) {
            throw new IllegalArgumentException("Attore e chiave pubblica Solana sono obbligatori");
        }
        String pda = crypto.derivaPDA(programId, "actor", attore.getPublicKeySolana());
        String txSig = "SIM_" + crypto.calcolaHashSHA256(programId + ":" + attore.getPublicKeySolana()).substring(0, 32);
        ledger.putActorRecord(attore.getPublicKeySolana(), pda, attore.getRuolo(), attore.getPublicKeySolana(), txSig);
        return txSig;
    }

    public String registraIdentita(Attore attore, PrivateKey signerPrivateKey, PublicKey signerPublicKey) {
        if (attore == null || attore.getPublicKeySolana() == null || attore.getPublicKeySolana().isBlank()) {
            throw new IllegalArgumentException("Attore e chiave pubblica Solana sono obbligatori");
        }
        String pda = crypto.derivaPDA(programId, "actor", attore.getPublicKeySolana());
        byte[] payload = ("REGISTER_ACTOR|" + attore.getPublicKeySolana() + "|" + attore.getRuolo().name())
                .getBytes(StandardCharsets.UTF_8);
        SolanaTransaction tx = ledger.signAndSubmit(programId, "register_actor", pda, payload, signerPrivateKey, signerPublicKey);
        ledger.putActorRecord(attore.getPublicKeySolana(), pda, attore.getRuolo(), tx.getSignerPubkeyBase58(), tx.getSignature());
        return tx.getSignature();
    }

    public String aggiornaRuolo(
            String targetPubkeyBase58,
            RuoloAttore nuovoRuolo,
            PrivateKey adminPrivateKey,
            PublicKey adminPublicKey) {
        Map<String, Object> existing = ledger.getActorRecord(targetPubkeyBase58);
        if (existing == null) {
            throw new IllegalArgumentException("Attore non registrato on-chain: " + targetPubkeyBase58);
        }
        String adminBase58 = crypto.estraiPublicKeyBase58(adminPublicKey);
        if (!verificaRuoloOnChain(adminBase58, RuoloAttore.AMMINISTRATORE)) {
            throw new SecurityException("Solo un AMMINISTRATORE autorizzato on-chain può aggiornare i ruoli (CU-03)");
        }
        String pda = crypto.derivaPDA(programId, "actor", targetPubkeyBase58);
        byte[] payload = ("UPDATE_ROLE|" + targetPubkeyBase58 + "|" + nuovoRuolo.name())
                .getBytes(StandardCharsets.UTF_8);
        SolanaTransaction tx = ledger.signAndSubmit(programId, "update_actor_role", pda, payload, adminPrivateKey, adminPublicKey);
        ledger.putActorRecord(targetPubkeyBase58, pda, nuovoRuolo, adminBase58, tx.getSignature());
        return tx.getSignature();
    }

    public boolean verificaRuolo(String publicKey, String password) {
        return publicKey != null && !publicKey.isBlank()
                && password != null && !password.isBlank()
                && ledger.getActorRecord(publicKey) != null;
    }

    public boolean verificaRuoloOnChain(String publicKeyBase58, RuoloAttore ruoloAtteso) {
        Map<String, Object> rec = ledger.getActorRecord(publicKeyBase58);
        if (rec == null || !Boolean.TRUE.equals(rec.get("active"))) {
            return false;
        }
        return ruoloAtteso == null || ruoloAtteso.name().equals(rec.get("role"));
    }

    public RuoloAttore getRuoloOnChain(String publicKeyBase58) {
        Map<String, Object> rec = ledger.getActorRecord(publicKeyBase58);
        if (rec == null) return null;
        return RuoloAttore.valueOf((String) rec.get("role"));
    }

    public Map<String, Object> getIdentitaOnChain(String publicKeyBase58) {
        return ledger.getActorRecord(publicKeyBase58);
    }
}
