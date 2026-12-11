package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.dto.awardnomination.AwardNominationRequest;
import dk.kea.mandatorydb.dto.movie.MovieRequest;
import dk.kea.mandatorydb.dto.rating.RatingRequest;
import dk.kea.mandatorydb.dto.review.ReviewRequest;
import dk.kea.mandatorydb.dto.watchlist.WatchlistRequest;
import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
import dk.kea.mandatorydb.repository.PersonRepository;
import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.service.OpenRouter.Batch;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class GenerateService {
    private final OpenRouter openRouter;
    private final MovieService movies;
    private final UserRepository users;
    private final WatchlistService watchlists;
    private final PersonRepository people;
    private final AwardNominationService nominations;
    private final RatingService ratings;
    private final ReviewService reviews;

    public GenerateService(OpenRouter openRouter, MovieService movies, UserRepository users,
                           WatchlistService watchlists, PersonRepository people,
                           AwardNominationService nominations, RatingService ratings, ReviewService reviews) {
        this.openRouter = openRouter;
        this.movies = movies;
        this.users = users;
        this.watchlists = watchlists;
        this.people = people;
        this.nominations = nominations;
        this.ratings = ratings;
        this.reviews = reviews;
    }

    public String generate() throws Exception {
        return generate(openRouter.movieDocuments());
    }

    public String generate(String documents) throws Exception {
        Batch batch = new ObjectMapper().readValue(documents, Batch.class);
        Map<Integer, Integer> movieIds = new HashMap<>();
        Map<Integer, Integer> personIds = new HashMap<>();
        Map<Integer, Integer> userIds = new HashMap<>();
        for (var movie : batch.movies()) {
            movieIds.put(movie.movieId(), movies.createMovie(new MovieRequest(movie.title(), movie.description(),
                    LocalDate.parse(movie.releaseDate()), movie.runtimeMinutes())).movieId());
        }
        if (batch.people() != null) {
            for (var person : batch.people()) {
                personIds.put(person.personId(), people.save(new PersonDocument(null, person.firstName(),
                        person.lastName(), person.birthDate(), person.deathDate(), person.biography())));
            }
        }
        for (var user : batch.users()) {
            users.register(user.username(), user.email(), user.passwordHash());
            userIds.put(user.userId(), users.findActiveByEmail(user.email()).orElseThrow().userId());
        }
        nominate(batch, movieIds, personIds);
        rateAndReview(batch, movieIds, userIds);
        watch(batch, movieIds, userIds);
        return batch.users().getLast().email();
    }

    private void nominate(Batch batch, Map<Integer, Integer> movieIds, Map<Integer, Integer> personIds) {
        AwardDocument award = batch.awards();
        if (award != null && award.nominations() != null) {
            for (var nomination : award.nominations()) {
                nominations.createNomination(new AwardNominationRequest(1, nomination.category(),
                        nomination.awardYear(), id(movieIds, nomination.movieId()),
                        id(personIds, nomination.personId()), nomination.isWinner()));
            }
        }
        for (var movie : batch.movies()) {
            if (movie.awards() == null) {
                continue;
            }
            for (MovieDocument.Nomination nomination : movie.awards()) {
                nominations.createNomination(new AwardNominationRequest(1, nomination.category(),
                        nomination.awardYear(), movieIds.get(movie.movieId()),
                        id(personIds, nomination.personId()), nomination.isWinner()));
            }
        }
    }

    private void rateAndReview(Batch batch, Map<Integer, Integer> movieIds, Map<Integer, Integer> userIds) {
        Set<String> seen = new HashSet<>();
        for (var movie : batch.movies()) {
            if (movie.ratings() != null) {
                for (MovieDocument.Rating rating : movie.ratings()) {
                    if (seen.add(movie.movieId() + ":" + rating.userId())) {
                        ratings.createRating(movieIds.get(movie.movieId()), userIds.get(rating.userId()),
                                new RatingRequest(rating.score()));
                    }
                }
            }
            if (movie.reviews() != null) {
                for (MovieDocument.Review review : movie.reviews()) {
                    reviews.publishReview(movieIds.get(movie.movieId()), userIds.get(review.userId()),
                            new ReviewRequest(review.title(), review.reviewText(), review.containsSpoilers()));
                }
            }
        }
        for (var user : batch.users()) {
            if (user.ratings() == null) {
                continue;
            }
            for (UserDocument.Rating rating : user.ratings()) {
                if (seen.add(rating.movieId() + ":" + user.userId())) {
                    ratings.createRating(movieIds.get(rating.movieId()), userIds.get(user.userId()),
                            new RatingRequest(rating.score()));
                }
            }
        }
    }

    private void watch(Batch batch, Map<Integer, Integer> movieIds, Map<Integer, Integer> userIds) {
        for (var user : batch.users()) {
            if (user.watchlists() == null) {
                continue;
            }
            int userId = userIds.get(user.userId());
            for (UserDocument.Watchlist list : user.watchlists()) {
                int watchlistId = watchlists.createWatchlist(userId,
                        new WatchlistRequest(list.name(), list.description(), list.isPublic())).watchlistId();
                if (list.movies() == null) {
                    continue;
                }
                for (UserDocument.WatchlistMovie entry : list.movies()) {
                    watchlists.addMovie(watchlistId, movieIds.get(entry.movieId()), userId);
                }
            }
            if (user.reviews() == null) {
                continue;
            }
            for (UserDocument.Review review : user.reviews()) {
                reviews.publishReview(movieIds.get(review.movieId()), userId,
                        new ReviewRequest(review.title(), review.reviewText(), review.containsSpoilers()));
            }
        }
    }

    private static Integer id(Map<Integer, Integer> ids, Integer key) {
        return key == null ? null : ids.get(key);
    }

    public void enrich() throws Exception {
        var stored = people.randomPerson().orElse(null);
        if (stored == null) return;
        var model = new ObjectMapper().readValue(openRouter.person(stored), PersonDocument.class);
        people.save(new PersonDocument(stored.personId(),
                keep(stored.firstName(), model.firstName()),
                keep(stored.lastName(), model.lastName()),
                date(keep(stored.birthDate(), model.birthDate())),
                date(keep(stored.deathDate(), model.deathDate())),
                keep(stored.biography(), model.biography())));
    }

    private static String keep(String stored, String model) {
        if (stored != null && !stored.isBlank()) return stored;
        return model == null || model.isBlank() ? stored : model;
    }

    private static LocalDate parsed(String value) {
        return value == null || value.isBlank() ? null : LocalDate.parse(value);
    }

    private static String date(String value) {
        var day = parsed(value);
        return day == null ? null : day.toString();
    }
}
