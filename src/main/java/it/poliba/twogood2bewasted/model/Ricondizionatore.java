package it.poliba.twogood2bewasted.model;

import it.poliba.twogood2bewasted.blockchain.SmartContractWasteManagement;
import it.poliba.twogood2bewasted.model.enums.PercorsoSmaltimento;
import it.poliba.twogood2bewasted.model.enums.RuoloAttore;
import it.poliba.twogood2bewasted.model.enums.StatoDispositivo;

import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.UUID;

/**
 * Attore Ricondizionatore Loop A (ACT-04, CU-17).
 */
public class Ricondizionatore extends Attore {

    public Ricondizionatore(UUID idAttore, String username, String email, String publicKeySolana, String passwordHash) {
        super(idAttore, username, email, RuoloAttore.RICONDIZIONATORE_LOOP_A, publicKeySolana, passwordHash);
    }

    public void registraRicondizionamento() {
        // Firma base da diagramma delle classi; delega principale nell'overload parametrizzato.
    }

    public String registraRicondizionamento(
            DispositivoAndroid dispositivo,
            boolean esitoPositivo,
            String note,
            PrivateKey privateKey,
            PublicKey publicKey,
            SmartContractWasteManagement scWaste) {
        if (dispositivo.getStato() != StatoDispositivo.INSTRADATO_LOOP_A) {
            throw new IllegalStateException("Il dispositivo deve trovarsi in stato INSTRADATO_LOOP_A (attuale: " + dispositivo.getStato() + ")");
        }
        String txSig = scWaste.registraCompletamentoCiclo(
                dispositivo.getCodiceUnivoco().toString(),
                esitoPositivo,
                PercorsoSmaltimento.LOOP_A_RICONDIZIONAMENTO,
                privateKey,
                publicKey
        );
        if (esitoPositivo) {
            dispositivo.aggiornaStato(StatoDispositivo.COMPLETATO);
            dispositivo.setNoteEsito(note != null && !note.isBlank() ? note : "Componenti sostituite e testate con esito positivo (Loop A).");
            dispositivo.aggiungiEventoTimeline("Ricondizionamento Loop A completato con successo. Tx: " + txSig);
        } else {
            dispositivo.setNoteEsito("ESITO NEGATIVO Loop A: " + (note != null ? note : "anomalia hardware riscontrata"));
            dispositivo.aggiungiEventoTimeline("Esito NEGATIVO Ricondizionamento Loop A — segnalato ad Amministratore.");
        }
        return txSig;
    }
}
