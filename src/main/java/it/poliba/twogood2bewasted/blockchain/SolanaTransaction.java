package it.poliba.twogood2bewasted.blockchain;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Rappresenta una transazione firmata Ed25519 confermata sul ledger Solana locale.
 */
public class SolanaTransaction {
    private String signature;
    private String programId;
    private String instruction;
    private String pdaAddress;
    private String signerPubkeyBase58;   // chiave pubblica del firmatario in formato Base58 più sicura e leggibile.
    private String payloadDigestSha256;
    private long slot;
    private long timestamp;
    private long latencyMs;
    private String status;

    public SolanaTransaction() {}

    public SolanaTransaction(
            String signature,
            String programId,
            String instruction,
            String pdaAddress,
            String signerPubkeyBase58,
            String payloadDigestSha256,
            long slot,
            long timestamp,
            long latencyMs,
            String status) {
        this.signature = signature;
        this.programId = programId;
        this.instruction = instruction;
        this.pdaAddress = pdaAddress;
        this.signerPubkeyBase58 = signerPubkeyBase58;
        this.payloadDigestSha256 = payloadDigestSha256;
        this.slot = slot;
        this.timestamp = timestamp;
        this.latencyMs = latencyMs;
        this.status = status;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("signature", signature);
        m.put("programId", programId);
        m.put("instruction", instruction);
        m.put("pdaAddress", pdaAddress);
        m.put("signerPubkey", signerPubkeyBase58);
        m.put("payloadDigestSha256", payloadDigestSha256);
        m.put("slot", slot);
        m.put("timestamp", timestamp);
        m.put("latencyMs", latencyMs);
        m.put("status", status);
        return m;
    }

    public static SolanaTransaction fromMap(Map<String, Object> m) {
        return new SolanaTransaction(
                (String) m.get("signature"),
                (String) m.get("programId"),
                (String) m.get("instruction"),
                (String) m.get("pdaAddress"),
                (String) m.get("signerPubkey"),
                (String) m.get("payloadDigestSha256"),
                ((Number) m.getOrDefault("slot", 0)).longValue(),
                ((Number) m.getOrDefault("timestamp", 0)).longValue(),
                ((Number) m.getOrDefault("latencyMs", 0)).longValue(),
                (String) m.getOrDefault("status", "CONFIRMED")
        );
    }

    public String getSignature() { return signature; }
    public String getProgramId() { return programId; }
    public String getInstruction() { return instruction; }
    public String getPdaAddress() { return pdaAddress; }
    public String getSignerPubkeyBase58() { return signerPubkeyBase58; }
    public String getPayloadDigestSha256() { return payloadDigestSha256; }
    public long getSlot() { return slot; }
    public long getTimestamp() { return timestamp; }
    public long getLatencyMs() { return latencyMs; }
    public String getStatus() { return status; }
}
