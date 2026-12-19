package ma.uca.code212.integration;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;

import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;

import ma.uca.code212.submission.BuildResult;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.net.URI;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(
        providerName = "jenkins-build-provider",
        pactVersion = PactSpecVersion.V3
)
class BuildResultConsumerTest {

    private static final String SHA = "a".repeat(40);

    @Pact(consumer = "submission-platform")
    public RequestResponsePact buildResultPact(
            PactDslWithProvider builder
    ) {

        return builder

                .given("build 1 exists")

                .uponReceiving("Get build result")

                .path("/build-results/1")
                .method("GET")
                .headers(Map.of(
                        "Accept", "application/json"
                ))

                .willRespondWith()
                .status(200)
                .headers(Map.of(
                        "Content-Type", "application/json"
                ))

                .body(new PactDslJsonBody()
                        .stringMatcher(
                                "commit", "[0-9a-f]{40}", SHA
                        )
                        .numberValue("buildNumber", 1)
                        .booleanType("passed", true)
                )

                .toPact();
    }

    @Test
    void recupereResultatBuild(MockServer mockServer)
            throws Exception {

        BuildResultClient client =
                new BuildResultClient(
                        URI.create(mockServer.getUrl())
                );

        BuildResult result = client.getBuildResult(1);

        assertEquals(SHA, result.commit());
        assertEquals(1, result.buildNumber());
        assertTrue(result.passed());
    }
}