package ma.uca.code212.integration;

import ma.uca.code212.submission.BuildResult;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.io.IOException;
import java.time.Duration;

public class BuildResultClient {

    private final URI baseUri;

    private final HttpClient httpClient =
            HttpClient.newHttpClient();

    private final ObjectMapper mapper = new ObjectMapper()
            .enable(
                    DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES
            )
            .enable(
                    DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES
            )
            .disable(
                    DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES
            );

    public BuildResultClient(URI baseUri) {
        this.baseUri = baseUri;
    }

    public BuildResult getBuildResult(int buildNumber)
            throws IOException, InterruptedException {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(baseUri.resolve(
                        "/build-results/" + buildNumber
                ))
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        if (response.statusCode() != 200) {
            throw new IOException(
                    "Erreur HTTP : " + response.statusCode()
            );
        }

        BuildResult result = mapper.readValue(
                response.body(),
                BuildResult.class
        );

        if (result.buildNumber() != buildNumber) {
            throw new IOException("Numéro de build incorrect");
        }

        return result;
    }
}