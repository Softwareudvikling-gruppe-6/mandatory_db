package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.model.AppUser;
import dk.kea.mandatorydb.model.Award;
import dk.kea.mandatorydb.model.AwardNomination;
import dk.kea.mandatorydb.model.Country;
import dk.kea.mandatorydb.model.Franchise;
import dk.kea.mandatorydb.model.Genre;
import dk.kea.mandatorydb.model.Language;
import dk.kea.mandatorydb.model.Movie;
import dk.kea.mandatorydb.model.MovieCharacter;
import dk.kea.mandatorydb.model.MovieCharacterCasting;
import dk.kea.mandatorydb.model.MovieCountry;
import dk.kea.mandatorydb.model.MovieGenre;
import dk.kea.mandatorydb.model.MovieLanguage;
import dk.kea.mandatorydb.model.MoviePerson;
import dk.kea.mandatorydb.model.MoviePersonRole;
import dk.kea.mandatorydb.model.MovieProductionCompany;
import dk.kea.mandatorydb.model.MovieRelation;
import dk.kea.mandatorydb.model.MovieRelationType;
import dk.kea.mandatorydb.model.Person;
import dk.kea.mandatorydb.model.ProductionCompany;
import dk.kea.mandatorydb.model.Rating;
import dk.kea.mandatorydb.model.Review;
import dk.kea.mandatorydb.model.Watchlist;
import dk.kea.mandatorydb.model.WatchlistMovie;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

@Service
public class GenerateService {
    private final OpenRouter openRouter;
    private final EntityManager entityManager;

    public GenerateService(OpenRouter openRouter, EntityManager entityManager) {
        this.openRouter = openRouter;
        this.entityManager = entityManager;
    }

    @Transactional
    public void generate() throws Exception {
        JsonNode doc = new ObjectMapper().readTree(openRouter.movieDocuments());
        Map<Integer, Country> countries = countries(doc.path("countries"));
        Map<Integer, Language> languages = languages(doc.path("languages"));
        Map<Integer, Genre> genres = genres(doc.path("genres"));
        Map<Integer, Franchise> franchises = franchises(doc.path("franchises"));
        Map<Integer, ProductionCompany> companies = companies(doc.path("production_companies"), countries);
        Map<Integer, Movie> movies = movies(doc.path("movies"), franchises);
        Map<Integer, Person> people = people(doc.path("people"));
        Map<Integer, AppUser> users = users(doc.path("users"));
        Map<Integer, Award> awards = awards(doc.path("awards"), countries);
        Map<Integer, MovieCharacter> characters = characters(doc.path("characters"));
        entityManager.flush();
        Map<Integer, Watchlist> watchlists = watchlists(doc.path("watchlists"), users);
        entityManager.flush();
        for (JsonNode row : doc.path("reviews")) {
            entityManager.persist(new Review(ref(users, row, "user_id"), ref(movies, row, "movie_id"),
                    text(row, "title"), text(row, "review_text"), row.path("contains_spoilers").asBoolean()));
        }
        for (JsonNode row : doc.path("ratings")) {
            entityManager.persist(new Rating(ref(users, row, "user_id"), ref(movies, row, "movie_id"),
                    row.path("score").decimalValue()));
        }
        for (JsonNode row : doc.path("movie_genres")) {
            entityManager.persist(new MovieGenre(ref(movies, row, "movie_id"), ref(genres, row, "genre_id")));
        }
        for (JsonNode row : doc.path("movie_countries")) {
            entityManager.persist(new MovieCountry(ref(movies, row, "movie_id"), ref(countries, row, "country_id")));
        }
        for (JsonNode row : doc.path("movie_languages")) {
            entityManager.persist(new MovieLanguage(ref(movies, row, "movie_id"), ref(languages, row, "language_id"),
                    row.path("is_original_language").asBoolean()));
        }
        for (JsonNode row : doc.path("movie_companies")) {
            entityManager.persist(new MovieProductionCompany(ref(movies, row, "movie_id"), ref(companies, row, "company_id")));
        }
        for (JsonNode row : doc.path("movie_people")) {
            entityManager.persist(new MoviePerson(ref(movies, row, "movie_id"), ref(people, row, "person_id"),
                    MoviePersonRole.valueOf(text(row, "role_type"))));
        }
        for (JsonNode row : doc.path("cast")) {
            entityManager.persist(new MovieCharacterCasting(ref(movies, row, "movie_id"), ref(characters, row, "character_id"),
                    ref(people, row, "person_id"), integer(row, "billing_order")));
        }
        for (JsonNode row : doc.path("movie_relations")) {
            entityManager.persist(new MovieRelation(ref(movies, row, "movie_id"), ref(movies, row, "related_movie_id"),
                    MovieRelationType.valueOf(text(row, "relation_type"))));
        }
        for (JsonNode row : doc.path("watchlist_movies")) {
            entityManager.persist(new WatchlistMovie(ref(watchlists, row, "watchlist_id"), ref(movies, row, "movie_id")));
        }
        for (JsonNode row : doc.path("nominations")) {
            Movie movie = optional(movies, row, "movie_id");
            Person person = optional(people, row, "person_id");
            if (movie == null && person == null) {
                throw new IllegalStateException("A nomination needs a movie or a person");
            }
            entityManager.persist(new AwardNomination(ref(awards, row, "award_id"), movie, person,
                    text(row, "category"), row.path("award_year").asInt(), row.path("is_winner").asBoolean()));
        }
    }

