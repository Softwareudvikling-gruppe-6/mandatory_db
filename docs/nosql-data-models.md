# Cross-database domain model mapping

## Audit status and scope

This document describes the implemented Java models after Phases A-C, audited
against SQL migrations V1-V7 on 2026-11-25. The audited source baseline is commit
`28c3adf` on `feature-complete-domain-models`.

**Model representation is complete: 14 business entities, eight association
tables, and all 94 SQL columns have corresponding model paths. Full database
equivalence has not been established.** Existing database contents, applied
constraints, database-backed CRUD, cascades, concurrency, and import/export
round trips were not inspected or exercised.

Sources:

- [MySQL models](../backend/src/main/java/dk/kea/mandatorydb/mysql/model)
- [MongoDB models](../backend/src/main/java/dk/kea/mandatorydb/mongodb/model)
- [Neo4j models](../backend/src/main/java/dk/kea/mandatorydb/neo4j/model)
- [MongoDB repository configuration](../backend/src/main/java/dk/kea/mandatorydb/mongodb/MongodbRepositoryConfiguration.java)
- [Neo4j constraints and indexes](../backend/src/main/java/dk/kea/mandatorydb/neo4j/Neo4jRepositoryConfiguration.java)

The existing public movie API retains numeric `movieId` and its current DTOs.
The four editable movie fields remain title, description, release date and
runtime. Complete model coverage does not mean that every field or entity has
a public endpoint or a completed persistence operation.

## Authoritative SQL migrations

| Migration | Domain relevance |
| --- | --- |
| [V1__init.sql](../backend/src/main/resources/db/migration/V1__init.sql) | Defines 14 entity tables, eight association tables, attributes, keys, nullability, checks, foreign keys, delete rules and indexes; adds optional Movie.franchise_id. |
| [V2__test_data.sql](../backend/src/main/resources/db/migration/V2__test_data.sql) | Seeds all 22 tables, including multiple roles for one person/movie, casting, film relations and movie-only/person-only nominations. Data fixtures do not replace schema rules. |
| [V3__views.sql](../backend/src/main/resources/db/migration/V3__views.sql) | Defines MovieRatings: average score and rating count per movie, including movies without ratings. |
| [V4__functions_and_procedures.sql](../backend/src/main/resources/db/migration/V4__functions_and_procedures.sql) | Defines GetAverageRating, GetMovieDetails and GetMoviesByGenre. |
| [V5__review_updated_at_trigger.sql](../backend/src/main/resources/db/migration/V5__review_updated_at_trigger.sql) | Sets Review.updated_at to CURRENT_TIMESTAMP before each update. |
| [V6__event.sql](../backend/src/main/resources/db/migration/V6__event.sql) | Declares daily removal of watchlist entries where the owner has rated the movie. Actual execution requires MySQL's event scheduler. |
| [V7__add_app_user_role.sql](../backend/src/main/resources/db/migration/V7__add_app_user_role.sql) | Adds required AppUser.app_role, ENUM('USER','ADMIN'), default USER. |

## Business entity inventory

Java class names below are within the corresponding database's `model` package.
MongoDB has 13 document classes because Rating is embedded. Neo4j has 13 business
node types plus Rating as a relationship; its additional Casting node represents
an association, not a fifteenth business entity.

| SQL entity / MySQL JPA class | MongoDB class and collection | Neo4j model and stored label/type |
| --- | --- | --- |
| `AppUser` | `UserDocument` in `users` | `UserNode`: `User` |
| `Movie` | `MovieDocument` in `movies` | `MovieNode`: `Movie` |
| `Person` | `PersonDocument` in `people` | `PersonNode`: `Person` |
| `Genre` | `GenreDocument` in `genres` | `GenreNode`: `Genre` |
| `Country` | `CountryDocument` in `countries` | `CountryNode`: `Country` |
| `Language` | `LanguageDocument` in `languages` | `LanguageNode`: `Language` |
| `ProductionCompany` | `ProductionCompanyDocument` in `production_companies` | `ProductionCompanyNode`: `ProductionCompany` |
| `Franchise` | `FranchiseDocument` in `franchises` | `FranchiseNode`: `Franchise` |
| `Review` | `ReviewDocument` in `reviews` | `ReviewNode`: `Review` |
| `Rating` | `MovieDocument.EmbeddedRating` in `movies.ratings[]` | `RatingRelationship`: `User-[:RATED]->Movie` |
| `MovieCharacter` | `MovieCharacterDocument` in `movie_characters` | `MovieCharacterNode`: `MovieCharacter` |
| `Watchlist` | `WatchlistDocument` in `watchlists` | `WatchlistNode`: `Watchlist` |
| `Award` | `AwardDocument` in `awards` | `AwardNode`: `Award` |
| `AwardNomination` | `AwardNominationDocument` in `award_nominations` | `AwardNominationNode`: `AwardNomination` |

Independent entities remain independently representable even when unused by a
movie. Person and character names are not unique in SQL. Nomination has its own
numeric ID; SQL does not declare a unique award/category/year/nominee tuple.

## Complete attribute mapping

Every SQL column appears once below. `[]` means an element of a collection.
A path through a related object preserves the referenced entity's original
numeric ID. An enclosing movie/watchlist supplies the source ID for its embedded
associations; those IDs need not be repeated inside every embedded object.

