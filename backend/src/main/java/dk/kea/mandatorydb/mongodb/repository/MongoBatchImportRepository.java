package dk.kea.mandatorydb.mongodb.repository;

import static com.mongodb.client.model.Filters.eq;

import dk.kea.mandatorydb.mongodb.MongoSupport;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.repository.BatchImportRepository;
import dk.kea.mandatorydb.service.BatchImportIds;
import dk.kea.mandatorydb.service.BatchImportMapper;
import dk.kea.mandatorydb.service.BatchImportSteps;
import dk.kea.mandatorydb.service.OpenRouter.Batch;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoBatchImportRepository implements BatchImportRepository {
    private final BatchImportSteps steps;
    private final MongoSupport mongo;

    public MongoBatchImportRepository(BatchImportSteps steps, MongoSupport mongo) {
        this.steps = steps;
        this.mongo = mongo;
    }

    @Override
    public String importBatch(Batch batch) {
        return steps.run(batch, this::importMovieDocuments);
    }

    private void importMovieDocuments(Batch batch, BatchImportIds ids) {
        for (MovieDocument movie : batch.movies()) {
            int storedId = ids.movie(movie.movieId());
            MovieDocument stored = BatchImportMapper.remapMovie(movie, storedId, ids);
            mongo.transaction(session -> {
                mongo.collection("movies").replaceOne(session, eq("_id", storedId), mongo.document(stored));
                return null;
            });
        }
    }
}