    private Map<Integer, Country> countries(JsonNode rows) {
        Map<Integer, Country> mapped = new HashMap<>();
        for (JsonNode row : rows) {
            Country found = one(Country.class, "name", text(row, "name"));
            if (found == null) found = one(Country.class, "countryCode", text(row, "country_code"));
            if (found == null) {
                found = new Country(text(row, "name"), text(row, "country_code"));
                entityManager.persist(found);
            }
            mapped.put(id(row), found);
        }
        return mapped;
    }

    private Map<Integer, Language> languages(JsonNode rows) {
        Map<Integer, Language> mapped = new HashMap<>();
        for (JsonNode row : rows) {
            Language found = one(Language.class, "name", text(row, "name"));
            if (found == null) found = one(Language.class, "languageCode", text(row, "language_code"));
            if (found == null) {
                found = new Language(text(row, "name"), text(row, "language_code"));
                entityManager.persist(found);
            }
            mapped.put(id(row), found);
        }
        return mapped;
    }

    private Map<Integer, Genre> genres(JsonNode rows) {
        Map<Integer, Genre> mapped = new HashMap<>();
        for (JsonNode row : rows) {
            Genre found = one(Genre.class, "name", text(row, "name"));
            if (found == null) {
                found = new Genre(text(row, "name"), text(row, "description"));
                entityManager.persist(found);
            }
            mapped.put(id(row), found);
        }
        return mapped;
    }

    private Map<Integer, Franchise> franchises(JsonNode rows) {
        Map<Integer, Franchise> mapped = new HashMap<>();
        for (JsonNode row : rows) {
            Franchise found = one(Franchise.class, "name", text(row, "name"));
            if (found == null) {
                found = new Franchise(text(row, "name"), text(row, "description"));
                entityManager.persist(found);
            }
            mapped.put(id(row), found);
        }
        return mapped;
    }

    private Map<Integer, ProductionCompany> companies(JsonNode rows, Map<Integer, Country> countries) {
        Map<Integer, ProductionCompany> mapped = new HashMap<>();
        for (JsonNode row : rows) {
            ProductionCompany found = one(ProductionCompany.class, "name", text(row, "name"));
            if (found == null) {
                found = new ProductionCompany(text(row, "name"), integer(row, "founded_year"), optional(countries, row, "country_id"));
                entityManager.persist(found);
            }
            mapped.put(id(row), found);
        }
        return mapped;
    }

