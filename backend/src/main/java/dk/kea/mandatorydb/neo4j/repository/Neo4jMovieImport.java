package dk.kea.mandatorydb.neo4j.repository;

import static dk.kea.mandatorydb.neo4j.Neo4jSupport.params;

import dk.kea.mandatorydb.dto.casting.CastCreditRequest;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.neo4j.Neo4jSupport;
import dk.kea.mandatorydb.service.BatchImportIds;
import dk.kea.mandatorydb.service.CastingService;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("neo4j")
class Neo4jMovieImport {
    private final Neo4jSupport neo4j;
    private final CastingService casting;

    Neo4jMovieImport(Neo4jSupport neo4j, CastingService casting) {
        this.neo4j = neo4j;
        this.casting = casting;
    }

    void apply(int movieId, MovieDocument source, BatchImportIds ids) {
        neo4j.write(tx -> {
            tx.run("""
                    MATCH (m:Movie {movieId: $id})
                    SET m.originalTitle = $originalTitle, m.ageRating = $ageRating,
                        m.budgetMinorUnits = $budget, m.revenueMinorUnits = $revenue
                    """, params("id", movieId, "originalTitle", source.originalTitle(), "ageRating",
                    source.ageRating(), "budget", minor(source.budget()), "revenue", minor(source.revenue())))
                    .consume();
            if (source.franchise() != null) {
                tx.run("""
                        MATCH (m:Movie {movieId: $movie})
                        MERGE (f:Franchise {franchiseId: $franchise})
                        SET f.name = $name, f.description = $description
                        MERGE (m)-[:PART_OF]->(f)
                        """, params("movie", movieId, "franchise", source.franchise().franchiseId(),
                        "name", source.franchise().name(), "description", source.franchise().description()))
                        .consume();
            }
            if (source.countries() != null) {
                for (MovieDocument.Country country : source.countries()) {
                    tx.run("""
                            MATCH (m:Movie {movieId: $movie})
                            MERGE (c:Country {countryId: $country})
                            SET c.name = $name, c.countryCode = $code
                            MERGE (m)-[:ORIGINATES_FROM]->(c)
                            """, params("movie", movieId, "country", country.countryId(), "name", country.name(),
                            "code", country.countryCode())).consume();
                }
            }
            if (source.languages() != null) {
                for (MovieDocument.Language language : source.languages()) {
                    tx.run("""
                            MATCH (m:Movie {movieId: $movie})
                            MERGE (l:Language {languageId: $language})
                            SET l.name = $name, l.languageCode = $code
                            MERGE (m)-[r:USES_LANGUAGE]->(l) SET r.isOriginalLanguage = $original
                            """, params("movie", movieId, "language", language.languageId(), "name", language.name(),
                            "code", language.languageCode(), "original", language.isOriginalLanguage())).consume();
                }
            }
            if (source.productionCompanies() != null) {
                for (MovieDocument.ProductionCompany company : source.productionCompanies()) {
                    tx.run("""
                            MATCH (m:Movie {movieId: $movie})
                            MERGE (c:ProductionCompany {companyId: $company})
                            SET c.name = $name, c.foundedYear = $founded
                            MERGE (c)-[:PRODUCED]->(m)
                            """, params("movie", movieId, "company", company.companyId(), "name", company.name(),
                            "founded", company.foundedYear())).consume();
                }
            }
            if (source.genres() != null) {
                for (MovieDocument.Genre genre : source.genres()) {
                    tx.run("""
                            MATCH (m:Movie {movieId: $movie})
                            MERGE (g:Genre {genreId: $genre})
                            SET g.name = $name, g.description = $description
                            MERGE (m)-[:IN_GENRE]->(g)
                            """, params("movie", movieId, "genre", genre.genreId(), "name", genre.name(),
                            "description", genre.description())).consume();
                }
            }
            if (source.relations() != null) {
                for (MovieDocument.Relation relation : source.relations()) {
                    Integer related = ids.movie(relation.relatedMovieId());
                    if (related == null) {
                        continue;
                    }
                    String type = switch (relation.relationType()) {
                        case "SEQUEL" -> "SEQUEL_TO";
                        case "PREQUEL" -> "PREQUEL_TO";
                        case "REMAKE" -> "REMAKE_OF";
                        case "SPIN_OFF" -> "SPIN_OFF_OF";
                        default -> null;
                    };
                    if (type == null) {
                        continue;
                    }
                    tx.run("MATCH (m:Movie {movieId: $movie}), (r:Movie {movieId: $related}) "
                                    + "MERGE (m)-[:" + type + "]->(r)",
                            Map.of("movie", movieId, "related", related)).consume();
                }
            }
            if (source.crew() != null) {
                for (MovieDocument.CrewCredit credit : source.crew()) {
                    Integer personId = ids.person(credit.person().personId());
                    if (personId == null) {
                        continue;
                    }
                    String edge = switch (credit.roleType().trim().toUpperCase()) {
                        case "DIRECTOR" -> "DIRECTED";
                        case "WRITER" -> "WROTE";
                        case "PRODUCER" -> "PRODUCED";
                        case "COMPOSER" -> "COMPOSED_MUSIC_FOR";
                        default -> "SHOT";
                    };
                    tx.run("MATCH (m:Movie {movieId: $movie}), (p:Person {personId: $person}) "
                                    + "MERGE (p)-[:" + edge + "]->(m)",
                            Map.of("movie", movieId, "person", personId)).consume();
                }
            }
            return null;
        });
        if (source.cast() != null) {
            for (MovieDocument.CastCredit credit : source.cast()) {
                Integer personId = ids.person(credit.actor().personId());
                if (personId == null) {
                    continue;
                }
                int characterId = characterId(credit.character());
                casting.addCredit(movieId, new CastCreditRequest(personId, characterId, credit.billingOrder()));
            }
        }
    }

    private int characterId(MovieDocument.MovieCharacter character) {
        return neo4j.write(tx -> {
            var rows = tx.run("MATCH (c:MovieCharacter {name: $name}) RETURN c.characterId AS characterId",
                    params("name", character.name())).list();
            if (!rows.isEmpty()) {
                return rows.getFirst().get("characterId").asInt();
            }
            return tx.run("""
                    MATCH (c:MovieCharacter) WITH coalesce(max(c.characterId), 0) + 1 AS characterId
                    CREATE (n:MovieCharacter {characterId: characterId, name: $name, description: $description})
                    RETURN characterId
                    """, params("name", character.name(), "description", character.description()))
                    .single().get("characterId").asInt();
        });
    }

    private static Long minor(java.math.BigDecimal amount) {
        return amount == null ? null : amount.movePointRight(2).longValue();
    }
}