The nullability column is the **SQL contract**, not proof of NoSQL enforcement.
SQL primary-key columns are required even where V1 relies on PRIMARY KEY to
make them non-null. NoSQL reference-type fields can currently also contain null
where SQL forbids it; validation remains work for the persistence owners.
Optional graph references are represented by an absent relationship.

### AppUser

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `user_id` | `INT`; no | `AppUser.userId` | `UserDocument.userId` | `UserNode.userId` |
| `username` | `VARCHAR(50)`; no | `AppUser.username` | `UserDocument.username` | `UserNode.username` |
| `email` | `VARCHAR(150)`; no | `AppUser.email` | `UserDocument.email` | `UserNode.email` |
| `password_hash` | `VARCHAR(255)`; no | `AppUser.passwordHash` | `UserDocument.passwordHash` | `UserNode.passwordHash` |
| `created_at` | `DATETIME`; no | `AppUser.createdAt` | `UserDocument.createdAt` | `UserNode.createdAt` |
| `is_active` | `BOOLEAN`; no | `AppUser.active` | `UserDocument.active` | `UserNode.active` |
| `app_role` | `ENUM`; no | `AppUser.role` | `UserDocument.role` | `UserNode.role` |

### Movie

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `movie_id` | `INT`; no | `Movie.movieId` | `MovieDocument.movieId` | `MovieNode.movieId` |
| `title` | `VARCHAR(200)`; no | `Movie.title` | `MovieDocument.title` | `MovieNode.title` |
| `original_title` | `VARCHAR(200)`; yes | `Movie.originalTitle` | `MovieDocument.originalTitle` | `MovieNode.originalTitle` |
| `description` | `TEXT`; yes | `Movie.description` | `MovieDocument.description` | `MovieNode.description` |
| `release_date` | `DATE`; yes | `Movie.releaseDate` | `MovieDocument.releaseDate` | `MovieNode.releaseDate` |
| `runtime_minutes` | `INT`; yes | `Movie.runtimeMinutes` | `MovieDocument.runtimeMinutes` | `MovieNode.runtimeMinutes` |
| `age_rating` | `VARCHAR(10)`; yes | `Movie.ageRating` | `MovieDocument.ageRating` | `MovieNode.ageRating` |
| `budget` | `DECIMAL(15,2)`; yes | `Movie.budget` | `MovieDocument.budget` | `MovieNode.budgetCents` |
| `revenue` | `DECIMAL(15,2)`; yes | `Movie.revenue` | `MovieDocument.revenue` | `MovieNode.revenueCents` |
| `franchise_id` | `INT`; yes | `Movie.franchise.franchiseId` | `MovieDocument.franchiseId` | `MovieNode.franchise.franchiseId` |

### Person

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `person_id` | `INT`; no | `Person.personId` | `PersonDocument.personId` | `PersonNode.personId` |
| `first_name` | `VARCHAR(100)`; no | `Person.firstName` | `PersonDocument.firstName` | `PersonNode.firstName` |
| `last_name` | `VARCHAR(100)`; yes | `Person.lastName` | `PersonDocument.lastName` | `PersonNode.lastName` |
| `birth_date` | `DATE`; yes | `Person.birthDate` | `PersonDocument.birthDate` | `PersonNode.birthDate` |
| `death_date` | `DATE`; yes | `Person.deathDate` | `PersonDocument.deathDate` | `PersonNode.deathDate` |
| `biography` | `TEXT`; yes | `Person.biography` | `PersonDocument.biography` | `PersonNode.biography` |

### Genre

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `genre_id` | `INT`; no | `Genre.genreId` | `GenreDocument.genreId` | `GenreNode.genreId` |
| `name` | `VARCHAR(50)`; no | `Genre.name` | `GenreDocument.name` | `GenreNode.name` |
| `description` | `VARCHAR(255)`; yes | `Genre.description` | `GenreDocument.description` | `GenreNode.description` |

### Country

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `country_id` | `INT`; no | `Country.countryId` | `CountryDocument.countryId` | `CountryNode.countryId` |
| `name` | `VARCHAR(100)`; no | `Country.name` | `CountryDocument.name` | `CountryNode.name` |
| `country_code` | `CHAR(2)`; no | `Country.countryCode` | `CountryDocument.countryCode` | `CountryNode.countryCode` |

### Language

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `language_id` | `INT`; no | `Language.languageId` | `LanguageDocument.languageId` | `LanguageNode.languageId` |
| `name` | `VARCHAR(100)`; no | `Language.name` | `LanguageDocument.name` | `LanguageNode.name` |
| `language_code` | `VARCHAR(10)`; no | `Language.languageCode` | `LanguageDocument.languageCode` | `LanguageNode.languageCode` |

### ProductionCompany

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `company_id` | `INT`; no | `ProductionCompany.companyId` | `ProductionCompanyDocument.companyId` | `ProductionCompanyNode.companyId` |
| `name` | `VARCHAR(150)`; no | `ProductionCompany.name` | `ProductionCompanyDocument.name` | `ProductionCompanyNode.name` |
| `founded_year` | `INT`; yes | `ProductionCompany.foundedYear` | `ProductionCompanyDocument.foundedYear` | `ProductionCompanyNode.foundedYear` |
| `country_id` | `INT`; yes | `ProductionCompany.country.countryId` | `ProductionCompanyDocument.countryId` | `ProductionCompanyNode.country.countryId` |

