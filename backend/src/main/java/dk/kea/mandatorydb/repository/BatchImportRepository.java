package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.service.OpenRouter.Batch;

/** Persists a full generated OpenRouter batch on the active database profile. */
public interface BatchImportRepository {
    String importBatch(Batch batch);
}