package ma.uca.code212.submission;

import java.sql.*;
import java.util.Optional;
import java.util.function.Consumer;

public class SubmissionRepository {

    private final String url;
    private final String username;
    private final String password;

    public SubmissionRepository(
            String url,
            String username,
            String password
    ) {
        this.url = url;
        this.username = username;
        this.password = password;
    }

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(
                url, username, password
        );
    }

    public void insert(Submission submission) throws SQLException {

        if (submission.getStatus() != SubmissionStatus.VERIFYING) {
            throw new IllegalStateException(
                    "Une nouvelle soumission doit être VERIFYING"
            );
        }

        String sql = """
            INSERT INTO submissions (project, commit_sha, status)
            VALUES (?, ?, ?)
            """;

        try (
                Connection connection = getConnection();
                PreparedStatement statement =
                        connection.prepareStatement(sql)
        ) {

            statement.setString(1, submission.getProject());
            statement.setString(2, submission.getCommit());
            statement.setString(3, submission.getStatus().name());

            statement.executeUpdate();
        }
    }

    public Optional<Submission> findByProjectAndCommit(
            String project,
            String commit
    ) throws SQLException {

        String sql = """
            SELECT *
            FROM submissions
            WHERE project = ? AND commit_sha = ?
            """;

        try (
                Connection connection = getConnection();
                PreparedStatement statement =
                        connection.prepareStatement(sql)
        ) {

            statement.setString(1, project);
            statement.setString(2, commit);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {
                    return Optional.of(mapSubmission(result));
                }

                return Optional.empty();
            }
        }
    }

    private Submission mapSubmission(ResultSet result)
            throws SQLException {

        Submission submission = new Submission(
                result.getString("project"),
                result.getString("commit_sha")
        );

        Integer buildNumber =
                result.getObject("build_number", Integer.class);

        Boolean buildPassed =
                result.getObject("build_passed", Boolean.class);

        if (buildNumber != null) {
            submission.applyBuildResult(
                    new BuildResult(
                            submission.getCommit(),
                            buildNumber,
                            buildPassed
                    )
            );
        }

        String approvedDigest =
                result.getString("approved_digest");

        if (approvedDigest != null) {
            submission.approveImage(
                    new ImageProvenance(
                            submission.getCommit(),
                            buildNumber,
                            approvedDigest
                    )
            );
        }

        Boolean healthy = result.getObject(
                "deployment_healthy", Boolean.class
        );

        if (healthy != null) {
            submission.completeDeployment(
                    result.getString("deployed_digest"),
                    healthy
            );
        }

        if (result.getBoolean("product_label_awarded")) {
            submission.awardProductLabel();
        }

        if (!submission.getStatus().name().equals(
                result.getString("status"))) {
            throw new SQLException(
                    "État incohérent dans la base de données"
            );
        }

        return submission;
    }

    public Submission update(
            String project,
            String commit,
            Consumer<Submission> operation
    ) throws SQLException {

        String sql = """
        SELECT *
        FROM submissions
        WHERE project = ? AND commit_sha = ?
        FOR UPDATE
        """;

        try (Connection connection = getConnection()) {

            connection.setAutoCommit(false);

            try {

                Submission submission;

                // 1. Récupérer la soumission
                try (
                        PreparedStatement statement =
                                connection.prepareStatement(sql)
                ) {

                    statement.setString(1, project);
                    statement.setString(2, commit);

                    try (ResultSet result = statement.executeQuery()) {

                        if (!result.next()) {
                            throw new IllegalArgumentException(
                                    "Soumission introuvable"
                            );
                        }

                        submission = mapSubmission(result);
                    }
                }

                // 2. Appliquer la règle métier
                operation.accept(submission);

                // 3. Enregistrer le nouvel état
                persistState(connection, submission);

                // 4. Valider la transaction
                connection.commit();

                return submission;

            } catch (SQLException | RuntimeException exception) {

                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    exception.addSuppressed(rollbackError);
                }

                throw exception;
            }
        }
    }

    private void persistState(
            Connection connection,
            Submission submission
    ) throws SQLException {

        String sql = """
        UPDATE submissions
        SET status = ?,
            build_number = ?,
            build_passed = ?,
            approved_digest = ?,
            deployed_digest = ?,
            deployment_healthy = ?,
            product_label_awarded = ?
        WHERE project = ? AND commit_sha = ?
        """;

        BuildResult build = submission.getBuildResult();

        try (
                PreparedStatement statement =
                        connection.prepareStatement(sql)
        ) {

            statement.setString(
                    1, submission.getStatus().name()
            );

            statement.setObject(
                    2,
                    build == null ? null : build.buildNumber(),
                    Types.INTEGER
            );

            statement.setObject(
                    3,
                    build == null ? null : build.passed(),
                    Types.BOOLEAN
            );

            statement.setString(
                    4, submission.getApprovedDigest()
            );

            statement.setString(
                    5, submission.getDeployedDigest()
            );

            statement.setObject(
                    6,
                    submission.getDeploymentHealthy(),
                    Types.BOOLEAN
            );

            statement.setBoolean(
                    7, submission.getProductLabel() != null
            );

            statement.setString(
                    8, submission.getProject()
            );

            statement.setString(
                    9, submission.getCommit()
            );

            int updatedRows = statement.executeUpdate();

            if (updatedRows != 1) {
                throw new SQLException(
                        "Échec de la mise à jour"
                );
            }
        }
    }
}