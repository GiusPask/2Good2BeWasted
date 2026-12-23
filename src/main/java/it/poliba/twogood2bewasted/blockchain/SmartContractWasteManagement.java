package it.poliba.twogood2bewasted.blockchain;

import it.poliba.twogood2bewasted.crypto.ServizioCrittografia;
import it.poliba.twogood2bewasted.model.enums.ClasseRiparabilita;
import it.poliba.twogood2bewasted.model.enums.PercorsoSmaltimento;
import it.poliba.twogood2bewasted.model.enums.StatoDispositivo;

import java.nio.charset.StandardCharsets;
import java.security.PrivateKey;
import java.security.PublicKey;

/**
 * Smart Contract Waste Management su Solana (RF-17, CU-13, CU-16, CU-17, CU-18).
 * Traccia analisi CV, Indice di Riparabilità R, classe assegnata, instradamento Loop A/B e chiusura ciclo.
 */
public class SmartContractWasteManagement {
    public static final String PROGRAM_ID = "2G2BWWaste111111111111111111111111111111111";

    private final String programId = PROGRAM_ID;
    private final SolanaLedgerNode ledger;
    private final ServizioCrittografia crypto;

    public SmartContractWasteManagement(SolanaLedgerNode ledger, ServizioCrittografia crypto) {
        this.ledger = ledger;
        this.crypto = crypto;
    }

    public String getProgramId() {
        return programId;
    }

    public String derivaDevicePDA(String codiceUnivoco) {
        return crypto.derivaPDA(programId, "device", codiceUnivoco);
    }

    public String registraAnalisiEInstrada(
            String codiceUnivoco,
            String cidImmagini,
            String hashImmagini,
            float indiceR,
            ClasseRiparabilita classe,
            PercorsoSmaltimento percorso,
            String pda,
            PrivateKey signerPrivateKey,
            PublicKey signerPublicKey) {
        if (indiceR < 1.00f || indiceR > 5.00f) {
            throw new IllegalArgumentException("Indice di riparabilità fuori dal range ESPR [1.00, 5.00]: " + indiceR);
        }
        String resolvedPda = (pda == null || pda.isBlank()) ? derivaDevicePDA(codiceUnivoco) : pda;
        String serialHash = crypto.calcolaHashSHA256(codiceUnivoco);
        byte[] payload = ("ROUTE_DEVICE|" + serialHash + "|" + cidImmagini + "|" + hashImmagini + "|"
                + indiceR + "|" + classe.name() + "|" + percorso.name()).getBytes(StandardCharsets.UTF_8);

        SolanaTransaction tx = ledger.signAndSubmit(
                programId,
                "record_cv_and_route",
                resolvedPda,
                payload,
                signerPrivateKey,
                signerPublicKey
        );

        PdaRecord record = ledger.getDevicePda(resolvedPda);
        if (record == null) {
            record = new PdaRecord("2G2BW_DEV", resolvedPda, programId, serialHash);
            record.setBump(Byte.toUnsignedInt(crypto.derivaBump(programId, "device", codiceUnivoco)));
        }
        record.setIpfsImgCid(cidImmagini);
        record.setImgHashSha256(hashImmagini);
        record.setRrrRatingIndex(indiceR);
        record.setClasseAssegnata(classe);
        record.setPercorso(percorso);
        record.setLifecycleState(percorso == PercorsoSmaltimento.LOOP_A_RICONDIZIONAMENTO
                ? StatoDispositivo.INSTRADATO_LOOP_A
                : StatoDispositivo.INSTRADATO_LOOP_B);
        record.setAuthorityPubkey(tx.getSignerPubkeyBase58());
        record.setTimestamp(tx.getTimestamp());
        record.setLastTxSignature(tx.getSignature());
        ledger.putDevicePda(record);

        return tx.getSignature();
    }

    public String registraCompletamentoCiclo(
            String codiceUnivoco,
            boolean esitoPositivo,
            PercorsoSmaltimento percorso,
            PrivateKey signerPrivateKey,
            PublicKey signerPublicKey) {
        String resolvedPda = derivaDevicePDA(codiceUnivoco);
        String serialHash = crypto.calcolaHashSHA256(codiceUnivoco);
        byte[] payload = ("COMPLETE_LOOP|" + serialHash + "|" + percorso.name() + "|" + esitoPositivo)
                .getBytes(StandardCharsets.UTF_8);

        SolanaTransaction tx = ledger.signAndSubmit(
                programId,
                "complete_loop_lifecycle",
                resolvedPda,
                payload,
                signerPrivateKey,
                signerPublicKey
        );

        PdaRecord record = ledger.getDevicePda(resolvedPda);
        if (record != null) {
            if (esitoPositivo) {
                record.setLifecycleState(StatoDispositivo.COMPLETATO);
            }
            record.setAuthorityPubkey(tx.getSignerPubkeyBase58());
            record.setTimestamp(tx.getTimestamp());
            record.setLastTxSignature(tx.getSignature());
            ledger.putDevicePda(record);
        }
        return tx.getSignature();
    }

    public PdaRecord leggiStatoPDA(String codiceUnivoco) {
        return ledger.getDevicePda(derivaDevicePDA(codiceUnivoco));
    }
}
