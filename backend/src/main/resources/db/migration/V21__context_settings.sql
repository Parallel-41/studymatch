-- v1.1 (#189): group sizes and score weights per grouping context. The defaults are the fixed values of
-- ADR-0004 (groups of 4 or 5, score = 1 x coverage - 0.5 x spread), so every existing result stays the same.

ALTER TABLE grouping_context
    ADD COLUMN min_group_size INT NOT NULL DEFAULT 4,
    ADD COLUMN max_group_size INT NOT NULL DEFAULT 5,
    ADD COLUMN coverage_weight DOUBLE NOT NULL DEFAULT 1.0,
    ADD COLUMN balance_weight DOUBLE NOT NULL DEFAULT 0.5,
    ADD CONSTRAINT chk_grouping_context_sizes
        CHECK (min_group_size >= 2 AND max_group_size >= min_group_size AND max_group_size <= 10),
    ADD CONSTRAINT chk_grouping_context_weights
        CHECK (coverage_weight > 0 AND coverage_weight <= 1 AND balance_weight >= 0 AND balance_weight <= 1);
