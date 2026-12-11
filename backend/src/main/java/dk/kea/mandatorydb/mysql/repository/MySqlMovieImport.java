package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mysql.model.Franchise;
import dk.kea.mandatorydb.mysql.model.Movie;
import dk.kea.mandatorydb.mysql.model.MovieCharacter;
import dk.kea.mandatorydb.mysql.model.MovieCharacterCasting;
import dk.kea.mandatorydb.mysql.model.MoviePersonRole;
import dk.kea.mandatorydb.mysql.model.MovieRelation;
import dk.kea.mandatorydb.mysql.model.MovieRelationType;
import dk.kea.mandatorydb.mysql.model.Person;
import dk.kea.mandatorydb.service.BatchImportIds;
import jakarta.persistence.EntityManager;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Profile("mysql")
class MySqlMovieImport {
    private final JpaMovieRepository movies;
    private final JpaMovieCharacterRepository characters;
    private final JpaMovieCharacterCastingRepository castings;
    private final JpaPersonRepository people;
    private final JdbcTemplate jdbc;
    private final EntityManager entityManager;

    MySqlMovieImport(JpaMovieRepository movies, JpaMovieCharacterRepository characters,
                     JpaMovieCharacterCastingRepository castings, JpaPersonRepository people,
                     JdbcTemplate jdbc, EntityManager entityManager) {
        this.movies = movies;
        this.characters = characters;
        this.castings = castings;
        this.people = people;
        this.jdbc = jdbc;
        this.entityManager = entityManager;
    }

    void apply(int movieId, MovieDocument source, BatchImportIds ids) {
        Movie movie = movies.findById(movieId).orElseThrow();
        movie.setOriginalTitle(source.originalTitle());
        movie.setAgeRating(source.ageRating());
        movie.setBudget(source.budget());
        movie.setRevenue(source.revenue());
        if (source.franchise() != null && source.franchise().name() != null) {
            movie.setFranchise(entityManager.getReference(Franchise.class,
                    catalogId("Franchise", "franchise_id", source.franchise().name(), source.franchise().description())));
        }
        movies.save(movie);
        linkGenres(movieId, source);
        linkCountries(movieId, source);
        linkLanguages(movieId, source);
        linkCompanies(movieId, source);
        linkRelations(movieId, source, ids);
        linkCast(movie, source, ids);
        linkCrew(movie, source, ids);
    }

    private void linkGenres(int movieId, MovieDocument source) {
        if (source.genres() == null) {
            return;
        }
        for (MovieDocument.Genre genre : source.genres()) {
            int genreId = catalogId("Genre", "genre_id", genre.name(), genre.description());
            jdbc.update("INSERT IGNORE INTO MovieGenre (movie_id, genre_id) VALUES (?, ?)", movieId, genreId);
        }
    }

    private void linkCountries(int movieId, MovieDocument source) {
        if (source.countries() == null) {
            return;
        }
        for (MovieDocument.Country country : source.countries()) {
            int countryId = catalogId("Country", "country_id", country.name(), null, country.countryCode());
            jdbc.update("INSERT IGNORE INTO MovieCountry (movie_id, country_id) VALUES (?, ?)", movieId, countryId);
        }
    }

    private void linkLanguages(int movieId, MovieDocument source) {
        if (source.languages() == null) {
            return;
        }
        for (MovieDocument.Language language : source.languages()) {
            int languageId = catalogId("Language", "language_id", language.name(), null, language.languageCode());
            jdbc.update("INSERT IGNORE INTO MovieLanguage (movie_id, language_id, is_original_language) VALUES (?, ?, ?)",
                    movieId, languageId, Boolean.TRUE.equals(language.isOriginalLanguage()));
        }
    }

    private void linkCompanies(int movieId, MovieDocument source) {
        if (source.productionCompanies() == null) {
            return;
        }
        for (MovieDocument.ProductionCompany company : source.productionCompanies()) {
            int companyId = companyId(company);
            jdbc.update("INSERT IGNORE INTO MovieProductionCompany (movie_id, company_id) VALUES (?, ?)", movieId,
                    companyId);
        }
    }