### Franchise

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `franchise_id` | `INT`; no | `Franchise.franchiseId` | `FranchiseDocument.franchiseId` | `FranchiseNode.franchiseId` |
| `name` | `VARCHAR(150)`; no | `Franchise.name` | `FranchiseDocument.name` | `FranchiseNode.name` |
| `description` | `TEXT`; yes | `Franchise.description` | `FranchiseDocument.description` | `FranchiseNode.description` |

### Review

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `review_id` | `INT`; no | `Review.reviewId` | `ReviewDocument.reviewId` | `ReviewNode.reviewId` |
| `user_id` | `INT`; no | `Review.user.userId` | `ReviewDocument.userId` | `ReviewNode.user.userId` |
| `movie_id` | `INT`; no | `Review.movie.movieId` | `ReviewDocument.movieId` | `ReviewNode.movie.movieId` |
| `title` | `VARCHAR(150)`; yes | `Review.title` | `ReviewDocument.title` | `ReviewNode.title` |
| `review_text` | `TEXT`; no | `Review.reviewText` | `ReviewDocument.reviewText` | `ReviewNode.reviewText` |
| `created_at` | `DATETIME`; no | `Review.createdAt` | `ReviewDocument.createdAt` | `ReviewNode.createdAt` |
| `updated_at` | `DATETIME`; yes | `Review.updatedAt` | `ReviewDocument.updatedAt` | `ReviewNode.updatedAt` |
| `contains_spoilers` | `BOOLEAN`; no | `Review.containsSpoilers` | `ReviewDocument.containsSpoilers` | `ReviewNode.containsSpoilers` |

### Rating

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `rating_id` | `INT`; no | `Rating.ratingId` | `MovieDocument.ratings[].ratingId` | `UserNode.ratings[].ratingId` |
| `user_id` | `INT`; no | `Rating.user.userId` | `MovieDocument.ratings[].userId` | `UserNode.userId` |
| `movie_id` | `INT`; no | `Rating.movie.movieId` | `MovieDocument.movieId` | `UserNode.ratings[].movie.movieId` |
| `score` | `DECIMAL(3,1)`; no | `Rating.score` | `MovieDocument.ratings[].score` | `UserNode.ratings[].score` |
| `created_at` | `DATETIME`; no | `Rating.createdAt` | `MovieDocument.ratings[].createdAt` | `UserNode.ratings[].createdAt` |

### MovieCharacter

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `character_id` | `INT`; no | `MovieCharacter.characterId` | `MovieCharacterDocument.characterId` | `MovieCharacterNode.characterId` |
| `name` | `VARCHAR(150)`; no | `MovieCharacter.name` | `MovieCharacterDocument.name` | `MovieCharacterNode.name` |
| `description` | `TEXT`; yes | `MovieCharacter.description` | `MovieCharacterDocument.description` | `MovieCharacterNode.description` |

### Watchlist

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `watchlist_id` | `INT`; no | `Watchlist.watchlistId` | `WatchlistDocument.watchlistId` | `WatchlistNode.watchlistId` |
| `user_id` | `INT`; no | `Watchlist.user.userId` | `WatchlistDocument.userId` | `WatchlistNode.user.userId` |
| `name` | `VARCHAR(100)`; no | `Watchlist.name` | `WatchlistDocument.name` | `WatchlistNode.name` |
| `description` | `VARCHAR(255)`; yes | `Watchlist.description` | `WatchlistDocument.description` | `WatchlistNode.description` |
| `is_public` | `BOOLEAN`; no | `Watchlist.isPublic` | `WatchlistDocument.isPublic` | `WatchlistNode.isPublic` |
| `created_at` | `DATETIME`; no | `Watchlist.createdAt` | `WatchlistDocument.createdAt` | `WatchlistNode.createdAt` |

### Award

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `award_id` | `INT`; no | `Award.awardId` | `AwardDocument.awardId` | `AwardNode.awardId` |
| `name` | `VARCHAR(150)`; no | `Award.name` | `AwardDocument.name` | `AwardNode.name` |
| `organization` | `VARCHAR(150)`; yes | `Award.organization` | `AwardDocument.organization` | `AwardNode.organization` |
| `country_id` | `INT`; yes | `Award.country.countryId` | `AwardDocument.countryId` | `AwardNode.country.countryId` |

### AwardNomination

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `nomination_id` | `INT`; no | `AwardNomination.nominationId` | `AwardNominationDocument.nominationId` | `AwardNominationNode.nominationId` |
| `award_id` | `INT`; no | `AwardNomination.award.awardId` | `AwardNominationDocument.awardId` | `AwardNominationNode.award.awardId` |
| `movie_id` | `INT`; yes | `AwardNomination.movie.movieId` | `AwardNominationDocument.movieId` | `AwardNominationNode.movie.movieId` |
| `person_id` | `INT`; yes | `AwardNomination.person.personId` | `AwardNominationDocument.personId` | `AwardNominationNode.person.personId` |
| `category` | `VARCHAR(150)`; no | `AwardNomination.category` | `AwardNominationDocument.category` | `AwardNominationNode.category` |
| `award_year` | `INT`; no | `AwardNomination.awardYear` | `AwardNominationDocument.awardYear` | `AwardNominationNode.awardYear` |
| `is_winner` | `BOOLEAN`; no | `AwardNomination.winner` | `AwardNominationDocument.winner` | `AwardNominationNode.winner` |

