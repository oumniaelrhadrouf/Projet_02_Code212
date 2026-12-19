package ma.uca.code212.submission;

public record BuildResult(
        String commit,
        int buildNumber,
        boolean passed
) {

    public BuildResult {
        if (commit == null || !commit.matches("[0-9a-f]{40}")) {
            throw new IllegalArgumentException("SHA Git invalide");
        }

        if (buildNumber <= 0) {
            throw new IllegalArgumentException("Numéro de build invalide");
        }
    }
}