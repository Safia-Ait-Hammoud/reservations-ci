package ma.uca.code212.livraison;

import java.io.IOException;

/** Construit et publie une image, puis permet de la relire par son digest. */
public interface Registre {
    String mode();

    String image();

    /** Publie une image liée au commit et renvoie le digest relevé dans le registre. */
    String publier(String commit, String etiquette) throws IOException;

    /** Relit l'image par digest et renvoie le commit inscrit dans ses métadonnées. */
    String commitDe(String digest) throws IOException;
}