### MovieGenre

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `movie_id` | `INT`; no | `MovieGenre.id.movieId` | `MovieDocument.movieId` | `MovieNode.movieId` |
| `genre_id` | `INT`; no | `MovieGenre.id.genreId` | `MovieDocument.genreIds[]` | `MovieNode.genres[].genreId` |

### MoviePerson

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `movie_id` | `INT`; no | `MoviePerson.id.movieId` | `MovieDocument.movieId` | `MovieNode.movieId` |
| `person_id` | `INT`; no | `MoviePerson.id.personId` | `MovieDocument.credits[].personId` | `MovieNode.credits[].person.personId` |
| `role_type` | `ENUM`; no | `MoviePerson.id.roleType` | `MovieDocument.credits[].roleType` | `MovieNode.credits[].roleType` |

### MovieCharacterCasting

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `movie_id` | `INT`; no | `MovieCharacterCasting.id.movieId` | `MovieDocument.movieId` | `CastingNode.movie.movieId` |
| `character_id` | `INT`; no | `MovieCharacterCasting.id.characterId` | `MovieDocument.castings[].characterId` | `CastingNode.character.characterId` |
| `person_id` | `INT`; no | `MovieCharacterCasting.id.personId` | `MovieDocument.castings[].personId` | `CastingNode.person.personId` |
| `billing_order` | `INT`; yes | `MovieCharacterCasting.billingOrder` | `MovieDocument.castings[].billingOrder` | `CastingNode.billingOrder` |

### MovieProductionCompany

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `movie_id` | `INT`; no | `MovieProductionCompany.id.movieId` | `MovieDocument.movieId` | `MovieNode.movieId` |
| `company_id` | `INT`; no | `MovieProductionCompany.id.companyId` | `MovieDocument.productionCompanyIds[]` | `MovieNode.productionCompanies[].companyId` |

### MovieCountry

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `movie_id` | `INT`; no | `MovieCountry.id.movieId` | `MovieDocument.movieId` | `MovieNode.movieId` |
| `country_id` | `INT`; no | `MovieCountry.id.countryId` | `MovieDocument.countryIds[]` | `MovieNode.countries[].countryId` |

### MovieLanguage

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `movie_id` | `INT`; no | `MovieLanguage.id.movieId` | `MovieDocument.movieId` | `MovieNode.movieId` |
| `language_id` | `INT`; no | `MovieLanguage.id.languageId` | `MovieDocument.languages[].languageId` | `MovieNode.languages[].language.languageId` |
| `is_original_language` | `BOOLEAN`; no | `MovieLanguage.originalLanguage` | `MovieDocument.languages[].isOriginalLanguage` | `MovieNode.languages[].isOriginalLanguage` |

### MovieRelation

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `movie_id` | `INT`; no | `MovieRelation.id.movieId` | `MovieDocument.movieId` | `MovieNode.movieId` |
| `related_movie_id` | `INT`; no | `MovieRelation.id.relatedMovieId` | `MovieDocument.relatedMovies[].relatedMovieId` | `MovieNode.sequelOf[].movieId / prequelOf / remakeOf / spinOffOf` |
| `relation_type` | `ENUM`; no | `MovieRelation.id.relationType` | `MovieDocument.relatedMovies[].relationType` | `Edge type: SEQUEL_OF / PREQUEL_OF / REMAKE_OF / SPIN_OFF_OF` |

### WatchlistMovie

| SQL column | SQL type; nullable? | MySQL JPA path | MongoDB path | Neo4j path |
| --- | --- | --- | --- | --- |
| `watchlist_id` | `INT`; no | `WatchlistMovie.id.watchlistId` | `WatchlistDocument.watchlistId` | `WatchlistNode.watchlistId` |
| `movie_id` | `INT`; no | `WatchlistMovie.id.movieId` | `WatchlistDocument.movies[].movieId` | `WatchlistNode.movies[].movie.movieId` |
| `added_at` | `DATETIME`; no | `WatchlistMovie.addedAt` | `WatchlistDocument.movies[].addedAt` | `WatchlistNode.movies[].addedAt` |

For MovieRelation, the Neo4j target ID is found through the corresponding
`MovieNode.sequelOf`, `prequelOf`, `remakeOf` or `spinOffOf` collection.
The relationship type carries SQL's `relation_type`; there is no additional
relation-type scalar property on the target movie.

## Association cardinalities and identity

All eight SQL association tables have many-to-many participation. Casting is
specifically a ternary association: each casting row has exactly one movie,
character and person. Participation in an association is optional for an entity
unless an explicit foreign key on that entity says otherwise.

These are required identity rules. Collections and mapped Java references alone
do not enforce them in NoSQL.

