package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.mongodb.model.AwardDocument;

public interface AwardRepository {
    int save(AwardDocument award);
}