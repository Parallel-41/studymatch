-- v1.1 (#178): group mates rate each other (1 to 5) in the accepted formation of a published context.
-- One review per reviewer and reviewee in a formation; it never changes the competency profile.

CREATE TABLE peer_review (
    id BIGINT NOT NULL AUTO_INCREMENT,
    formation_id BIGINT NOT NULL,
    reviewer_id BIGINT NOT NULL,
    reviewee_id BIGINT NOT NULL,
    score INT NOT NULL,
    comment VARCHAR(500) NULL,
    created_at DATETIME(6) NOT NULL,

    CONSTRAINT pk_peer_review PRIMARY KEY (id),
    CONSTRAINT uq_peer_review_pair UNIQUE (formation_id, reviewer_id, reviewee_id),
    CONSTRAINT ck_peer_review_score CHECK (score BETWEEN 1 AND 5),
    CONSTRAINT ck_peer_review_not_self CHECK (reviewer_id <> reviewee_id),
    CONSTRAINT fk_peer_review_formation
        FOREIGN KEY (formation_id) REFERENCES group_formation (id) ON DELETE CASCADE,
    CONSTRAINT fk_peer_review_reviewer
        FOREIGN KEY (reviewer_id) REFERENCES student (id) ON DELETE CASCADE,
    CONSTRAINT fk_peer_review_reviewee
        FOREIGN KEY (reviewee_id) REFERENCES student (id) ON DELETE CASCADE
);
