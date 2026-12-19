package ma.uca.code212.submission;

public record ImageProvenance(
        String commit,
        int buildNumber,
        String digest
) {

    public ImageProvenance {

        if (commit == null || !commit.matches("[0-9a-f]{40}")) {
            throw new IllegalArgumentException("SHA Git invalide");
        }

        if (buildNumber <= 0) {
            throw new IllegalArgumentException("Build invalide");
        }

        if (digest == null || !digest.matches("sha256:[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Digest invalide");
        }
    }
}