    private void linkRelations(int movieId, MovieDocument source, BatchImportIds ids) {
        if (source.relations() == null) {
            return;
        }
        for (MovieDocument.Relation relation : source.relations()) {
            Integer related = ids.movie(relation.relatedMovieId());
            if (related == null) {
                continue;
            }
            jdbc.update("INSERT IGNORE INTO MovieRelation (movie_id, related_movie_id, relation_type) VALUES (?, ?, ?)",
                    movieId, related, MovieRelationType.valueOf(relation.relationType().trim().toUpperCase()).name());
        }
    }

    private void linkCast(Movie movie, MovieDocument source, BatchImportIds ids) {
        if (source.cast() == null) {
            return;
        }
        for (MovieDocument.CastCredit credit : source.cast()) {
            Integer personId = ids.person(credit.actor().personId());
            if (personId == null) {
                continue;
            }
            int characterId = characterId(credit.character());
            Person person = people.findById(personId).orElseThrow();
            MovieCharacter character = characters.findById(characterId).orElseThrow();
            var casting = new MovieCharacterCasting(movie, character, person, credit.billingOrder());
            if (!castings.existsById(casting.getId())) {
                castings.saveAndFlush(casting);
            }
        }
    }

    private void linkCrew(Movie movie, MovieDocument source, BatchImportIds ids) {
        if (source.crew() == null) {
            return;
        }
        for (MovieDocument.CrewCredit credit : source.crew()) {
            Integer personId = ids.person(credit.person().personId());
            if (personId == null) {
                continue;
            }
            MoviePersonRole role = MoviePersonRole.valueOf(credit.roleType().trim().toUpperCase());
            jdbc.update("INSERT IGNORE INTO MoviePerson (movie_id, person_id, role_type) VALUES (?, ?, ?)",
                    movie.getMovieId(), personId, role.name());
        }
    }

    private int characterId(MovieDocument.MovieCharacter character) {
        Integer found = jdbc.query("SELECT character_id FROM MovieCharacter WHERE name = ? LIMIT 1",
                rs -> rs.next() ? rs.getInt(1) : null, character.name());
        if (found != null) {
            return found;
        }
        jdbc.update("INSERT INTO MovieCharacter (name, description) VALUES (?, ?)", character.name(),
                character.description());
        return jdbc.queryForObject("SELECT character_id FROM MovieCharacter WHERE name = ? LIMIT 1", Integer.class,
                character.name());
    }

    private int companyId(MovieDocument.ProductionCompany company) {
        Integer found = jdbc.query("SELECT company_id FROM ProductionCompany WHERE name = ? LIMIT 1",
                rs -> rs.next() ? rs.getInt(1) : null, company.name());
        if (found != null) {
            return found;
        }
        jdbc.update("INSERT INTO ProductionCompany (name, founded_year, country_id) VALUES (?, ?, ?)", company.name(),
                company.foundedYear(), company.countryId());
        return jdbc.queryForObject("SELECT company_id FROM ProductionCompany WHERE name = ? LIMIT 1", Integer.class,
                company.name());
    }

    private int catalogId(String table, String idColumn, String name, String description) {
        return catalogId(table, idColumn, name, description, null);
    }

    private int catalogId(String table, String idColumn, String name, String description, String codeColumn) {
        Integer found = jdbc.query("SELECT " + idColumn + " FROM " + table + " WHERE name = ? LIMIT 1",
                rs -> rs.next() ? rs.getInt(1) : null, name);
        if (found != null) {
            return found;
        }
        if ("Country".equals(table)) {
            String code = codeColumn == null || codeColumn.isBlank() ? "XX" : codeColumn;
            jdbc.update("INSERT INTO Country (name, country_code) VALUES (?, ?)", name, code);
        } else if ("Language".equals(table)) {
            jdbc.update("INSERT INTO Language (name, language_code) VALUES (?, ?)", name, codeColumn);
        } else if ("Franchise".equals(table)) {
            jdbc.update("INSERT INTO Franchise (name, description) VALUES (?, ?)", name, description);
        } else {
            jdbc.update("INSERT INTO " + table + " (name, description) VALUES (?, ?)", name, description);
        }
        return jdbc.queryForObject("SELECT " + idColumn + " FROM " + table + " WHERE name = ? LIMIT 1", Integer.class,
                name);
    }
}