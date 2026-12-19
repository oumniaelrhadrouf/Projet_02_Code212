package ma.uca.code212.submission;

public class Submission {

    private final String project;
    private final String commit;

    private SubmissionStatus status;
    private BuildResult buildResult;
    private String approvedDigest;
    private String deployedDigest;
    private Boolean deploymentHealthy;
    private ProductLabel productLabel;

    public Submission(String project, String commit) {

        if (project == null || project.isBlank()) {
            throw new IllegalArgumentException("Projet invalide");
        }

        if (commit == null || !commit.matches("[0-9a-f]{40}")) {
            throw new IllegalArgumentException("SHA Git invalide");
        }

        this.project = project.trim();
        this.commit = commit;
        this.status = SubmissionStatus.VERIFYING;
    }

    public String getProject() {
        return project;
    }

    public String getCommit() {
        return commit;
    }

    public BuildResult getBuildResult() {
        return buildResult;
    }

    public SubmissionStatus getStatus() {
        return status;
    }

    public String getApprovedDigest() {
        return approvedDigest;
    }

    public String getDeployedDigest() {
        return deployedDigest;
    }

    public Boolean getDeploymentHealthy() {
        return deploymentHealthy;
    }

    public ProductLabel getProductLabel() {
        return productLabel;
    }

    public void applyBuildResult(BuildResult result) {

        if (result == null) {
            throw new IllegalArgumentException("Résultat absent");
        }

        // Vérifier le SHA
        if (!this.commit.equals(result.commit())) {
            throw new IllegalArgumentException("Le SHA ne correspond pas");
        }

        // Idempotence
        if (result.equals(this.buildResult)) {
            return;
        }

        // Vérifier la transition
        if (this.status != SubmissionStatus.VERIFYING) {
            throw new IllegalStateException("Transition non autorisée");
        }

        // Enregistrer le résultat
        this.buildResult = result;

        // Mettre à jour le statut
        this.status = result.passed()
                ? SubmissionStatus.VERIFIED
                : SubmissionStatus.TO_FIX;
    }

    public void approveImage(ImageProvenance image) {

        // Vérifier l'état actuel de la soumission
        if (status != SubmissionStatus.VERIFIED) {
            throw new IllegalStateException(
                    "La soumission doit être VERIFIED"
            );
        }

        if (image == null) {
            throw new IllegalArgumentException("Image absente");
        }

        // Vérifier que l'image concerne le bon commit
        if (!commit.equals(image.commit())) {
            throw new IllegalArgumentException(
                    "Le SHA de l'image ne correspond pas"
            );
        }

        // Vérifier que l'image concerne le build validé
        if (buildResult.buildNumber() != image.buildNumber()) {
            throw new IllegalArgumentException(
                    "Le build de l'image ne correspond pas"
            );
        }

        // Conserver le digest approuvé
        this.approvedDigest = image.digest();

        // Autoriser le déploiement
        this.status = SubmissionStatus.DEPLOYING;
    }

    public void completeDeployment(
            String actualDigest,
            boolean healthy
    ) {

        if (status != SubmissionStatus.DEPLOYING) {
            throw new IllegalStateException(
                    "La soumission doit être DEPLOYING"
            );
        }

        // Conserver les résultats réellement observés
        this.deployedDigest = actualDigest;
        this.deploymentHealthy = healthy;

        // Vérifier la conformité de l'image
        boolean digestMatches =
                approvedDigest.equals(actualDigest);

        // Prendre la décision
        if (digestMatches && healthy) {
            this.status = SubmissionStatus.READY;
        } else {
            this.status = SubmissionStatus.DEPLOY_FAILED;
        }
    }

    public ProductLabel awardProductLabel() {

        if (status != SubmissionStatus.READY) {
            throw new IllegalStateException(
                    "Product Label réservé aux versions READY"
            );
        }

        if (productLabel == null) {

            this.productLabel = new ProductLabel(
                    project,
                    commit,
                    buildResult.buildNumber(),
                    approvedDigest
            );
        }

        return productLabel;
    }
}