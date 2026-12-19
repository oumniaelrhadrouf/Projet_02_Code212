package ma.uca.code212.submission;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SubmissionTest {

    private static final String SHA =
            "409f8fc63d2e5b2899bbb1b79da671629d07dfc6";

    private static final String OTHER_SHA =
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";

    private static final String DIGEST =
            "sha256:" + "a".repeat(64);

    private Submission submissionEnDeploiement() {

        Submission submission =
                new Submission("reservations", SHA);

        submission.applyBuildResult(
                new BuildResult(SHA, 1, true)
        );

        submission.approveImage(
                new ImageProvenance(SHA, 1, DIGEST)
        );

        return submission;
    }

    @Test
    void nouvelleSoumissionEstVerifying() {

        Submission submission = new Submission(
                "reservations",
                "409f8fc63d2e5b2899bbb1b79da671629d07dfc6"
        );

        assertEquals(
                SubmissionStatus.VERIFYING,
                submission.getStatus()
        );
    }

    @Test
    void refuseProjetVide() {
        assertThrows(IllegalArgumentException.class,
                () -> new Submission(
                        "",
                        "409f8fc63d2e5b2899bbb1b79da671629d07dfc6"
                )
        );
    }

    @Test
    void refuseCommitInvalide() {
        assertThrows(IllegalArgumentException.class,
                () -> new Submission("reservations", "abc")
        );
    }

    @Test
    void buildReussiDonneVerified() {
        Submission submission = new Submission("reservations", SHA);

        submission.applyBuildResult(new BuildResult(SHA, 1, true));

        assertEquals(
                SubmissionStatus.VERIFIED,
                submission.getStatus()
        );
    }

    @Test
    void buildEchoueDonneToFix() {
        Submission submission = new Submission("reservations", SHA);

        submission.applyBuildResult(new BuildResult(SHA, 1, false));

        assertEquals(
                SubmissionStatus.TO_FIX,
                submission.getStatus()
        );
    }

    @Test
    void refuseResultatAvecAutreSha() {
        Submission submission = new Submission("reservations", SHA);

        assertThrows(IllegalArgumentException.class,
                () -> submission.applyBuildResult(
                        new BuildResult(OTHER_SHA, 1, true)
                )
        );

        assertEquals(
                SubmissionStatus.VERIFYING,
                submission.getStatus()
        );

        assertNull(submission.getBuildResult());
    }

    @Test
    void repetitionDuMemeResultat() {
        Submission submission = new Submission("reservations", SHA);

        submission.applyBuildResult(new BuildResult(SHA, 1, true));

        assertDoesNotThrow(
                () -> submission.applyBuildResult(
                        new BuildResult(SHA, 1, true)
                )
        );

        assertEquals(
                SubmissionStatus.VERIFIED,
                submission.getStatus()
        );
    }

    @Test
    void refuseModificationResultatDejaAccepte() {
        Submission submission = new Submission("reservations", SHA);

        submission.applyBuildResult(new BuildResult(SHA, 1, true));

        assertThrows(IllegalStateException.class,
                () -> submission.applyBuildResult(
                        new BuildResult(SHA, 1, false)
                )
        );

        assertEquals(
                SubmissionStatus.VERIFIED,
                submission.getStatus()
        );
    }

    @Test
    void approbationImageValide() {

        Submission submission = new Submission("reservations", SHA);

        submission.applyBuildResult(new BuildResult(SHA, 1, true));

        submission.approveImage(
                new ImageProvenance(SHA, 1, DIGEST)
        );

        assertEquals(
                SubmissionStatus.DEPLOYING,
                submission.getStatus()
        );

        assertEquals(DIGEST, submission.getApprovedDigest());
    }

    @Test
    void refuseApprobationAvantVerification() {

        Submission submission = new Submission("reservations", SHA);

        assertThrows(IllegalStateException.class,
                () -> submission.approveImage(
                        new ImageProvenance(SHA, 1, DIGEST)
                )
        );
    }

    @Test
    void refuseImageAvecAutreCommit() {

        Submission submission = new Submission("reservations", SHA);

        submission.applyBuildResult(new BuildResult(SHA, 1, true));

        assertThrows(IllegalArgumentException.class,
                () -> submission.approveImage(
                        new ImageProvenance(OTHER_SHA, 1, DIGEST)
                )
        );

        assertEquals(
                SubmissionStatus.VERIFIED,
                submission.getStatus()
        );

        assertNull(submission.getApprovedDigest());
    }

    @Test
    void refuseImageAvecAutreBuild() {

        Submission submission = new Submission("reservations", SHA);

        submission.applyBuildResult(new BuildResult(SHA, 1, true));

        assertThrows(IllegalArgumentException.class,
                () -> submission.approveImage(
                        new ImageProvenance(SHA, 2, DIGEST)
                )
        );

        assertEquals(
                SubmissionStatus.VERIFIED,
                submission.getStatus()
        );
    }

    @Test
    void refuseDigestInvalide() {

        assertThrows(IllegalArgumentException.class,
                () -> new ImageProvenance(SHA, 1, "latest")
        );
    }

    @Test
    void recetteReussieDonneReady() {

        Submission submission = submissionEnDeploiement();

        submission.completeDeployment(DIGEST, true);

        assertEquals(
                SubmissionStatus.READY,
                submission.getStatus()
        );

        assertEquals(DIGEST, submission.getDeployedDigest());

        // Le Label doit encore être attribué
        assertNull(submission.getProductLabel());
    }

    @Test
    void recetteAvecMauvaisDigestEchoue() {

        Submission submission = submissionEnDeploiement();

        String otherDigest = "sha256:" + "b".repeat(64);

        submission.completeDeployment(otherDigest, true);

        assertEquals(
                SubmissionStatus.DEPLOY_FAILED,
                submission.getStatus()
        );

        assertEquals(otherDigest, submission.getDeployedDigest());
    }

    @Test
    void recetteAvecHealthEchoue() {

        Submission submission = submissionEnDeploiement();

        submission.completeDeployment(DIGEST, false);

        assertEquals(
                SubmissionStatus.DEPLOY_FAILED,
                submission.getStatus()
        );
    }

    @Test
    void refuseRecetteAvantAutorisation() {

        Submission submission = new Submission("reservations", SHA);

        assertThrows(IllegalStateException.class,
                () -> submission.completeDeployment(DIGEST, true)
        );
    }

    @Test
    void attribueProductLabelVersionReady() {

        Submission submission = submissionEnDeploiement();

        submission.completeDeployment(DIGEST, true);

        ProductLabel label = submission.awardProductLabel();

        assertEquals("reservations", label.project());
        assertEquals(SHA, label.commit());
        assertEquals(1, label.buildNumber());
        assertEquals(DIGEST, label.digest());

        assertEquals(label, submission.awardProductLabel());
    }

    @Test
    void refuseProductLabelVersionNonReady() {

        Submission submission = submissionEnDeploiement();

        assertThrows(IllegalStateException.class,
                () -> submission.awardProductLabel()
        );

        submission.completeDeployment(DIGEST, false);

        assertThrows(IllegalStateException.class,
                () -> submission.awardProductLabel()
        );

        assertNull(submission.getProductLabel());
    }
}