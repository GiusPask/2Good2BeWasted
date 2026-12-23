package it.poliba.twogood2bewasted.blockchain;

import it.poliba.twogood2bewasted.model.enums.ClasseRiparabilita;
import it.poliba.twogood2bewasted.model.enums.PercorsoSmaltimento;
import it.poliba.twogood2bewasted.model.enums.StatoDispositivo;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Struttura dati on-chain associata al PDA di un dispositivo (riferimento FP-08: layout compatto 82 byte base).
 * NON contiene mai dati personali in chiaro (RNF-05 / Art. 17 GDPR).
 */
public class PdaRecord {
    public static final int BASE_ON_CHAIN_BYTES = 82;

    private String discriminator;
    private String pdaAddress;
    private String programId;
    private String deviceSerialHash;
    private StatoDispositivo lifecycleState;
    private float rrrRatingIndex;
    private String wipingStatus;
    private String ipfsCertCid;
    private String certHashSha256;
    private String ipfsImgCid;
    private String imgHashSha256;
    private ClasseRiparabilita classeAssegnata;
    private PercorsoSmaltimento percorso;
    private String authorityPubkey;
    private int bump;
    private long timestamp;
    private String lastTxSignature;

    public PdaRecord() {}

    public PdaRecord(String discriminator, String pdaAddress, String programId, String deviceSerialHash) {
        this.discriminator = discriminator;
        this.pdaAddress = pdaAddress;
        this.programId = programId;
        this.deviceSerialHash = deviceSerialHash;
        this.lifecycleState = StatoDispositivo.REGISTRATO;
        this.wipingStatus = "NON_ESEGUITO";
        this.timestamp = System.currentTimeMillis();
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("discriminator", discriminator);
        m.put("pdaAddress", pdaAddress);
        m.put("programId", programId);
        m.put("baseSizeBytes", BASE_ON_CHAIN_BYTES);
        m.put("deviceSerialHash", deviceSerialHash);
        m.put("lifecycleState", lifecycleState != null ? lifecycleState.name() : null);
        m.put("rrrRatingIndex", rrrRatingIndex);
        m.put("wipingStatus", wipingStatus);
        m.put("ipfsCertCid", ipfsCertCid);
        m.put("certHashSha256", certHashSha256);
        m.put("ipfsImgCid", ipfsImgCid);
        m.put("imgHashSha256", imgHashSha256);
        m.put("classeAssegnata", classeAssegnata != null ? classeAssegnata.name() : null);
        m.put("percorso", percorso != null ? percorso.name() : null);
        m.put("authorityPubkey", authorityPubkey);
        m.put("bump", bump);
        m.put("timestamp", timestamp);
        m.put("lastTxSignature", lastTxSignature);
        return m;
    }

    public static PdaRecord fromMap(Map<String, Object> m) {
        PdaRecord r = new PdaRecord();
        r.discriminator = (String) m.get("discriminator");
        r.pdaAddress = (String) m.get("pdaAddress");
        r.programId = (String) m.get("programId");
        r.deviceSerialHash = (String) m.get("deviceSerialHash");
        String ls = (String) m.get("lifecycleState");
        if (ls != null) r.lifecycleState = StatoDispositivo.valueOf(ls);
        Object rrr = m.get("rrrRatingIndex");
        if (rrr instanceof Number n) r.rrrRatingIndex = n.floatValue();
        r.wipingStatus = (String) m.get("wipingStatus");
        r.ipfsCertCid = (String) m.get("ipfsCertCid");
        r.certHashSha256 = (String) m.get("certHashSha256");
        r.ipfsImgCid = (String) m.get("ipfsImgCid");
        r.imgHashSha256 = (String) m.get("imgHashSha256");
        String cl = (String) m.get("classeAssegnata");
        if (cl != null) r.classeAssegnata = ClasseRiparabilita.valueOf(cl);
        String p = (String) m.get("percorso");
        if (p != null) r.percorso = PercorsoSmaltimento.valueOf(p);
        r.authorityPubkey = (String) m.get("authorityPubkey");
        Object b = m.get("bump");
        if (b instanceof Number n) r.bump = n.intValue();
        Object t = m.get("timestamp");
        if (t instanceof Number n) r.timestamp = n.longValue();
        r.lastTxSignature = (String) m.get("lastTxSignature");
        return r;
    }

    public String getDiscriminator() { return discriminator; }
    public String getPdaAddress() { return pdaAddress; }
    public String getProgramId() { return programId; }
    public String getDeviceSerialHash() { return deviceSerialHash; }
    public StatoDispositivo getLifecycleState() { return lifecycleState; }
    public void setLifecycleState(StatoDispositivo lifecycleState) { this.lifecycleState = lifecycleState; }
    public float getRrrRatingIndex() { return rrrRatingIndex; }
    public void setRrrRatingIndex(float rrrRatingIndex) { this.rrrRatingIndex = rrrRatingIndex; }
    public String getWipingStatus() { return wipingStatus; }
    public void setWipingStatus(String wipingStatus) { this.wipingStatus = wipingStatus; }
    public String getIpfsCertCid() { return ipfsCertCid; }
    public void setIpfsCertCid(String ipfsCertCid) { this.ipfsCertCid = ipfsCertCid; }
    public String getCertHashSha256() { return certHashSha256; }
    public void setCertHashSha256(String certHashSha256) { this.certHashSha256 = certHashSha256; }
    public String getIpfsImgCid() { return ipfsImgCid; }
    public void setIpfsImgCid(String ipfsImgCid) { this.ipfsImgCid = ipfsImgCid; }
    public String getImgHashSha256() { return imgHashSha256; }
    public void setImgHashSha256(String imgHashSha256) { this.imgHashSha256 = imgHashSha256; }
    public ClasseRiparabilita getClasseAssegnata() { return classeAssegnata; }
    public void setClasseAssegnata(ClasseRiparabilita classeAssegnata) { this.classeAssegnata = classeAssegnata; }
    public PercorsoSmaltimento getPercorso() { return percorso; }
    public void setPercorso(PercorsoSmaltimento percorso) { this.percorso = percorso; }
    public String getAuthorityPubkey() { return authorityPubkey; }
    public void setAuthorityPubkey(String authorityPubkey) { this.authorityPubkey = authorityPubkey; }
    public int getBump() { return bump; }
    public void setBump(int bump) { this.bump = bump; }
    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    public String getLastTxSignature() { return lastTxSignature; }
    public void setLastTxSignature(String lastTxSignature) { this.lastTxSignature = lastTxSignature; }
}