| SQL association | MongoDB representation | Neo4j representation | SQL identity / relationship properties |
| --- | --- | --- | --- |
| MovieGenre | MovieDocument.genreIds[]; genre names retained separately for compatibility | Movie-[:HAS_GENRE]->Genre | (movie_id, genre_id); no additional properties |
| MoviePerson | MovieDocument.credits[] / EmbeddedCredit | Movie-[:HAS_CREDIT {roleType}]->Person / MoviePersonRelationship | (movie_id, person_id, role_type); one person may have multiple roles |
| MovieCharacterCasting | MovieDocument.castings[] / EmbeddedCasting | Casting-[:CAST_IN]->Movie; Casting-[:AS_CHARACTER]->MovieCharacter; Casting-[:PLAYED_BY]->Person | (movie_id, character_id, person_id); nullable billingOrder on the casting object/node |
| MovieProductionCompany | MovieDocument.productionCompanyIds[] | Movie-[:PRODUCED_BY]->ProductionCompany | (movie_id, company_id) |
| MovieCountry | MovieDocument.countryIds[] | Movie-[:HAS_COUNTRY]->Country | (movie_id, country_id) |
| MovieLanguage | MovieDocument.languages[] / EmbeddedLanguage | Movie-[:HAS_LANGUAGE {isOriginalLanguage}]->Language / MovieLanguageRelationship | (movie_id, language_id); isOriginalLanguage is required, default false |
| MovieRelation | MovieDocument.relatedMovies[] / EmbeddedMovieRelation | Movie-[:SEQUEL_OF / PREQUEL_OF / REMAKE_OF / SPIN_OFF_OF]->Movie | (movie_id, related_movie_id, relation_type); directed; source must differ from target |
| WatchlistMovie | WatchlistDocument.movies[] / EmbeddedMovie | Watchlist-[:CONTAINS {addedAt}]->Movie / WatchlistMovieRelationship | (watchlist_id, movie_id); required addedAt |

Additional foreign-key relationships belong to the business entities themselves:

| SQL reference(s) | MongoDB field(s) | Neo4j edge(s) | Cardinality / identity rule |
| --- | --- | --- | --- |
| Movie.franchise_id | MovieDocument.franchiseId | Movie-[:IN_FRANCHISE]->Franchise | A movie has 0..1 franchise; a franchise has 0..many movies |
| ProductionCompany.country_id | ProductionCompanyDocument.countryId | ProductionCompany-[:IN_COUNTRY]->Country | A company has 0..1 country; a country has 0..many companies |
| Award.country_id | AwardDocument.countryId | Award-[:IN_COUNTRY]->Country | An award has 0..1 country; a country has 0..many awards |
| Review.user_id, movie_id | ReviewDocument.userId, movieId | User-[:WROTE]->Review-[:REVIEWS]->Movie | Exactly one author and movie per review; unique (user_id, movie_id) |
| Rating.user_id, movie_id | MovieDocument.ratings[].userId and enclosing movieId | User-[:RATED {ratingId, score, createdAt}]->Movie | Exactly one user and movie per rating; unique (user_id, movie_id), plus globally unique rating_id |
| Watchlist.user_id | WatchlistDocument.userId | User-[:OWNS]->Watchlist | Exactly one owner per watchlist; unique (user_id, name); a user may own many |
| AwardNomination.award_id | AwardNominationDocument.awardId | AwardNomination-[:NOMINATED_FOR]->Award | Exactly one award; an award may have many nominations |
| AwardNomination.movie_id | AwardNominationDocument.movieId | AwardNomination-[:NOMINATED_MOVIE]->Movie | 0..1 movie per nomination |
| AwardNomination.person_id | AwardNominationDocument.personId | AwardNomination-[:NOMINATED_PERSON]->Person | 0..1 person per nomination; at least one of movie/person is required; both are allowed |

The nomination requirement is inclusive OR, not exclusive OR. Languages are not
restricted to exactly one original language: V1 permits zero, one or multiple
languages flagged original. Watchlist membership has a timestamp but no explicit
position column.

### Exact enumeration and direction rules

| SQL value set | MongoDB | Neo4j |
| --- | --- | --- |
| Crew: DIRECTOR, WRITER, PRODUCER, COMPOSER, CINEMATOGRAPHER | MovieDocument.MoviePersonRole in EmbeddedCredit.roleType | MoviePersonRelationship.MoviePersonRole in HAS_CREDIT.roleType |
| Movie relation: SEQUEL, PREQUEL, REMAKE, SPIN_OFF | MovieDocument.MovieRelationType in EmbeddedMovieRelation.relationType | SEQUEL_OF, PREQUEL_OF, REMAKE_OF, SPIN_OFF_OF edge types respectively |
| User role: USER, ADMIN | UserDocument.role String | UserNode.role String |

MySQL uses `MoviePersonRole` and `MovieRelationType` enums; AppUser.role is a
String mapped to V7's enum column. ACTOR is not a crew enum value: actors are
represented by casting.

The V2 row `(2, 1, 'SEQUEL')` maps to
`(:Movie {movieId: 2})-[:SEQUEL_OF]->(:Movie {movieId: 1})`.
Do not automatically add the inverse PREQUEL_OF edge: that would add a SQL row
that was not present in the source.

## Modeling decisions and representation limits

### IDs and association keys

All original SQL entity IDs remain Java `Integer` values. MongoDB's String
`id` maps to internal `_id` and is separate from the numeric domain ID. Numeric
Neo4j node properties are application-assigned `@Id` values.

