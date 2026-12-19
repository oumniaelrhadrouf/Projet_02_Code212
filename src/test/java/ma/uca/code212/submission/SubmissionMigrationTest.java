package ma.uca.code212.submission;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class SubmissionMigrationTest {

    @Container
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("code212")
                    .withUsername("test")
                    .withPassword("test");

    @Test
    void migrationCreeTableSubmissions() throws Exception {

        // 1. Exécuter la migration
        Flyway.configure()
                .dataSource(
                        postgres.getJdbcUrl(),
                        postgres.getUsername(),
                        postgres.getPassword()
                )
                .locations("classpath:db/migration")
                .load()
                .migrate();

        // 2. Se connecter à PostgreSQL
        try (
                Connection connection = DriverManager.getConnection(
                        postgres.getJdbcUrl(),
                        postgres.getUsername(),
                        postgres.getPassword()
                );

                PreparedStatement statement =
                        connection.prepareStatement(
                                "SELECT COUNT(*) FROM submissions"
                        );

                ResultSet result = statement.executeQuery()
        ) {

            // 3. Vérifier que la table existe et est vide
            assertTrue(result.next());
            assertEquals(0, result.getLong(1));
        }
    }
}