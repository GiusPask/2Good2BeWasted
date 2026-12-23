package it.poliba.twogood2bewasted.blockchain;

import it.poliba.twogood2bewasted.crypto.ServizioCrittografia;
import it.poliba.twogood2bewasted.model.enums.StatoDispositivo;

import java.nio.charset.StandardCharsets;
import java.security.PrivateKey;
import java.security.PublicKey;

/**
 * Smart Contract Data Destruction su Solana (RF-18, CU-11, RNF-04, RNF-05).
 * Registra on-chain solo l'hash SHA-256 del certificato di sanitizzazione e il CID IPFS.
 */
public class SmartContractDataDestruction {
    public static final String PROGRAM_ID = "2G2BWData1111111111111111111111111111111111";

    private final String programId = PROGRAM_ID;
    private final SolanaLedgerNode ledger;
    private final ServizioCrittografia crypto;

    public SmartContractDataDestruction(SolanaLedgerNode ledger, ServizioCrittografia crypto) {
        this.ledger = ledger;
        this.crypto = crypto;
    }

    public String getProgramId() {
        return programId;
    }

    public String derivaDevicePDA(String codiceUnivoco) {
        return crypto.derivaPDA(SmartContractWasteManagement.PROGRAM_ID, "device", codiceUnivoco);
    }

    public String emettiCertificatoOnChain(
            String codiceUnivoco,
            String cidIPFS,
            String hashSHA256,
            String pda,
            PrivateKey signerPrivateKey,
            PublicKey signerPublicKey) {
        if (codiceUnivoco == null || cidIPFS == null || hashSHA256 == null) {
            throw new IllegalArgumentException("codiceUnivoco, cidIPFS e hashSHA256 sono obbligatori");
        }
        String resolvedPda = (pda == null || pda.isBlank()) ? derivaDevicePDA(codiceUnivoco) : pda;
        String serialHash = crypto.calcolaHashSHA256(codiceUnivoco);
        byte[] payload = ("ISSUE_CERT|" + serialHash + "|" + cidIPFS + "|" + hashSHA256)
                .getBytes(StandardCharsets.UTF_8);

        SolanaTransaction tx = ledger.signAndSubmit(
                programId,
                "issue_sanitization_certificate",
                resolvedPda,
                payload,
                signerPrivateKey,
                signerPublicKey
        );

        PdaRecord record = ledger.getDevicePda(resolvedPda);
        if (record == null) {
            record = new PdaRecord("2G2BW_DEV", resolvedPda, programId, serialHash);
            record.setBump(Byte.toUnsignedInt(crypto.derivaBump(SmartContractWasteManagement.PROGRAM_ID, "device", codiceUnivoco)));
        }
        record.setIpfsCertCid(cidIPFS);
        record.setCertHashSha256(hashSHA256);
        record.setWipingStatus("SANITIZZATO_NIST_SP_800_88");
        record.setLifecycleState(StatoDispositivo.SANITIZZATO);
        record.setAuthorityPubkey(tx.getSignerPubkeyBase58());
        record.setTimestamp(tx.getTimestamp());
        record.setLastTxSignature(tx.getSignature());
        ledger.putDevicePda(record);

        return tx.getSignature();
    }

    public String emettiCertificatoConFirma(
            String codiceUnivoco,
            String cidIPFS,
            String hashSHA256,
            String signatureBase58,
            PublicKey signerPublicKey) {
        String resolvedPda = derivaDevicePDA(codiceUnivoco);
        String serialHash = crypto.calcolaHashSHA256(codiceUnivoco);
        byte[] payload = ("ISSUE_CERT|" + serialHash + "|" + cidIPFS + "|" + hashSHA256)
                .getBytes(StandardCharsets.UTF_8);
        SolanaTransaction tx = ledger.submitSignedTransaction(
                programId, "issue_sanitization_certificate", resolvedPda, payload, signatureBase58, signerPublicKey);
        return tx.getSignature();
    }

    public PdaRecord leggiCertificatoPDA(String codiceUnivoco) {
        return ledger.getDevicePda(derivaDevicePDA(codiceUnivoco));
    }
}
