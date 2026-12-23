package it.poliba.twogood2bewasted.storage;

import it.poliba.twogood2bewasted.model.DigitalProductPassport;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Repository PostgreSQL/JSONB persistente su disco (RF-03, RF-04, CU-05, CU-15).
 * In produzione può essere collegato a PostgreSQL 16 tramite db/schema.sql.
 */
public class RepositoryPostgreSQL {
    private final Path baseDir;
    private final Map<UUID, DigitalProductPassport> dppMap = new ConcurrentHashMap<>();
    private final List<DigitalProductPassport> listaDPP = new ArrayList<>();

    public RepositoryPostgreSQL(Path baseDir) {
        this.baseDir = baseDir;
        loadFromDisk();
    }

    public synchronized boolean salvaDPP(DigitalProductPassport dpp) {
        if (dpp == null || dpp.getUuid() == null || !dpp.validaQRcode()) {
            return false;
        }
        dpp.setUpdatedAt(System.currentTimeMillis());
        boolean exists = dppMap.containsKey(dpp.getUuid());
        dppMap.put(dpp.getUuid(), dpp);
        if (!exists) {
            listaDPP.add(dpp);
        } else {
            for (int i = 0; i < listaDPP.size(); i++) {
                if (listaDPP.get(i).getUuid().equals(dpp.getUuid())) {
                    listaDPP.set(i, dpp);
                    break;
                }
            }
        }
        persistToDisk();
        return true;
    }

    public Float recuperaIndice(UUID uuid) {
        DigitalProductPassport dpp = dppMap.get(uuid);
        return dpp != null ? dpp.estraiIndice() : null;
    }

    public DigitalProductPassport recuperaDPP(UUID uuid) {
        return dppMap.get(uuid);
    }

    public synchronized List<DigitalProductPassport> listaTuttiDPP() {
        return new ArrayList<>(listaDPP);
    }

    public List<Map<String, Object>> getExplorerSnapshot() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (DigitalProductPassport d : listaTuttiDPP()) {
            out.add(d.toMap());
        }
        return out;
    }

    private synchronized void persistToDisk() {
        if (baseDir == null) return;
        try {
            Files.createDirectories(baseDir);
            List<Map<String, Object>> rows = getExplorerSnapshot();
            Map<String, Object> table = new LinkedHashMap<>();
            table.put("table", "dpp_passports");
            table.put("engine", "PostgreSQL 16 JSONB (storage locale)");
            table.put("count", rows.size());
            table.put("rows", rows);
            Files.writeString(baseDir.resolve("dpp_passports.json"), JsonUtil.prettyPrint(table), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Errore salvataggio DPP PostgreSQL JSONB", e);
        }
    }

    @SuppressWarnings("unchecked")
    private synchronized void loadFromDisk() {
        if (baseDir == null) return;
        Path file = baseDir.resolve("dpp_passports.json");
        if (!Files.exists(file)) return;
        try {
            Map<String, Object> table = JsonUtil.parseObject(Files.readString(file, StandardCharsets.UTF_8));
            Object rows = table.get("rows");
            if (rows instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m) {
                        DigitalProductPassport d = DigitalProductPassport.fromMap((Map<String, Object>) m);
                        if (d.getUuid() != null) {
                            dppMap.put(d.getUuid(), d);
                            listaDPP.add(d);
                        }
                    }
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Errore lettura DPP PostgreSQL JSONB", e);
        }
    }
}
