package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.repository.BatchImportRepository;
import dk.kea.mandatorydb.service.BatchImportIds;
import dk.kea.mandatorydb.service.BatchImportSteps;
import dk.kea.mandatorydb.service.OpenRouter.Batch;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Profile("mysql")
public class MySqlBatchImportRepository implements BatchImportRepository {
    private final BatchImportSteps steps;
    private final MySqlMovieImport movieImport;

    public MySqlBatchImportRepository(BatchImportSteps steps, MySqlMovieImport movieImport) {
        this.steps = steps;
        this.movieImport = movieImport;
    }

    @Override
    @Transactional
    public String importBatch(Batch batch) {
        return steps.run(batch, this::importMovieDetails);
    }

    private void importMovieDetails(Batch batch, BatchImportIds ids) {
        for (MovieDocument movie : batch.movies()) {
            movieImport.apply(ids.movie(movie.movieId()), movie, ids);
        }
    }
}