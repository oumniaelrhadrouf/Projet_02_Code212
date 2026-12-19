package ma.uca.code212.integration;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;

import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;

@Provider("jenkins-build-provider")
@PactFolder("target/pacts")
class BuildResultProviderIT {

    private static BuildResultHttpProvider provider;

    @BeforeAll
    static void startProvider() throws IOException {
        provider = new BuildResultHttpProvider();
    }

    @AfterAll
    static void stopProvider() {
        if (provider != null) {
            provider.close();
        }
    }

    @BeforeEach
    void configureTarget(PactVerificationContext context) {

        context.setTarget(
                new HttpTestTarget(
                        "127.0.0.1",
                        provider.getPort(),
                        "/"
                )
        );
    }

    @State("build 1 exists")
    public void buildExists() {
        // Le fournisseur de test contient déjà le build 1.
    }

    @TestTemplate
    @ExtendWith(
            PactVerificationInvocationContextProvider.class
    )
    void verifyContract(PactVerificationContext context) {

        context.verifyInteraction();
    }
}