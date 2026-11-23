
-- =====================================================
-- TRIGGER: Review updated_at
-- Opdaterer tidspunktet, når en eksisterende anmeldelse ændres.
-- =====================================================

CREATE TRIGGER review_before_update
    BEFORE UPDATE ON Review
    FOR EACH ROW
    SET NEW.updated_at = CURRENT_TIMESTAMP;
