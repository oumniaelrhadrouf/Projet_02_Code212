CREATE TABLE submissions (

                             id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

                             project TEXT NOT NULL,

                             commit_sha VARCHAR(40) NOT NULL,

                             status VARCHAR(20) NOT NULL,

                             build_number INTEGER,

                             build_passed BOOLEAN,

                             approved_digest VARCHAR(71),

                             deployed_digest TEXT,

                             deployment_healthy BOOLEAN,

                             product_label_awarded BOOLEAN NOT NULL DEFAULT FALSE,

                             CONSTRAINT uq_project_commit
                                 UNIQUE (project, commit_sha),

                             CONSTRAINT chk_status
                                 CHECK (status IN (
                                                   'VERIFYING',
                                                   'TO_FIX',
                                                   'VERIFIED',
                                                   'DEPLOYING',
                                                   'READY',
                                                   'DEPLOY_FAILED'
                                     )),

                             CONSTRAINT chk_commit
                                 CHECK (commit_sha ~ '^[0-9a-f]{40}$'),

    CONSTRAINT chk_build_number
        CHECK (build_number > 0),

    CONSTRAINT chk_build_result
        CHECK (
            (build_number IS NULL) = (build_passed IS NULL)
        ),

    CONSTRAINT chk_approved_digest
        CHECK (
            approved_digest ~ '^sha256:[0-9a-f]{64}$'
        ),

    CONSTRAINT chk_product_label
        CHECK (
            NOT product_label_awarded OR status = 'READY'
        )
);