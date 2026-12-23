package it.poliba.twogood2bewasted.model;

import it.poliba.twogood2bewasted.blockchain.SmartContractRegistration;
import it.poliba.twogood2bewasted.model.enums.RuoloAttore;

import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.UUID;

/**
 * Attore Amministratore (ACT-03): gestisce ruoli e permessi on-chain (CU-03).
 */
public class Amministratore extends Attore {

    public Amministratore(UUID idAttore, String username, String email, String publicKeySolana, String passwordHash) {
        super(idAttore, username, email, RuoloAttore.AMMINISTRATORE, publicKeySolana, passwordHash);
    }

    public void aggiornaRuoloOnChain(RuoloAttore nuovoRuolo) {
        if (nuovoRuolo == null) {
            throw new IllegalArgumentException("Il nuovo ruolo non può essere null");
        }
        setRuolo(nuovoRuolo);
    }

    public String aggiornaRuoloOnChain(
            Attore target,
            RuoloAttore nuovoRuolo,
            PrivateKey adminPrivateKey,
            PublicKey adminPublicKey,
            SmartContractRegistration scRegistration) {
        if (target == null || nuovoRuolo == null) {
            throw new IllegalArgumentException("Attore target e nuovo ruolo obbligatori");
        }
        String txSig = scRegistration.aggiornaRuolo(target.getPublicKeySolana(), nuovoRuolo, adminPrivateKey, adminPublicKey);
        target.setRuolo(nuovoRuolo);
        return txSig;
    }

    public RuoloAttore assegnaRuolo() {
        return getRuolo();
    }

    public RuoloAttore assegnaRuolo(Attore target, RuoloAttore ruolo) {
        target.setRuolo(ruolo);
        return ruolo;
    }
}
