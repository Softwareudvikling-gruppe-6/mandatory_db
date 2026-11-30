package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.model.AppUser;
import dk.kea.mandatorydb.model.Award;
import dk.kea.mandatorydb.model.AwardNomination;
import dk.kea.mandatorydb.model.Movie;
import dk.kea.mandatorydb.model.MoviePerson;
import dk.kea.mandatorydb.model.MoviePersonRole;
import dk.kea.mandatorydb.model.Person;
import dk.kea.mandatorydb.model.Watchlist;
import dk.kea.mandatorydb.repository.AwardNominationRepository;
import dk.kea.mandatorydb.repository.AwardRepository;
import dk.kea.mandatorydb.repository.MovieRepository;
import dk.kea.mandatorydb.repository.PersonRepository;
import dk.kea.mandatorydb.repository.WatchlistMovieRepository;
import dk.kea.mandatorydb.repository.WatchlistRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
public class GenerateService {
    private final OpenRouter openRouter;
    private final ObjectMapper mapper;
    private final EntityManager entityManager;
    private final MovieRepository movies;
    private final PersonRepository people;
    private final AwardRepository awards;
    private final WatchlistRepository watchlists;
    private final WatchlistMovieRepository watchlistMovies;
    private final AwardNominationRepository nominations;

    public GenerateService(OpenRouter openRouter, ObjectMapper mapper, EntityManager entityManager,
                           MovieRepository movies, PersonRepository people, AwardRepository awards,
                           WatchlistRepository watchlists, WatchlistMovieRepository watchlistMovies,
                           AwardNominationRepository nominations) {
        this.openRouter = openRouter;
        this.mapper = mapper;
        this.entityManager = entityManager;
        this.movies = movies;
        this.people = people;
        this.awards = awards;
        this.watchlists = watchlists;
        this.watchlistMovies = watchlistMovies;
        this.nominations = nominations;
    }

    @Transactional
    public void generate(String prompt) throws Exception {
        JsonNode doc = mapper.readTree(openRouter.movieDocuments(prompt));
        Movie movie = movies.save(new Movie(
                text(doc.path("movies"), "title"),
                text(doc.path("movies"), "description"),
                LocalDate.of(doc.path("movies").path("release_year").asInt(), 1, 1),
                doc.path("movies").path("runtime_minutes").asInt()));
        AppUser user = new AppUser(
                text(doc.path("users"), "username"),
                text(doc.path("users"), "email"),
                text(doc.path("users"), "password_hash"),
                doc.path("users").path("is_active").asBoolean());
        entityManager.persist(user);
        Person person = people.save(new Person(
                text(doc.path("people"), "first_name"),
                text(doc.path("people"), "last_name"),
                text(doc.path("people"), "biography")));
        Award award = awards.save(new Award(
                text(doc.path("awards"), "name"),
                text(doc.path("awards"), "organization")));
        entityManager.flush();
        JsonNode list = doc.path("users").path("watchlists").get(0);
        Watchlist watchlist = watchlists.save(new Watchlist(
                user, text(list, "name"), text(list, "description"), list.path("is_public").asBoolean()));
        watchlistMovies.addMembershipIfAbsent(watchlist.getWatchlistId(), movie.getMovieId());
        JsonNode nomination = doc.path("awards").path("nominations").get(0);
        nominations.save(new AwardNomination(
                award, movie, person, text(nomination, "category"),
                nomination.path("award_year").asInt(), nomination.path("is_winner").asBoolean()));
        JsonNode credit = doc.path("people").path("credits").get(0);
        entityManager.persist(new MoviePerson(movie, person, MoviePersonRole.valueOf(text(credit, "role_type"))));
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.asText();
    }
}