Rating retains SQL `rating_id` as `EmbeddedRating.ratingId` or
`RatingRelationship.ratingId`. Neo4j's generated relationship `Long id` is a
storage identifier, not the original rating ID. The other relationship-property
classes also have generated Long storage IDs; their domain identity is still
the SQL tuple in the association table.

Casting has no SQL surrogate ID. `CastingNode` uses a String `castingId` in the
form `movieId:characterId:personId`, and its convenience constructor derives
that key from the three original numeric IDs. Its no-argument constructor and
mutable setters do not enforce consistency between the key and the endpoints.
Import/write paths must validate that consistency and create a new association
when an endpoint changes.

MongoDB's `id_sequences` and Neo4j's `IdSequence` are storage infrastructure,
not business entities. Existing movie/user creation uses numeric allocators.
Allocation for other entities, including Neo4j relationship-based ratings, and
post-import sequence advancement still need integration. Mongo's allocator
accepts a supplied imported maximum; the existing Neo4j allocator scans node
properties, not rating relationships.

### Embedding and compatibility

MongoDB embeds compact movie associations and ratings, while shared entities
remain independent documents. Reviews and watchlists are independent documents
with numeric references. No `@DBRef` resolution or foreign-key enforcement is
implied by those integers.

`MovieDocument.genres` remains a list of names because the existing repository
filters it. `genreIds` preserves SQL membership identity, while `genres`
documents preserve full genre records. The intended canonical membership is
`genreIds`; no synchronization or backfill currently keeps all three aligned.
Genre renames, deletion, import and association edits must maintain the name
projection used by the API.

The two-argument `EmbeddedRating(userId, score)` constructor remains available.
Legacy ratings without ratingId/createdAt and legacy users without createdAt
can still be read, but missing history is not thereby recovered. New association
collections initialize empty; this is backward-compatible Java materialization,
not evidence that old records have been migrated.

Neo4j keeps existing labels and HAS_GENRE, IN_FRANCHISE and RATED relationships.
ReviewNode maps WROTE as incoming; WatchlistNode maps OWNS as incoming. UserNode
does not add outgoing review/watchlist collections, limiting changes to its
existing authentication aggregate. MovieNode.castings maps CAST_IN as incoming,
and CastingNode.movie maps the same edge as outgoing.

Relationship-property objects preserve separate credits to the same person.
Neither a Java Set of these mutable objects nor a MongoDB List enforces SQL
composite uniqueness. Pairwise actor/movie and actor/character links would lose
casting information; the dedicated ternary association avoids that loss.

### Scalar types, money and rating precision

| SQL type | MySQL Java mapping | MongoDB Java / storage | Neo4j Java / storage |
| --- | --- | --- | --- |
| INT IDs, years, runtime, billing order | Integer | Integer / BSON integer | Integer / Neo4j integer |
| VARCHAR, CHAR, TEXT | String | String / BSON string | String / Neo4j string |
| BOOLEAN | Boolean | Boolean / BSON boolean | Boolean / Neo4j boolean |
| DATE | LocalDate | LocalDate / BSON date via converters | LocalDate / native date |
| DATETIME | LocalDateTime | LocalDateTime / BSON date via converters | LocalDateTime / native local datetime |
| DECIMAL(15,2) budget/revenue | BigDecimal | BigDecimal explicitly mapped to Decimal128 | Long integer cents, budgetCents/revenueCents |
| DECIMAL(3,1) rating score | BigDecimal | BigDecimal explicitly mapped to Decimal128 | Double floating point, score |

Neo4j money conversion is `amount = cents / 100`; the SQL maximum
`9999999999999.99` fits in Long cents as `999999999999999`.
Both monetary nulls remain null. Importers must convert exactly, without
intermediate floating-point arithmetic or silent rounding.

Neo4j's existing Double score is preserved for repository compatibility.
It does not provide SQL decimal arithmetic: decimal tenths are not all exactly
representable in binary, and aggregate results may differ. The models preserve
a score field, but exact cross-database numeric equivalence is not proven.
Decimal128 alone also does not enforce SQL range or scale. Existing average
queries must be tested for rounding and precision, not just DTO shape.

### Dates, timestamps, nulls and defaults

SQL DATE is a calendar date; DATETIME has no timezone. LocalDateTime in the
models does not imply UTC. Neo4j retains date/local-datetime semantics.

MongoDB BSON dates are instants with millisecond precision. The current project
does not configure an explicit UTC date converter. With the installed default
Spring Data conversions, the audit observed:

| JVM default timezone | LocalDate input | Stored BSON date instant |
| --- | --- | --- |
| UTC | 1972-03-24 | 1972-03-24T00:00:00Z |
| Europe/Copenhagen | 1972-03-24 | 1972-03-23T23:00:00Z |

The previous claim that dates always use midnight UTC was incorrect. A
consistent conversion policy across application instances and importers, plus
timezone/DST round-trip tests, remains required. V1 DATETIME has second
precision, which BSON milliseconds can represent; timezone interpretation is
the unresolved issue for these SQL timestamps.

Optional strings, numeric values, dates and references use nullable Java types.
MongoDB may omit null fields; Neo4j represents null scalar properties and
optional links by absence. The current SQL model does not distinguish an absent
field from null. Do not replace nullable budget/revenue, dates, review title,
updatedAt or optional nominee references with zero, empty strings or fabricated
dates.