    private Map<Integer, Movie> movies(JsonNode rows, Map<Integer, Franchise> franchises) {
        Map<Integer, Movie> mapped = new HashMap<>();
        for (JsonNode row : rows) {
            Movie movie = new Movie(text(row, "title"), text(row, "description"), date(row, "release_date"), integer(row, "runtime_minutes"));
            movie.setReleaseFacts(text(row, "original_title"), text(row, "age_rating"), decimal(row, "budget"), decimal(row, "revenue"),
                    optional(franchises, row, "franchise_id"));
            entityManager.persist(movie);
            mapped.put(id(row), movie);
        }
        return mapped;
    }

    private Map<Integer, Person> people(JsonNode rows) {
        Map<Integer, Person> mapped = new HashMap<>();
        for (JsonNode row : rows) {
            Person person = new Person(text(row, "first_name"), text(row, "last_name"), text(row, "biography"));
            person.setLife(date(row, "birth_date"), date(row, "death_date"));
            entityManager.persist(person);
            mapped.put(id(row), person);
        }
        return mapped;
    }

    private Map<Integer, AppUser> users(JsonNode rows) {
        Map<Integer, AppUser> mapped = new HashMap<>();
        for (JsonNode row : rows) {
            AppUser user = new AppUser(text(row, "username"), text(row, "email"), text(row, "password_hash"), row.path("is_active").asBoolean());
            entityManager.persist(user);
            mapped.put(id(row), user);
        }
        return mapped;
    }

    private Map<Integer, Award> awards(JsonNode rows, Map<Integer, Country> countries) {
        Map<Integer, Award> mapped = new HashMap<>();
        for (JsonNode row : rows) {
            Award found = one(Award.class, "name", text(row, "name"));
            if (found == null) {
                found = new Award(text(row, "name"), text(row, "organization"));
                found.setCountry(optional(countries, row, "country_id"));
                entityManager.persist(found);
            }
            mapped.put(id(row), found);
        }
        return mapped;
    }

    private Map<Integer, MovieCharacter> characters(JsonNode rows) {
        Map<Integer, MovieCharacter> mapped = new HashMap<>();
        for (JsonNode row : rows) {
            MovieCharacter character = new MovieCharacter(text(row, "name"), text(row, "description"));
            entityManager.persist(character);
            mapped.put(id(row), character);
        }
        return mapped;
    }

    private Map<Integer, Watchlist> watchlists(JsonNode rows, Map<Integer, AppUser> users) {
        Map<Integer, Watchlist> mapped = new HashMap<>();
        for (JsonNode row : rows) {
            Watchlist watchlist = new Watchlist(ref(users, row, "user_id"), text(row, "name"), text(row, "description"), row.path("is_public").asBoolean());
            entityManager.persist(watchlist);
            mapped.put(id(row), watchlist);
        }
        return mapped;
    }

    private <T> T one(Class<T> type, String field, String value) {
        var found = entityManager.createQuery("select e from " + type.getSimpleName() + " e where e." + field + " = :value", type)
                .setParameter("value", value)
                .setMaxResults(1)
                .getResultList();
        return found.isEmpty() ? null : found.get(0);
    }

    private static int id(JsonNode row) {
        return row.path("_id").asInt();
    }

    private static <T> T ref(Map<Integer, T> rows, JsonNode node, String field) {
        T found = optional(rows, node, field);
        if (found == null) throw new IllegalStateException(field + " " + node.path(field).asText() + " is not in this set");
        return found;
    }

    private static <T> T optional(Map<Integer, T> rows, JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) return null;
        T found = rows.get(value.asInt());
        if (found == null) throw new IllegalStateException(field + " " + value.asInt() + " is not in this set");
        return found;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.asText();
    }

    private static Integer integer(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.asInt();
    }

    private static BigDecimal decimal(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.decimalValue();
    }

    private static LocalDate date(JsonNode node, String field) {
        String value = text(node, field);
        return value == null ? null : LocalDate.parse(value);
    }
}
