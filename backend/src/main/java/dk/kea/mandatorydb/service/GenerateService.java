package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.dto.generate.GenerateRequest;
import dk.kea.mandatorydb.dto.generate.GenerateResponse;
import dk.kea.mandatorydb.model.AppUser;
import dk.kea.mandatorydb.model.Award;
import dk.kea.mandatorydb.model.AwardNomination;
import dk.kea.mandatorydb.model.Movie;
import dk.kea.mandatorydb.model.MoviePerson;
import dk.kea.mandatorydb.model.MoviePersonRole;
import dk.kea.mandatorydb.model.Person;
import dk.kea.mandatorydb.model.Watchlist;
import dk.kea.mandatorydb.repository.AppUserRepository;
import dk.kea.mandatorydb.repository.AwardNominationRepository;
import dk.kea.mandatorydb.repository.AwardRepository;
import dk.kea.mandatorydb.repository.MoviePersonRepository;
import dk.kea.mandatorydb.repository.MovieRepository;
import dk.kea.mandatorydb.repository.PersonRepository;
import dk.kea.mandatorydb.repository.WatchlistMovieRepository;
import dk.kea.mandatorydb.repository.WatchlistRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

@Service
public class GenerateService {
    private final OpenRouter openRouter;
    private final ObjectMapper mapper;
    private final MovieRepository movies;
    private final AppUserRepository users;
    private final PersonRepository people;
    private final AwardRepository awards;
    private final WatchlistRepository watchlists;
    private final WatchlistMovieRepository watchlistMovies;
    private final AwardNominationRepository nominations;
    private final MoviePersonRepository credits;

    public GenerateService(OpenRouter openRouter, ObjectMapper mapper, MovieRepository movies, AppUserRepository users,
                           PersonRepository people, AwardRepository awards, WatchlistRepository watchlists,
                           WatchlistMovieRepository watchlistMovies, AwardNominationRepository nominations,
                           MoviePersonRepository credits) {
        this.openRouter = openRouter;
        this.mapper = mapper;
        this.movies = movies;
        this.users = users;
        this.people = people;
        this.awards = awards;
        this.watchlists = watchlists;
        this.watchlistMovies = watchlistMovies;
        this.nominations = nominations;
        this.credits = credits;
    }

    @Transactional
    public GenerateResponse generate(GenerateRequest request) throws Exception {
        if (request == null || request.prompt() == null || request.prompt().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "prompt");
        }
        JsonNode doc = mapper.readTree(openRouter.movieDocuments(request.prompt()));
        Movie movie = movies.save(new Movie(
                text(doc.path("movies"), "title"),
                text(doc.path("movies"), "description"),
                LocalDate.of(doc.path("movies").path("release_year").asInt(), 1, 1),
                doc.path("movies").path("runtime_minutes").asInt()));
        AppUser user = users.save(new AppUser(
                text(doc.path("users"), "username"),
                text(doc.path("users"), "email"),
                text(doc.path("users"), "password_hash"),
                doc.path("users").path("is_active").asBoolean()));
        Person person = people.save(new Person(
                text(doc.path("people"), "first_name"),
                text(doc.path("people"), "last_name"),
                text(doc.path("people"), "biography")));
        Award award = awards.save(new Award(
                text(doc.path("awards"), "name"),
                text(doc.path("awards"), "organization")));
        linkWatchlist(doc.path("users").path("watchlists"), user, movie);
        linkNomination(doc.path("awards").path("nominations"), award, movie, person);
        linkCredit(doc.path("people").path("credits"), movie, person);
        return new GenerateResponse(movie.getMovieId(), user.getUserId(), person.getPersonId(), award.getAwardId());
    }

    private void linkWatchlist(JsonNode lists, AppUser user, Movie movie) {
        if (!lists.isArray() || lists.isEmpty()) return;
        JsonNode list = lists.get(0);
        Watchlist watchlist = watchlists.save(new Watchlist(
                user, text(list, "name"), text(list, "description"), list.path("is_public").asBoolean()));
        watchlistMovies.addMembershipIfAbsent(watchlist.getWatchlistId(), movie.getMovieId());
    }

    private void linkNomination(JsonNode nodes, Award award, Movie movie, Person person) {
        if (!nodes.isArray() || nodes.isEmpty()) return;
        JsonNode nomination = nodes.get(0);
        nominations.save(new AwardNomination(
                award, movie, person, text(nomination, "category"),
                nomination.path("award_year").asInt(), nomination.path("is_winner").asBoolean()));
    }

    private void linkCredit(JsonNode nodes, Movie movie, Person person) {
        if (!nodes.isArray() || nodes.isEmpty()) return;
        credits.save(new MoviePerson(movie, person, MoviePersonRole.valueOf(text(nodes.get(0), "role_type"))));
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.asText();
    }
}
