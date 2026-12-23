package it.poliba.twogood2bewasted.model;

import it.poliba.twogood2bewasted.blockchain.SmartContractRegistration;
import it.poliba.twogood2bewasted.crypto.ServizioCrittografia;
import it.poliba.twogood2bewasted.model.enums.RuoloAttore;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Classe base per tutti gli attori umani del sistema (ACT-01..ACT-05).
 * Implementa autenticazione e controllo accessi RBAC (RF-01, RF-16, CU-01..CU-03).
 */
public class Attore {
    private static final Map<RuoloAttore, Set<String>> RBAC_MATRIX = new EnumMap<>(RuoloAttore.class);

    static {
        RBAC_MATRIX.put(RuoloAttore.UTENTE, Set.of(
                "CONFERISCI_DISPOSITIVO",
                "REGISTRA_SPEDIZIONE",
                "VISUALIZZA_ESITO"
        ));
        RBAC_MATRIX.put(RuoloAttore.OPERATORE, Set.of(
                "RICEVI_DISPOSITIVO",
                "GESTISCI_WIPING",
                "ESEGUI_CV",
                "CALCOLA_INDICE",
                "ACCEDI_DB",
                "VISUALIZZA_ESITO"
        ));
        RBAC_MATRIX.put(RuoloAttore.AMMINISTRATORE, Set.of(
                "GESTISCI_RUOLI",
                "RICEVI_DISPOSITIVO",
                "GESTISCI_WIPING",
                "ESEGUI_CV",
                "CALCOLA_INDICE",
                "ACCEDI_DB",
                "VISUALIZZA_ESITO",
                "VISUALIZZA_NOTIFICHE"
        ));
        RBAC_MATRIX.put(RuoloAttore.RICONDIZIONATORE_LOOP_A, Set.of(
                "REGISTRA_RICONDIZIONAMENTO",
                "VISUALIZZA_ESITO"
        ));
        RBAC_MATRIX.put(RuoloAttore.RICICLATORE_LOOP_B, Set.of(
                "REGISTRA_RICICLO",
                "VISUALIZZA_ESITO"
        ));
    }

    private UUID idAttore;
    private String username;
    private String email;
    private RuoloAttore ruolo;
    private String publicKeySolana;
    private String password; // salvata come hash PBKDF2-HMAC-SHA256
    private String publicKeyX509Base64;
    private long timestampCreazione;

    public Attore(UUID idAttore, String username, String email, RuoloAttore ruolo, String publicKeySolana, String passwordHash) {
        this.idAttore = idAttore != null ? idAttore : UUID.randomUUID();
        this.username = username;
        this.email = email;
        this.ruolo = ruolo;
        this.publicKeySolana = publicKeySolana;
        this.password = passwordHash;
        this.timestampCreazione = System.currentTimeMillis();
    }

    public boolean autentica() {
        return idAttore != null
                && username != null && !username.isBlank()
                && publicKeySolana != null && !publicKeySolana.isBlank()
                && password != null && !password.isBlank();
    }

    public boolean autentica(String rawPassword, ServizioCrittografia crypto, SmartContractRegistration scRegistration) {
        if (rawPassword == null || crypto == null) {
            return false;
        }
        boolean pwdOk = crypto.verificaPassword(rawPassword, this.password);
        if (!pwdOk) {
            return false;
        }
        if (scRegistration == null) {
            return true;
        }
        return scRegistration.verificaRuoloOnChain(this.publicKeySolana, this.ruolo);
    }

    public boolean verificaPermessi(String permessoRichiesto) {
        if (ruolo == null || permessoRichiesto == null) {
            return false;
        }
        return RBAC_MATRIX.getOrDefault(ruolo, Set.of()).contains(permessoRichiesto);
    }

    public UUID getIdAttore() { return idAttore; }
    public String getUsername() { return username; }
    public String getEmail() { return email; }
    public RuoloAttore getRuolo() { return ruolo; }
    public void setRuolo(RuoloAttore ruolo) { this.ruolo = ruolo; }
    public String getPublicKeySolana() { return publicKeySolana; }
    public void setPublicKeySolana(String publicKeySolana) { this.publicKeySolana = publicKeySolana; }
    public String getPassword() { return password; }
    public void setPassword(String passwordHash) { this.password = passwordHash; }
    public String getPublicKeyX509Base64() { return publicKeyX509Base64; }
    public void setPublicKeyX509Base64(String publicKeyX509Base64) { this.publicKeyX509Base64 = publicKeyX509Base64; }
    public long getTimestampCreazione() { return timestampCreazione; }
    public void setTimestampCreazione(long timestampCreazione) { this.timestampCreazione = timestampCreazione; }
}
