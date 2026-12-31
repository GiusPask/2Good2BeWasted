package it.poliba.twogood2bewasted.crypto;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Infrastruttura crittografica del sistema:
 * - SHA-256 per impronte digitali e confronto byte-by-byte (RF-15, RF-19, CU-20)
 * - Ed25519 nativo JDK 17 per firme transazioni Solana (RNF-04)
 * - Derivazione deterministica PDA (RNF-06)
 * - PBKDF2-HMAC-SHA256 per hashing password con salt (RF-01)
 */
public class ServizioCrittografia {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int PBKDF2_ITERATIONS = 10_000;
    private static final int KEY_LENGTH_BITS = 256;

    private final String algoritmo = "SHA-256";

    public String getAlgoritmo() {
        return algoritmo;
    }

    public String calcolaHashSHA256(byte[] dati) {
        if (dati == null) {
            throw new IllegalArgumentException("I dati per il calcolo dell'hash non possono essere null");
        }
        try {
            MessageDigest md = MessageDigest.getInstance(algoritmo);
            byte[] digest = md.digest(dati);
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("Errore calcolo hash SHA-256", e);
        }
    }

    public String calcolaHashSHA256(String testoUtf8) {
        return calcolaHashSHA256(testoUtf8.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Confronto byte-by-byte constant-time tra hash locale e hash on-chain (CU-20, RF-19).
     * Restituisce false se differisce anche un singolo bit.
     */
    public boolean verificaIntegritaByteByByte(String hashLocale, String hashOnChain) {
        if (hashLocale == null || hashOnChain == null) {
            return false;
        }
        String h1 = hashLocale.trim().toLowerCase();
        String h2 = hashOnChain.trim().toLowerCase();
        if (h1.length() != 64 || h2.length() != 64) {
            return false;
        }
        try {
            byte[] b1 = HexFormat.of().parseHex(h1);
            byte[] b2 = HexFormat.of().parseHex(h2);
            return b1.length == 32 && b2.length == 32 && MessageDigest.isEqual(b1, b2);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public KeyPair generaKeypairSolana() {
        try {
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("Ed25519");
            return kpg.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException("Supporto Ed25519 non disponibile nel JDK", e);
        }
    }

    public String estraiPublicKeyBase58(PublicKey publicKey) {
        byte[] encoded = publicKey.getEncoded();
        byte[] raw = encoded.length >= 32 ? Arrays.copyOfRange(encoded, encoded.length - 32, encoded.length) : encoded;
        return Base58.encode(raw);
    }

    public String serializzaPublicKeyX509(PublicKey publicKey) {
        return Base64.getEncoder().encodeToString(publicKey.getEncoded());
    }

    public PublicKey deserializzaPublicKeyX509(String x509Base64) {
        try {
            byte[] decoded = Base64.getDecoder().decode(x509Base64);
            return KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(decoded));
        } catch (Exception e) {
            throw new IllegalArgumentException("Chiave pubblica Ed25519 non valida", e);
        }
    }

    public String serializzaPrivateKeyPkcs8(PrivateKey privateKey) {
        return Base64.getEncoder().encodeToString(privateKey.getEncoded());
    }

    public PrivateKey deserializzaPrivateKeyPkcs8(String pkcs8Base64) {
        try {
            byte[] decoded = Base64.getDecoder().decode(pkcs8Base64);
            return KeyFactory.getInstance("Ed25519").generatePrivate(new PKCS8EncodedKeySpec(decoded));
        } catch (Exception e) {
            throw new IllegalArgumentException("Chiave privata Ed25519 non valida", e);
        }
    }

    public String firmaTransazione(byte[] payload, PrivateKey privateKey) {
        if (payload == null || privateKey == null) {
            throw new IllegalArgumentException("Payload e chiave privata sono obbligatori per la firma");
        }
        try {
            Signature sig = Signature.getInstance("Ed25519");
            sig.initSign(privateKey);
            sig.update(payload);
            return Base58.encode(sig.sign());
        } catch (Exception e) {
            throw new IllegalStateException("Impossibile firmare la transazione Ed25519", e);
        }
    }

    public boolean verificaFirma(byte[] payload, String firmaBase58, PublicKey publicKey) {
        if (payload == null || firmaBase58 == null || firmaBase58.isBlank() || publicKey == null) {
            return false;
        }
        try {
            byte[] sigBytes = Base58.decode(firmaBase58);
            Signature sig = Signature.getInstance("Ed25519");
            sig.initVerify(publicKey);
            sig.update(payload);
            return sig.verify(sigBytes);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Deriva deterministicamente un Program Derived Address (PDA) a partire da programId e seeds.
     */
    public String derivaPDA(String programId, String... seeds) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update("2G2BW-PDA".getBytes(StandardCharsets.UTF_8));
            md.update((byte) 0x00);
            md.update(programId.getBytes(StandardCharsets.UTF_8));
            for (String seed : seeds) {
                md.update((byte) 0x00);
                md.update(seed.getBytes(StandardCharsets.UTF_8));
            }
            return Base58.encode(md.digest());
        } catch (Exception e) {
            throw new IllegalStateException("Errore derivazione PDA", e);
        }
    }

    public byte derivaBump(String programId, String... seeds) {
        String hex = calcolaHashSHA256(programId + ":" + String.join(":", seeds));
        return (byte) (255 - (Integer.parseInt(hex.substring(0, 2), 16) % 16));    // Bump deterministico tra 0 e 15 per evitare collisioni PDA versione demo
    }

    public String hashPassword(String rawPassword) {
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new IllegalArgumentException("La password non può essere vuota");
        }
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        byte[] derived = pbkdf2(rawPassword.toCharArray(), salt);
        return Base64.getEncoder().encodeToString(salt) + ":" + Base64.getEncoder().encodeToString(derived);
    }

    public boolean verificaPassword(String rawPassword, String storedHash) {
        if (rawPassword == null || storedHash == null || !storedHash.contains(":")) {
            return false;
        }
        try {
            String[] parts = storedHash.split(":", 2);
            byte[] salt = Base64.getDecoder().decode(parts[0]);
            byte[] expected = Base64.getDecoder().decode(parts[1]);
            byte[] actual = pbkdf2(rawPassword.toCharArray(), salt);
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception e) {
            return false;
        }
    }

    private byte[] pbkdf2(char[] password, byte[] salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password, salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("Errore hashing PBKDF2", e);
        }
    }
}