Required SQL defaults are:

| SQL field(s) | SQL default |
| --- | --- |
| AppUser.created_at; Review.created_at; Rating.created_at; Watchlist.created_at; WatchlistMovie.added_at | CURRENT_TIMESTAMP |
| AppUser.is_active | true |
| AppUser.app_role | USER |
| Review.contains_spoilers; Watchlist.is_public; AwardNomination.is_winner; MovieLanguage.is_original_language | false |

These defaults are SQL behavior, not automatically supplied by NoSQL model
fields. Existing NoSQL registration sets role USER and active true but does
**not** populate createdAt; MySQL registration relies on the SQL timestamp
default. Other new NoSQL entity/association write operations do not yet exist.
Import must preserve source timestamps and explicit values. Backfilling an
unknown historical timestamp with now would not restore the source history.

## Integrity: declared rules versus runtime enforcement

### Existing declarations

MySQL V1/V7 declare primary keys, foreign keys, unique constraints, checks and
defaults. The MySQL profile uses Hibernate schema validation rather than schema
generation. JPA annotations and successful compilation do not prove that the
live schema has applied every migration or that all runtime behavior matches.

MongoDB annotations declare:

- Unique numeric IDs on all 13 independent document types.
- Unique username, email, and sparse normalized email on users.
- Unique genre, country, language, company, franchise and award names.
- Unique country/language codes.
- Unique Review(userId, movieId) and Watchlist(userId, name).
- Existing movie title/title-release-date and genre-name indexes, review movie
  lookup, and nomination movie/person lookups.

The MongoDB profile enables automatic index creation. Actual collection/index
existence was not checked. There is no declared unique embedded ratingId or
per-movie rating userId constraint, no array composite-key enforcement, and no
collection validator implementing SQL nullability/checks. A unique multikey
index must not be assumed to reject duplicate values inside one document.

The Neo4j startup runner requests uniqueness for Movie.movieId, Genre.genreId,
Genre.name, Franchise.franchiseId, User.userId, User.email,
User.emailNormalized, User.username and IdSequence.name. It requests indexes on
Movie.title and Movie.releaseDate. It does **not** request uniqueness for the
new node IDs, Casting.castingId, Franchise.name, new reference names/codes,
ratingId or the SQL composite keys. `@Id` is mapping metadata; it does not
install a database constraint. No live constraint inspection was performed.

### Rules still requiring persistence/integration work

| SQL rule | Required work outside domain model completion |
| --- | --- |
| Required fields, string lengths, CHAR(2) country codes, boolean/default values and valid roles | Add validation and persistence defaults without changing imported source values; reject invalid raw writes where applicable. |
| runtime_minutes > 0; budget/revenue >= 0 | Enforce optional-value checks and DECIMAL(15,2) range/scale. |
| death_date >= birth_date when both are supplied | Validate person dates. |
| founded_year 1800..2100; award_year 1900..2100 | Validate years. |
| score 1.0..10.0 with one decimal place | Validate scale/range and agree exact conversion/aggregate comparison for Neo4j Double. |
| billing_order null or positive | Validate casting metadata. |
| At least one nomination movie/person reference | Validate inclusive OR and reference existence. |
| All SQL unique entity fields and composite keys | Complete database declarations and concurrency-safe writes; do not invent extra uniqueness for people, characters or nominations. |
| Foreign keys and relationship cardinalities | Reject nonexistent IDs, prevent multiple owners/single-reference edges, and require all three casting endpoints. |
| MovieRelation has distinct source/target | Reject self-links; preserve direction and type; prevent duplicate tuples. |
| String equality and uniqueness | Agree matching collation/case rules. SQL uses database collation; MongoDB indexes/Neo4j string constraints have no configured matching SQL collation here. emailNormalized covers only one specific concern. |
| Historical identity and timestamps | Import/backfill from a trustworthy source; report unrecoverable values instead of silently fabricating them. |

### Delete semantics required by V1

| Deleted entity | Required dependent action |
| --- | --- |
| AppUser | Delete their reviews and ratings; delete their watchlists and those lists' movie entries. Deactivation is a separate operation and does not cascade. |
| Movie | Delete reviews, ratings, nominations, genre/crew/casting/company/country/language links, both incoming and outgoing movie relations, and watchlist entries. Shared reference entities survive. |
| Person | Delete their crew credits, castings and nominations. A nomination also linked to a movie is still deleted. |
| MovieCharacter | Delete associated castings. |
| Genre | Delete movie-genre memberships; synchronize MongoDB's retained genre-name projection. |
| Country | Delete movie-country memberships; set company/award country references to null. |
| Language | Delete movie-language memberships. |
| ProductionCompany | Delete movie-company memberships. |
| Franchise | Set movie franchise references to null. |
| Watchlist | Delete its movie entries. |
| Award | Delete its nominations. |
| Review, Rating, AwardNomination | Delete that record/relationship; there are no further dependent tables declared. |

Current MongoDB movie deletion removes the movie document and its embedded
data, but not independent reviews/nominations/watchlist entries or references
from other movies. Current Neo4j movie deletion uses DETACH DELETE on the movie:
it removes attached edges but leaves dependent Review, Casting and
AwardNomination nodes. These paths do not yet reproduce SQL cascades.

