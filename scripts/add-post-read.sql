-- Apply to dev before merging and to prod before deploying (ddl-auto=validate).
CREATE TABLE post_read (
    id BIGINT NOT NULL AUTO_INCREMENT,
    member_id BIGINT NOT NULL,
    post_id BIGINT NOT NULL,
    read_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_post_read_member_post (member_id, post_id),
    KEY idx_post_read_post (post_id),
    CONSTRAINT fk_post_read_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE,
    CONSTRAINT fk_post_read_post FOREIGN KEY (post_id) REFERENCES post (id) ON DELETE CASCADE
);
