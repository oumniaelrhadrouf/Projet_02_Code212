package ma.uca.code212.submission;

public record ProductLabel(
        String project,
        String commit,
        int buildNumber,
        String digest
) {
}