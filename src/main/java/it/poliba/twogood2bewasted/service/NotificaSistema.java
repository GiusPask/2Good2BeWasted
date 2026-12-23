package it.poliba.twogood2bewasted.service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Notifica applicativa indirizzata a un ruolo o utente specifico (es. alert admin per RNF-02 o esito negativo Loop A/B).
 */
public record NotificaSistema(
        UUID id,
        String destinatario,
        String livello,
        String titolo,
        String messaggio,
        UUID codiceUnivocoDispositivo,
        long timestamp
) {
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id.toString());
        m.put("destinatario", destinatario);
        m.put("livello", livello);
        m.put("titolo", titolo);
        m.put("messaggio", messaggio);
        m.put("codiceUnivocoDispositivo", codiceUnivocoDispositivo != null ? codiceUnivocoDispositivo.toString() : null);
        m.put("timestamp", timestamp);
        return m;
    }
}
