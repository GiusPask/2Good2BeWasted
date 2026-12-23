package it.poliba.twogood2bewasted.model;

import it.poliba.twogood2bewasted.blockchain.SmartContractWasteManagement;
import it.poliba.twogood2bewasted.model.enums.PercorsoSmaltimento;
import it.poliba.twogood2bewasted.model.enums.RuoloAttore;
import it.poliba.twogood2bewasted.model.enums.StatoDispositivo;

import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.UUID;

/**
 * Attore Riciclatore Loop B (ACT-05, CU-18).
 */
public class Riciclatore extends Attore {

    public Riciclatore(UUID idAttore, String username, String email, String publicKeySolana, String passwordHash) {
        super(idAttore, username, email, RuoloAttore.RICICLATORE_LOOP_B, publicKeySolana, passwordHash);
    }

    public void registraRecuperoMateriali() {
        // Firma base da diagramma delle classi; delega principale nell'overload parametrizzato.
    }

    public String registraRecuperoMateriali(
            DispositivoAndroid dispositivo,
            boolean esitoPositivo,
            String note,
            PrivateKey privateKey,
            PublicKey publicKey,
            SmartContractWasteManagement scWaste) {
        if (dispositivo.getStato() != StatoDispositivo.INSTRADATO_LOOP_B) {
            throw new IllegalStateException("Il dispositivo deve trovarsi in stato INSTRADATO_LOOP_B (attuale: " + dispositivo.getStato() + ")");
        }
        String txSig = scWaste.registraCompletamentoCiclo(
                dispositivo.getCodiceUnivoco().toString(),
                esitoPositivo,
                PercorsoSmaltimento.LOOP_B_RICICLO_MATERIE_PRIME,
                privateKey,
                publicKey
        );
        if (esitoPositivo) {
            dispositivo.aggiornaStato(StatoDispositivo.COMPLETATO);
            dispositivo.setNoteEsito(note != null && !note.isBlank() ? note : "Materie prime critiche e metalli preziosi recuperati (Loop B).");
            dispositivo.aggiungiEventoTimeline("Recupero materie prime Loop B completato con successo. Tx: " + txSig);
        } else {
            dispositivo.setNoteEsito("ESITO NEGATIVO Loop B: " + (note != null ? note : "impossibile recuperare materiali"));
            dispositivo.aggiungiEventoTimeline("Esito NEGATIVO Recupero Materie Prime Loop B — segnalato ad Amministratore.");
        }
        return txSig;
    }
}
