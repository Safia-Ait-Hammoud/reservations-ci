ALTER TABLE soumission
    ADD CONSTRAINT soumission_statut_valide CHECK (
        statut IN ('VERIFYING', 'TO_FIX', 'VERIFIED', 'DEPLOYING', 'READY', 'DEPLOY_FAILED')
    ),
    ADD CONSTRAINT soumission_sha_valide CHECK (commit_sha ~ '^[0-9a-f]{40}$'),
    ADD CONSTRAINT soumission_digest_valide CHECK (image_digest ~ '^sha256:[0-9a-f]{64}$'),
    ADD CONSTRAINT soumission_digest_requis CHECK (
        statut NOT IN ('DEPLOYING', 'READY', 'DEPLOY_FAILED') OR image_digest IS NOT NULL
    ),
    ADD COLUMN product_label BOOLEAN NOT NULL DEFAULT FALSE,
    ADD CONSTRAINT soumission_label_si_ready CHECK (NOT product_label OR statut = 'READY');
