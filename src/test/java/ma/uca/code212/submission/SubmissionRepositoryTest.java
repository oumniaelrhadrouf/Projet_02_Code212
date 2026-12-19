package ma.uca.code212.submission;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.*;
import java.util.function.Consumer;
import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class SubmissionRepositoryTest {

    private static final String SHA1 = "a".repeat(40);
    private static final String SHA2 = "b".repeat(40);
    private static final String DIGEST =
            "sha256:" + "c".repeat(64);

    @Container
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("code212")
                    .withUsername("test")
                    .withPassword("test");

    private static SubmissionRepository repository;

    @BeforeAll
    static void setup() {

        Flyway.configure()
                .dataSource(
                        postgres.getJdbcUrl(),
                        postgres.getUsername(),
                        postgres.getPassword()
                )
                .load()
                .migrate();

        repository = new SubmissionRepository(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword()
        );
    }

    @BeforeEach
    void cleanDatabase() throws SQLException {

        try (
                Connection connection = DriverManager.getConnection(
                        postgres.getJdbcUrl(),
                        postgres.getUsername(),
                        postgres.getPassword()
                );

                Statement statement = connection.createStatement()
        ) {
            statement.executeUpdate("TRUNCATE TABLE submissions");
        }
    }

    @Test
    void persisteEtRecupereSoumission() throws SQLException {

        Submission submission =
                new Submission("reservations", SHA1);

        repository.insert(submission);

        Submission saved = repository
                .findByProjectAndCommit("reservations", SHA1)
                .orElseThrow();

        assertEquals("reservations", saved.getProject());
        assertEquals(SHA1, saved.getCommit());
        assertEquals(
                SubmissionStatus.VERIFYING,
                saved.getStatus()
        );

        assertNotSame(submission, saved);
    }

    @Test
    void conserveDeuxRevisionsDistinctes() throws SQLException {

        repository.insert(
                new Submission("reservations", SHA1)
        );

        repository.insert(
                new Submission("reservations", SHA2)
        );

        assertTrue(repository.findByProjectAndCommit(
                "reservations", SHA1
        ).isPresent());

        assertTrue(repository.findByProjectAndCommit(
                "reservations", SHA2
        ).isPresent());
    }

    @Test
    void refuseDoublonProjetCommit() throws SQLException {

        repository.insert(
                new Submission("reservations", SHA1)
        );

        SQLException exception = assertThrows(
                SQLException.class,
                () -> repository.insert(
                        new Submission("reservations", SHA1)
                )
        );

        assertEquals("23505", exception.getSQLState());
    }

    @Test
    void soumissionIntrouvable() throws SQLException {

        assertTrue(repository.findByProjectAndCommit(
                "reservations", SHA1
        ).isEmpty());
    }

    @Test
    void persisteResultatBuild() throws SQLException {

        repository.insert(
                new Submission("reservations", SHA1)
        );

        BuildResult build = new BuildResult(SHA1, 1, true);

        repository.update(
                "reservations",
                SHA1,
                submission -> submission.applyBuildResult(build)
        );

        Submission saved = repository
                .findByProjectAndCommit("reservations", SHA1)
                .orElseThrow();

        assertEquals(
                SubmissionStatus.VERIFIED,
                saved.getStatus()
        );

        assertEquals(build, saved.getBuildResult());
    }

    @Test
    void refuseBuildAvecAutreSha() throws SQLException {

        repository.insert(
                new Submission("reservations", SHA1)
        );

        assertThrows(IllegalArgumentException.class,
                () -> repository.update(
                        "reservations",
                        SHA1,
                        submission -> submission.applyBuildResult(
                                new BuildResult(SHA2, 1, true)
                        )
                )
        );

        Submission saved = repository
                .findByProjectAndCommit("reservations", SHA1)
                .orElseThrow();

        assertEquals(
                SubmissionStatus.VERIFYING,
                saved.getStatus()
        );

        assertNull(saved.getBuildResult());
    }

    @Test
    void repetitionMemeResultatEnBase() throws SQLException {

        repository.insert(
                new Submission("reservations", SHA1)
        );

        BuildResult build = new BuildResult(SHA1, 1, true);

        repository.update(
                "reservations",
                SHA1,
                submission -> submission.applyBuildResult(build)
        );

        // Deuxième réception du même résultat
        repository.update(
                "reservations",
                SHA1,
                submission -> submission.applyBuildResult(build)
        );

        Submission saved = repository
                .findByProjectAndCommit("reservations", SHA1)
                .orElseThrow();

        assertEquals(
                SubmissionStatus.VERIFIED,
                saved.getStatus()
        );

        assertEquals(build, saved.getBuildResult());
    }

    @Test
    void conserveV1EtV2AvecStatutsDifferents()
            throws SQLException {

        repository.insert(
                new Submission("reservations", SHA1)
        );

        repository.insert(
                new Submission("reservations", SHA2)
        );

        repository.update(
                "reservations",
                SHA1,
                submission -> submission.applyBuildResult(
                        new BuildResult(SHA1, 1, false)
                )
        );

        repository.update(
                "reservations",
                SHA2,
                submission -> submission.applyBuildResult(
                        new BuildResult(SHA2, 2, true)
                )
        );

        Submission v1 = repository
                .findByProjectAndCommit("reservations", SHA1)
                .orElseThrow();

        Submission v2 = repository
                .findByProjectAndCommit("reservations", SHA2)
                .orElseThrow();

        assertEquals(SubmissionStatus.TO_FIX, v1.getStatus());
        assertEquals(SubmissionStatus.VERIFIED, v2.getStatus());
    }

    @Test
    void persisteWorkflowComplet() throws SQLException {

        repository.insert(
                new Submission("reservations", SHA1)
        );

        repository.update(
                "reservations",
                SHA1,
                submission -> submission.applyBuildResult(
                        new BuildResult(SHA1, 1, true)
                )
        );

        repository.update(
                "reservations",
                SHA1,
                submission -> submission.approveImage(
                        new ImageProvenance(SHA1, 1, DIGEST)
                )
        );

        repository.update(
                "reservations",
                SHA1,
                submission -> submission.completeDeployment(
                        DIGEST, true
                )
        );

        repository.update(
                "reservations",
                SHA1,
                submission -> submission.awardProductLabel()
        );

        Submission saved = repository
                .findByProjectAndCommit("reservations", SHA1)
                .orElseThrow();

        assertEquals(SubmissionStatus.READY, saved.getStatus());
        assertEquals(DIGEST, saved.getApprovedDigest());
        assertEquals(DIGEST, saved.getDeployedDigest());
        assertEquals(Boolean.TRUE, saved.getDeploymentHealthy());

        assertNotNull(saved.getProductLabel());
        assertEquals(SHA1, saved.getProductLabel().commit());
        assertEquals(DIGEST, saved.getProductLabel().digest());
    }

    @Test
    void persisteEchecDeploiement() throws SQLException {

        repository.insert(
                new Submission("reservations", SHA1)
        );

        repository.update(
                "reservations",
                SHA1,
                submission -> submission.applyBuildResult(
                        new BuildResult(SHA1, 1, true)
                )
        );

        repository.update(
                "reservations",
                SHA1,
                submission -> submission.approveImage(
                        new ImageProvenance(SHA1, 1, DIGEST)
                )
        );

        repository.update(
                "reservations",
                SHA1,
                submission -> submission.completeDeployment(
                        DIGEST, false
                )
        );

        Submission saved = repository
                .findByProjectAndCommit("reservations", SHA1)
                .orElseThrow();

        assertEquals(
                SubmissionStatus.DEPLOY_FAILED,
                saved.getStatus()
        );

        assertEquals(Boolean.FALSE, saved.getDeploymentHealthy());
        assertNull(saved.getProductLabel());
    }
}