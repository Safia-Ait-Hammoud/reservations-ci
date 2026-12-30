package ma.uca.code212.livraison;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Manifeste de provenance signé (HMAC-SHA256) qui lie le commit, le build et le digest. */
public record Provenance(String mode, String image, String commit, int buildNumber, String digest,
                         String sbomSha256, String sbomPerimetre) {
    private static final ObjectMapper JSON = new ObjectMapper();

    public void ecrire(Path fichier, byte[] cle) throws IOException {
        ObjectNode racine = JSON.createObjectNode();
        racine.set("provenance", JSON.valueToTree(this));
        racine.put("signature", signer(cle));
        Files.createDirectories(fichier.toAbsolutePath().getParent());
        JSON.writerWithDefaultPrettyPrinter().writeValue(fichier.toFile(), racine);
    }

    public static Provenance lire(Path fichier, byte[] cle) throws IOException {
        var racine = JSON.readTree(fichier.toFile());
        var provenance = JSON.treeToValue(racine.get("provenance"), Provenance.class);
        byte[] attendue = provenance.signer(cle).getBytes(StandardCharsets.UTF_8);
        byte[] lue = racine.path("signature").asText().getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(attendue, lue)) {
            throw new SecurityException("REFUS : signature du manifeste de provenance invalide");
        }
        return provenance;
    }

    /** Lève SecurityException si l'image candidate n'est pas celle du build validé. */
    public void verifier(String commitAttendu, int buildAttendu, String digestCandidat) {
        comparer("commit", commit, commitAttendu);
        comparer("build", String.valueOf(buildNumber), String.valueOf(buildAttendu));
        comparer("digest", digest, digestCandidat);
    }

    private static void comparer(String champ, String attendu, String recu) {
        if (!attendu.equals(recu)) {
            throw new SecurityException("REFUS : " + champ + " different. Attendu " + attendu + ", recu " + recu);
        }
    }

    private String signer(byte[] cle) throws IOException {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(cle, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(JSON.writeValueAsBytes(this)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String sha256(byte[] contenu) {
        try {
            return "sha256:" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenu));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
