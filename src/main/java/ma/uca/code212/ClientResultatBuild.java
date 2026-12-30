package ma.uca.code212;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/** Adaptateur consommateur : lit le résultat d'un build auprès du fournisseur. */
public class ClientResultatBuild {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private final String baseUrl;

    public ClientResultatBuild(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public ResultatBuild lire(int buildNumber) throws IOException, InterruptedException {
        var requete = HttpRequest.newBuilder(URI.create(baseUrl + "/builds/" + buildNumber))
                .header("Accept", "application/json").GET().build();
        var reponse = http.send(requete, HttpResponse.BodyHandlers.ofString());
        if (reponse.statusCode() != 200) {
            throw new IOException("Fournisseur de build : HTTP " + reponse.statusCode());
        }
        JsonNode corps = JSON.readTree(reponse.body());
        return new ResultatBuild(champ(corps, "commit").asText(), champ(corps, "buildNumber").asInt(),
                champ(corps, "passed").asBoolean());
    }

    private static JsonNode champ(JsonNode corps, String nom) throws IOException {
        JsonNode valeur = corps.get(nom);
        if (valeur == null || valeur.isNull()) {
            throw new IOException("Champ obligatoire absent de la reponse : " + nom);
        }
        return valeur;
    }
}
