package dk.kea.mandatorydb.mongodb.repository;

import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Updates.combine;
import static com.mongodb.client.model.Updates.set;

import dk.kea.mandatorydb.dto.awardnomination.AwardNominationRequest;
import dk.kea.mandatorydb.dto.movie.MovieRequest;
import dk.kea.mandatorydb.dto.rating.RatingRequest;
import dk.kea.mandatorydb.dto.review.ReviewRequest;
import dk.kea.mandatorydb.dto.watchlist.WatchlistRequest;
import dk.kea.mandatorydb.mongodb.MongoSupport;
import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
import dk.kea.mandatorydb.repository.AwardRepository;
import dk.kea.mandatorydb.repository.BatchImportRepository;
import dk.kea.mandatorydb.repository.PersonRepository;
import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.service.AwardNominationService;
import dk.kea.mandatorydb.service.BatchImportIds;
import dk.kea.mandatorydb.service.BatchImportMapper;
import dk.kea.mandatorydb.service.MovieService;
import dk.kea.mandatorydb.service.OpenRouter.Batch;
import dk.kea.mandatorydb.service.RatingService;
import dk.kea.mandatorydb.service.ReviewService;
import dk.kea.mandatorydb.service.WatchlistService;
import dk.kea.mandatorydb.user.UserData;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoBatchImportRepository implements BatchImportRepository {
    private final PersonRepository people;
    private final UserRepository users;
    private final MovieService movies;
    private final AwardRepository awards;
    private final AwardNominationService nominations;
    private final WatchlistService watchlists;
    private final ReviewService reviews;
    private final RatingService ratings;
    private final MongoSupport mongo;

    public MongoBatchImportRepository(PersonRepository people, UserRepository users, MovieService movies,
                                      AwardRepository awards, AwardNominationService nominations,
                                      WatchlistService watchlists, ReviewService reviews, RatingService ratings,
                                      MongoSupport mongo) {
        this.people = people;
        this.users = users;
        this.movies = movies;
        this.awards = awards;
        this.nominations = nominations;
        this.watchlists = watchlists;
        this.reviews = reviews;
        this.ratings = ratings;
        this.mongo = mongo;
    }

    @Override
    public String importBatch(Batch batch) {
        var ids = new BatchImportIds();
        importPeople(batch, ids);
        importUsers(batch, ids);
        reserveMovieIds(batch, ids);
        importAward(batch, ids);
        importMovies(batch, ids);
        importRatings(batch, ids);
        importUserExtras(batch, ids);
        importAwardNominations(batch, ids);
        return batch.users().getLast().email();
    }

    private void importPeople(Batch batch, BatchImportIds ids) {
        if (batch.people() == null) {
            return;
        }
        for (PersonDocument person : batch.people()) {
            int storedId = people.save(new PersonDocument(null, person.firstName(), person.lastName(),
                    person.birthDate(), person.deathDate(), person.biography()));
            ids.personIds().put(person.personId(), storedId);
        }
    }

    private void importUsers(Batch batch, BatchImportIds ids) {
        for (UserDocument user : batch.users()) {
            users.register(user.username(), user.email(), user.passwordHash());
            UserData stored = users.findActiveByEmail(user.email()).orElseThrow();
            ids.userIds().put(user.userId(), stored.userId());
        }
    }

    private void reserveMovieIds(Batch batch, BatchImportIds ids) {
        for (MovieDocument movie : batch.movies()) {
            var request = new MovieRequest(movie.title(), movie.description(),
                    LocalDate.parse(movie.releaseDate()), movie.runtimeMinutes());
            ids.movieIds().put(movie.movieId(), movies.createMovie(request).movieId());
        }
    }

    private void importAward(Batch batch, BatchImportIds ids) {
        AwardDocument award = batch.awards();
        if (award == null) {
            return;
        }
        ids.awardIds().put(award.awardId(), awards.save(award));
    }

    private void importMovies(Batch batch, BatchImportIds ids) {
        for (MovieDocument movie : batch.movies()) {
            int storedId = ids.movie(movie.movieId());
            MovieDocument stored = BatchImportMapper.remapMovie(movie, storedId, ids);
            mongo.transaction(session -> {
                mongo.collection("movies").replaceOne(session, eq("_id", storedId), mongo.document(stored));
                return null;
            });
        }
    }

    private void importRatings(Batch batch, BatchImportIds ids) {
        Set<String> seen = new HashSet<>();
        for (MovieDocument movie : batch.movies()) {
            int movieId = ids.movie(movie.movieId());
            if (movie.ratings() == null) {
                continue;
            }
            for (MovieDocument.Rating rating : movie.ratings()) {
                int userId = ids.user(rating.userId());
                if (seen.add(movieId + ":" + userId)) {
                    ratings.createRating(movieId, userId, new RatingRequest(rating.score()));
                }
            }
        }
        for (UserDocument user : batch.users()) {
            if (user.ratings() == null) {
                continue;
            }
            int userId = ids.user(user.userId());
            for (UserDocument.Rating rating : user.ratings()) {
                int movieId = ids.movie(rating.movieId());
                if (seen.add(movieId + ":" + userId)) {
                    ratings.createRating(movieId, userId, new RatingRequest(rating.score()));
                }
            }
        }
    }

    private void importUserExtras(Batch batch, BatchImportIds ids) {
        for (UserDocument user : batch.users()) {
            int userId = ids.user(user.userId());
            if (user.watchlists() != null) {
                for (UserDocument.Watchlist list : user.watchlists()) {
                    var created = watchlists.createWatchlist(userId,
                            new WatchlistRequest(list.name(), list.description(), list.isPublic()));
                    if (list.watchlistId() != null) {
                        ids.watchlistIds().put(list.watchlistId(), created.watchlistId());
                    }
                    if (list.movies() != null) {
                        for (UserDocument.WatchlistMovie entry : list.movies()) {
                            watchlists.addMovie(created.watchlistId(), ids.movie(entry.movieId()), userId);
                        }
                    }
                }
            }
            if (user.reviews() != null) {
                for (UserDocument.Review review : user.reviews()) {
                    reviews.publishReview(ids.movie(review.movieId()), userId,
                            new ReviewRequest(review.title(), review.reviewText(), review.containsSpoilers()));
                }
            }
        }
        for (MovieDocument movie : batch.movies()) {
            if (movie.reviews() == null) {
                continue;
            }
            for (MovieDocument.Review review : movie.reviews()) {
                reviews.publishReview(ids.movie(movie.movieId()), ids.user(review.userId()),
                        new ReviewRequest(review.title(), review.reviewText(), review.containsSpoilers()));
            }
        }
    }

    private void importAwardNominations(Batch batch, BatchImportIds ids) {
        AwardDocument award = batch.awards();
        if (award != null && award.nominations() != null) {
            for (AwardDocument.Nomination nomination : award.nominations()) {
                nominations.createNomination(new AwardNominationRequest(ids.award(nomination.awardId()),
                        nomination.category(), nomination.awardYear(), ids.movie(nomination.movieId()),
                        ids.person(nomination.personId()), nomination.isWinner()));
            }
        }
        for (MovieDocument movie : batch.movies()) {
            if (movie.awards() == null) {
                continue;
            }
            for (MovieDocument.Nomination nomination : movie.awards()) {
                nominations.createNomination(new AwardNominationRequest(ids.award(nomination.awardId()),
                        nomination.category(), nomination.awardYear(), ids.movie(nomination.movieId()),
                        ids.person(nomination.personId()), nomination.isWinner()));
            }
        }
    }
}