V5 review timestamp updates and V6 daily watchlist cleanup also need NoSQL
implementations. The cleanup criterion is a rating by the watchlist owner,
not merely a review or a rating by another user. Verify MySQL's event scheduler
rather than assuming the event declaration runs.

## Persistence handoff to other group members

The current shared repository contracts cover movie CRUD/listing, genre
filtering, rating summaries, user registration/lookups/deactivation and database
health. They do not expose complete management of every domain entity.

| Workstream | Existing support | Remaining work |
| --- | --- | --- |
| Repository/backend | Database-specific adapters; movie/user ID allocation; targeted MongoDB/Neo4j movie updates | CRUD/queries and association writes for the completed models; preserve source IDs/nulls/timestamps, hydrate complete aggregates, enforce identities, and implement cascades. Model-only completion does not require a repository redesign. |
| Authentication/user persistence | USER role and active status set during NoSQL registration; upstream controller/service separation reconciled so AuthService uses the shared UserRepository for every database profile | Populate creation time for new users and preserve imported time; verify deactivation does not erase partially loaded relationships. No authentication logic was changed by the original model work. |
| Import/migration | Models can represent original IDs and all source columns | Implement opt-in, repeatable import/upsert and full export comparison; preserve all associations and standalone entities; reconcile old genre names and missing rating IDs/timestamps; advance ID sequences. |
| Schema/integrity owners | MongoDB index annotations and a partial Neo4j constraint runner | Complete constraints/validation, inspect applied indexes, reconcile string matching, and test concurrent duplicate writes. Coordinate privileges needed for schema and data operations with the security owner. |
| Lifecycle owner | SQL review trigger and watchlist event | Implement/verify NoSQL timestamp maintenance, daily cleanup, and all delete/nullification rules. |
| Integration-test owner | Committed MySQL movie/authentication integration tests from upstream, reconciled with the shared repositories and explicit MySQL profiles; database-free authentication service regression tests | Extend coverage with import/export comparisons, association/cascade/cardinality/constraint/concurrency tests, timezone/DST tests and precision/aggregate comparisons across all profiles. MySQL test availability does not establish NoSQL equivalence. |

The existing MongoDB/Neo4j movie update paths modify only the four editable
scalar fields; their statements do not replace relationships. This source
inspection does not prove concurrent or database-backed update preservation.
Neo4j user deactivation still saves an entity loaded by a custom query that
returns only the user node; its existing RATED relationships need a preservation
regression test before complete operation equivalence is claimed.

V3/V4 rating summary and genre operations already have NoSQL adapter methods.
They remain subject to integration checks: empty-rating null versus zero,
one-decimal HALF_UP results for detail/average endpoints, unrounded overview
precision, counts, filtering, ordering and null handling. Existing summary DTOs
do not expose all domain relationships, which is intentional API compatibility.

## Final verification evidence and limits

The Phase D audit performed these checks against the committed models:

| Check | Result / scope |
| --- | --- |
| Exhaustive SQL coverage | 22 tables, 94 columns, exactly one mapping row per column; all JPA Column/JoinColumn/EmbeddedId column names matched the SQL inventory. |
| Model field/type paths | 284 paths/type checks passed, including all four typed Neo4j film-relation target collections. The edge-type encoding was checked separately in Neo4j metadata. |
| MongoDB mapping | All 13 document types initialized and round-tripped through MappingMongoConverter. Checked Decimal128, IDs, nullable data, timestamps, embedded properties, multiple roles/castings, nomination variants and legacy compact ratings. |
| Neo4j mapping | All 14 node types (including Casting) and four relationship-property types initialized. Synthetic driver records hydrated all eight associations, casting cycles, multiple roles, nomination variants, legacy ratings, dates and timestamps. |
| Date policy | Default MongoDB LocalDate conversion differed between UTC and Europe/Copenhagen as shown above; UTC consistency is not configured or proven. |
| Backend compile | Maven 3.9.16 with Temurin Java 26.0.2.1: `mvn -B -ntp -f backend/pom.xml -DskipTests compile` completed with BUILD SUCCESS. |
| Live database equivalence | Not verified: no live schema/index inspection, database writes, constraint/cascade tests, import/export comparison or cross-profile API integration tests were run. |

No missing entity, association, SQL attribute or relationship-property **model
mapping** was found. No Java model files were changed in Phase D.

Remaining inconsistencies are operational or representational: Neo4j Double
rating precision, MongoDB timezone-dependent date conversion, unsynchronized
genre IDs/names, missing NoSQL registration timestamps/default enforcement,
legacy missing values, incomplete constraints and lifecycle operations, and
unenforced casting-key consistency. They must not be described as solved merely
because fields now exist.

Neo4j's generated Long relationship IDs follow the existing project convention.
Spring Data Neo4j warns that these internal numeric IDs are deprecated. They
remain separate from domain IDs; changing that convention is outside this
documentation phase.

The original model verification harnesses ran from a temporary directory and
were not added to the repository. The subsequently integrated backend tests
are committed source files; see the integration-test handoff above. The
historical Phase D results in this section describe the pre-merge audit.
Compilation and database-free mapping checks establish source
coverage and converter behavior, not equality of persisted databases. Full
equivalence requires the outstanding integration work and evidence above.
