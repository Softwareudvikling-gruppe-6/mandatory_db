-- =====================================================
-- AUDIT TABLE: MovieAudit
-- No foreign key: audit records must survive movie deletion.
-- USER() identifies the connected database account, not the application user.
-- =====================================================

CREATE TABLE MovieAudit (
    audit_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    movie_id INT NOT NULL,
    action_type ENUM('INSERT', 'UPDATE', 'DELETE') NOT NULL,
    changed_by VARCHAR(288) NOT NULL,
    changed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    old_data JSON,
    new_data JSON,

    INDEX idx_movie_audit_movie_id (movie_id)
) ENGINE = InnoDB;


-- =====================================================
-- TRIGGER: Movie insert
-- Records the new values in the same transaction as the movie change.
-- =====================================================

CREATE TRIGGER movie_after_insert
AFTER INSERT ON Movie
FOR EACH ROW
    INSERT INTO MovieAudit (movie_id, action_type, changed_by, new_data)
    VALUES (
        NEW.movie_id,
        'INSERT',
        USER(),
        JSON_OBJECT(
            'title', NEW.title,
            'original_title', NEW.original_title,
            'description', NEW.description,
            'release_date', NEW.release_date,
            'runtime_minutes', NEW.runtime_minutes,
            'age_rating', NEW.age_rating,
            'budget', NEW.budget,
            'revenue', NEW.revenue,
            'franchise_id', NEW.franchise_id
        )
    );


-- =====================================================
-- TRIGGER: Movie update
-- Records the previous and new values in the same transaction as the movie change.
-- =====================================================

CREATE TRIGGER movie_after_update
AFTER UPDATE ON Movie
FOR EACH ROW
    INSERT INTO MovieAudit (movie_id, action_type, changed_by, old_data, new_data)
    VALUES (
        NEW.movie_id,
        'UPDATE',
        USER(),
        JSON_OBJECT(
            'title', OLD.title,
            'original_title', OLD.original_title,
            'description', OLD.description,
            'release_date', OLD.release_date,
            'runtime_minutes', OLD.runtime_minutes,
            'age_rating', OLD.age_rating,
            'budget', OLD.budget,
            'revenue', OLD.revenue,
            'franchise_id', OLD.franchise_id
        ),
        JSON_OBJECT(
            'title', NEW.title,
            'original_title', NEW.original_title,
            'description', NEW.description,
            'release_date', NEW.release_date,
            'runtime_minutes', NEW.runtime_minutes,
            'age_rating', NEW.age_rating,
            'budget', NEW.budget,
            'revenue', NEW.revenue,
            'franchise_id', NEW.franchise_id
        )
    );


-- =====================================================
-- TRIGGER: Movie delete
-- Records the deleted values in the same transaction as the movie change.
-- =====================================================

CREATE TRIGGER movie_after_delete
AFTER DELETE ON Movie
FOR EACH ROW
    INSERT INTO MovieAudit (movie_id, action_type, changed_by, old_data)
    VALUES (
        OLD.movie_id,
        'DELETE',
        USER(),
        JSON_OBJECT(
            'title', OLD.title,
            'original_title', OLD.original_title,
            'description', OLD.description,
            'release_date', OLD.release_date,
            'runtime_minutes', OLD.runtime_minutes,
            'age_rating', OLD.age_rating,
            'budget', OLD.budget,
            'revenue', OLD.revenue,
            'franchise_id', OLD.franchise_id
        )
    );
