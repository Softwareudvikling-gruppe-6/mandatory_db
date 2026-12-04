# Cross-database domain model mapping

## Scope and provenance

The complete model work originates from `feature-complete-domain-models` at
`7727378`. This selective integration uses main `0a58520` and the unchanged
`MongoModel`, `MongoWriter`, `Neo4jWriter`, and `MySqlReader` as the physical
persistence contract. It does not import the old repository/profile refactor.

V1–V10 contain **23 tables and 101 source columns**: the original 14 business
entities, eight association tables, and the newer MovieAudit table. Rating is an
embedded MongoDB value and a Neo4j relationship; Casting is an additional graph
node representing the ternary association. No source identifier is replaced by a
database-generated document or graph identifier.

The Java model packages are `mongodb.model` and `neo4j.model`. Existing JPA
classes remain in `model`; their constructors, methods, services, repositories,
DTOs and privileges are retained. The additive AppUser role mapping is read-only
for JPA inserts/updates, so the SQL default and existing column grants remain authoritative.

## Migration baseline

| Migration | Contract retained |
| --- | --- |
| V1 | Original 22 tables, keys, constraints, delete rules and franchise association |
| V2 | Original seed data |
| V3 | MovieRatings view, including movies without ratings |
| V4 | Average-rating function and movie/genre procedures |
| V5 | Review update timestamp trigger |
| V6 | Scheduled removal of rated movies from watchlists |
| V7 | AppUser.app_role with default USER |
| V8 | Restricted public views and bounded genre procedure |
| V9 | MovieAudit with BIGINT ID, DATETIME(6), JSON snapshots and transactional triggers |
| V10 | Versioned CSV fixtures and their immutable checksum manifest |

## MongoDB physical format

There are exactly six collections: `movies`, `users`, `people`, `awards`,
`movieAudit`, and `catalogEntries`. The migrator separately tolerates
`id_sequences`; this model integration creates no sequences or collections.

Root IDs are BSON integers mapped through the business ID's `@Id` field.
MovieAudit IDs use Java Long/BSON int64 without passing through floating point.
Catalog keys are strings such as `genre:1`; `type` selects one of `genre`,
`country`, `language`, `franchise`, `productionCompany`, `movieCharacter`,
and `sourceId` retains the SQL integer ID. Catalog values also survive without a movie.

`MongoStorageMapper` explicitly maps the flat catalog shape into typed
`CatalogEntryDocument<T>` views and back. Its value member is an in-memory view,
not an extra persisted field. The six catalog value classes and Review/Watchlist/
AwardNomination are embedded values, not separate collection roots. Use this
mapper rather than an unconfigured MongoTemplate: it preserves ISO date/time
strings, Decimal128 decimals, null fields and the absence of `_class` metadata.

Movies embed full genre/country/language/company/franchise snapshots; crew embeds
person IDs/names and role type; cast embeds actor and character IDs plus optional
billing order. Java `credits`, `castings` and `relatedMovies` bind to stored
`crew`, `cast` and `relations`. AppUser role/active bind to `appRole`/`isActive`;
nomination winner binds to `isWinner`.

Ratings and reviews are mirrored under movies and users. The enclosing root
supplies movieId or userId, respectively; the omitted ID must be reconstructed
from that owner when exporting a complete SQL row. Both copies retain the original
feedback ID, timestamp and all attributes. Users own watchlists; watchlists retain
their own IDs, user IDs and membership addedAt. Awards own all nominations,
including person-only nominations; movies contain copies only when nominated.
Nomination IDs distinguish repeated award/category/year/nominee tuples.

Decimals use BigDecimal/Decimal128, including budget, revenue, scores and
ratingSummary.sum. Dates use YYYY-MM-DD strings. Ordinary local timestamps use
ISO_LOCAL_DATE_TIME; audit changedAt always has six fractional digits, including
zero microseconds. The audit mapper rejects finer precision instead of truncating.
Audit JSON is kept as an opaque string, preserving its original contents.

`MongoModelIndexes.definitions()` describes, but never applies, indexes for the
six collections. IDs rely on _id; genre filtering indexes genres.name. Catalog
uniqueness is scoped by type; MovieCharacter names remain non-unique. Review,
rating and watchlist association uniqueness requires owner-aware write validation,
not an incorrect unique multikey index. These definitions do not claim equivalence
with MySQL collation or enforcement of every SQL constraint.

## Neo4j physical format

The user label is `AppUser`. Other source labels use their SQL table names,
with MovieCharacterCasting represented by `Casting`. Source integer IDs map to
their named properties; internal relationship IDs are separate from ratingId.
Casting's canonical `castingKey` is movieId:characterId:personId (in that order),
exposed by Java castingId. No part of the ternary identity is discarded.

MovieNode's budgetCents/revenueCents bind to budgetMinorUnits/revenueMinorUnits.
`Neo4jStorageValues` converts monetary values exactly using two decimal places
and checked long arithmetic. Native graph dates/local timestamps remain LocalDate/
LocalDateTime; audit timestamps preserve microseconds. Canonical rating scores are
Neo4j doubles; the helper reconstructs SQL's one-decimal BigDecimal without binary
noise. Role and active bind to appRole/isActive; winner binds to isWinner.

Crew is Person → Movie through DIRECTED, WROTE, PRODUCED, COMPOSED_MUSIC_FOR or SHOT.
MovieNode exposes five incoming relationship sets and combines them through
getCredits(); roleType is transient and derived from the relationship type.
There is no generic HAS_CREDIT edge or persisted roleType property. Several roles
for the same person/movie remain distinct. ProductionCompany → Movie also uses
PRODUCED, distinguished by endpoint labels.

Casting links through Person → HAS_CASTING → Casting → IN_MOVIE → Movie and
Casting → AS_CHARACTER → MovieCharacter. Country links on Award/ProductionCompany
use BASED_IN. Optional foreign keys become absent relationships. Audit records keep
movieId as a scalar with no required relationship, including after movie deletion.

## Complete source-column inventory

Each source column appears once below. The table gives canonical stored paths;
embedded owner paths and graph endpoint paths retain foreign key identities.
An independent Flyway/reader contract test checks this 23-table, 101-column baseline.

| SQL table.column | MongoDB stored path | Neo4j stored path |
| --- | --- | --- |
| `AppUser.user_id` | `users._id` | `AppUser.userId` |
| `AppUser.username` | `users.username` | `AppUser.username` |
| `AppUser.email` | `users.email` | `AppUser.email` |
| `AppUser.password_hash` | `users.passwordHash` | `AppUser.passwordHash` |
| `AppUser.created_at` | `users.createdAt` | `AppUser.createdAt` |
| `AppUser.is_active` | `users.isActive` | `AppUser.isActive` |
| `AppUser.app_role` | `users.appRole` | `AppUser.appRole` |
| `Movie.movie_id` | `movies._id` | `Movie.movieId` |
| `Movie.title` | `movies.title` | `Movie.title` |
| `Movie.original_title` | `movies.originalTitle` | `Movie.originalTitle` |
| `Movie.description` | `movies.description` | `Movie.description` |
| `Movie.release_date` | `movies.releaseDate` | `Movie.releaseDate` |
| `Movie.runtime_minutes` | `movies.runtimeMinutes` | `Movie.runtimeMinutes` |
| `Movie.age_rating` | `movies.ageRating` | `Movie.ageRating` |
| `Movie.budget` | `movies.budget` | `Movie.budgetMinorUnits` |
| `Movie.revenue` | `movies.revenue` | `Movie.revenueMinorUnits` |
| `Movie.franchise_id` | `movies.franchise.franchiseId` | `Movie-[:PART_OF]->Franchise.franchiseId` |
| `Genre.genre_id` | `catalogEntries[type=genre].sourceId` | `Genre.genreId` |
| `Genre.name` | `catalogEntries[type=genre].name` | `Genre.name` |
| `Genre.description` | `catalogEntries[type=genre].description` | `Genre.description` |
| `Franchise.franchise_id` | `catalogEntries[type=franchise].sourceId` | `Franchise.franchiseId` |
| `Franchise.name` | `catalogEntries[type=franchise].name` | `Franchise.name` |
| `Franchise.description` | `catalogEntries[type=franchise].description` | `Franchise.description` |
| `MovieGenre.movie_id` | `movies._id` | `Movie.movieId-[:IN_GENRE]->Genre` |
| `MovieGenre.genre_id` | `movies.genres[].genreId` | `Movie-[:IN_GENRE]->Genre.genreId` |
| `Rating.rating_id` | `movies.ratings[].ratingId` | `AppUser-[:RATED {ratingId}]->Movie` |
| `Rating.user_id` | `movies.ratings[].userId` | `AppUser.userId-[:RATED]->Movie` |
| `Rating.movie_id` | `movies._id` | `AppUser-[:RATED]->Movie.movieId` |
| `Rating.score` | `movies.ratings[].score` | `RATED.score` |
| `Rating.created_at` | `movies.ratings[].createdAt` | `RATED.createdAt` |
| `Review.review_id` | `movies.reviews[].reviewId` | `Review.reviewId` |
| `Review.user_id` | `movies.reviews[].userId` | `AppUser.userId-[:WROTE]->Review` |
| `Review.movie_id` | `movies._id` | `Review-[:REVIEWS]->Movie.movieId` |
| `Review.title` | `movies.reviews[].title` | `Review.title` |
| `Review.review_text` | `movies.reviews[].reviewText` | `Review.reviewText` |
| `Review.created_at` | `movies.reviews[].createdAt` | `Review.createdAt` |
| `Review.updated_at` | `movies.reviews[].updatedAt` | `Review.updatedAt` |
| `Review.contains_spoilers` | `movies.reviews[].containsSpoilers` | `Review.containsSpoilers` |
| `Watchlist.watchlist_id` | `users.watchlists[].watchlistId` | `Watchlist.watchlistId` |
| `Watchlist.user_id` | `users.watchlists[].userId` | `AppUser.userId-[:OWNS]->Watchlist` |
| `Watchlist.name` | `users.watchlists[].name` | `Watchlist.name` |
| `Watchlist.description` | `users.watchlists[].description` | `Watchlist.description` |
| `Watchlist.is_public` | `users.watchlists[].isPublic` | `Watchlist.isPublic` |
| `Watchlist.created_at` | `users.watchlists[].createdAt` | `Watchlist.createdAt` |
| `WatchlistMovie.watchlist_id` | `users.watchlists[].watchlistId` | `Watchlist.watchlistId-[:CONTAINS]->Movie` |
| `WatchlistMovie.movie_id` | `users.watchlists[].movies[].movieId` | `Watchlist-[:CONTAINS]->Movie.movieId` |
| `WatchlistMovie.added_at` | `users.watchlists[].movies[].addedAt` | `CONTAINS.addedAt` |
| `MovieRelation.movie_id` | `movies._id` | `Movie.movieId-[:film type]->Movie` |
| `MovieRelation.related_movie_id` | `movies.relations[].relatedMovieId` | `Movie-[:film type]->Movie.movieId` |
| `MovieRelation.relation_type` | `movies.relations[].relationType` | `SEQUEL_TO / PREQUEL_TO / REMAKE_OF / SPIN_OFF_OF` |
| `Country.country_id` | `catalogEntries[type=country].sourceId` | `Country.countryId` |
| `Country.name` | `catalogEntries[type=country].name` | `Country.name` |
| `Country.country_code` | `catalogEntries[type=country].countryCode` | `Country.countryCode` |
| `Language.language_id` | `catalogEntries[type=language].sourceId` | `Language.languageId` |
| `Language.name` | `catalogEntries[type=language].name` | `Language.name` |
| `Language.language_code` | `catalogEntries[type=language].languageCode` | `Language.languageCode` |
| `ProductionCompany.company_id` | `catalogEntries[type=productionCompany].sourceId` | `ProductionCompany.companyId` |
| `ProductionCompany.name` | `catalogEntries[type=productionCompany].name` | `ProductionCompany.name` |
| `ProductionCompany.founded_year` | `catalogEntries[type=productionCompany].foundedYear` | `ProductionCompany.foundedYear` |
| `ProductionCompany.country_id` | `catalogEntries[type=productionCompany].countryId` | `ProductionCompany-[:BASED_IN]->Country.countryId` |
| `MovieCountry.movie_id` | `movies._id` | `Movie.movieId-[:ORIGINATES_FROM]->Country` |
| `MovieCountry.country_id` | `movies.countries[].countryId` | `Movie-[:ORIGINATES_FROM]->Country.countryId` |
| `MovieLanguage.movie_id` | `movies._id` | `Movie.movieId-[:USES_LANGUAGE]->Language` |
| `MovieLanguage.language_id` | `movies.languages[].languageId` | `Movie-[:USES_LANGUAGE]->Language.languageId` |
| `MovieLanguage.is_original_language` | `movies.languages[].isOriginalLanguage` | `USES_LANGUAGE.isOriginalLanguage` |
| `MovieProductionCompany.movie_id` | `movies._id` | `ProductionCompany-[:PRODUCED]->Movie.movieId` |
| `MovieProductionCompany.company_id` | `movies.productionCompanies[].companyId` | `ProductionCompany.companyId-[:PRODUCED]->Movie` |
| `Person.person_id` | `people._id` | `Person.personId` |
| `Person.first_name` | `people.firstName` | `Person.firstName` |
| `Person.last_name` | `people.lastName` | `Person.lastName` |
| `Person.birth_date` | `people.birthDate` | `Person.birthDate` |
| `Person.death_date` | `people.deathDate` | `Person.deathDate` |
| `Person.biography` | `people.biography` | `Person.biography` |
| `MovieCharacter.character_id` | `catalogEntries[type=movieCharacter].sourceId` | `MovieCharacter.characterId` |
| `MovieCharacter.name` | `catalogEntries[type=movieCharacter].name` | `MovieCharacter.name` |
| `MovieCharacter.description` | `catalogEntries[type=movieCharacter].description` | `MovieCharacter.description` |
| `MoviePerson.movie_id` | `movies._id` | `Person-[:crew type]->Movie.movieId` |
| `MoviePerson.person_id` | `movies.crew[].person.personId` | `Person.personId-[:crew type]->Movie` |
| `MoviePerson.role_type` | `movies.crew[].roleType` | `DIRECTED / WROTE / PRODUCED / COMPOSED_MUSIC_FOR / SHOT` |
| `MovieCharacterCasting.movie_id` | `movies._id` | `Casting-[:IN_MOVIE]->Movie.movieId` |
| `MovieCharacterCasting.character_id` | `movies.cast[].character.characterId` | `Casting-[:AS_CHARACTER]->MovieCharacter.characterId` |
| `MovieCharacterCasting.person_id` | `movies.cast[].actor.personId` | `Person.personId-[:HAS_CASTING]->Casting` |
| `MovieCharacterCasting.billing_order` | `movies.cast[].billingOrder` | `Casting.billingOrder` |
| `Award.award_id` | `awards._id` | `Award.awardId` |
| `Award.name` | `awards.name` | `Award.name` |
| `Award.organization` | `awards.organization` | `Award.organization` |
| `Award.country_id` | `awards.countryId` | `Award-[:BASED_IN]->Country.countryId` |
| `AwardNomination.nomination_id` | `awards.nominations[].nominationId` | `AwardNomination.nominationId` |
| `AwardNomination.award_id` | `awards.nominations[].awardId` | `AwardNomination-[:FOR_AWARD]->Award.awardId` |
| `AwardNomination.movie_id` | `awards.nominations[].movieId` | `AwardNomination-[:NOMINATED_MOVIE]->Movie.movieId` |
| `AwardNomination.person_id` | `awards.nominations[].personId` | `AwardNomination-[:NOMINATED_PERSON]->Person.personId` |
| `AwardNomination.category` | `awards.nominations[].category` | `AwardNomination.category` |
| `AwardNomination.award_year` | `awards.nominations[].awardYear` | `AwardNomination.awardYear` |
| `AwardNomination.is_winner` | `awards.nominations[].isWinner` | `AwardNomination.isWinner` |
| `MovieAudit.audit_id` | `movieAudit._id` | `MovieAudit.auditId` |
| `MovieAudit.movie_id` | `movieAudit.movieId` | `MovieAudit.movieId` |
| `MovieAudit.action_type` | `movieAudit.actionType` | `MovieAudit.actionType` |
| `MovieAudit.changed_by` | `movieAudit.changedBy` | `MovieAudit.changedBy` |
| `MovieAudit.changed_at` | `movieAudit.changedAt` | `MovieAudit.changedAt` |
| `MovieAudit.old_data` | `movieAudit.oldDataJson` | `MovieAudit.oldDataJson` |
| `MovieAudit.new_data` | `movieAudit.newDataJson` | `MovieAudit.newDataJson` |

## Reproducible verification

With Java 26 and Maven, run from backend:

```sh
mvn -B -Pmigration-contract -Dtest=DomainModelIsolationTest,MongoMigrationContractTest,Neo4jMigrationContractTest test
```

The profile adds the **actual unchanged migrator sources** to test scope only.
It does not package the migrator into the backend or change the independent
migrator build. Offline tests round-trip every emitted BSON field, inspect real
writer graph-property/edge bindings, compare the reader inventory with Flyway,
exercise nulls/unused catalogs/multiple roles/repeated nominations and check that
the mapping libraries do not import NoSQL Boot auto-configuration.

For containerized checks on Windows:

```powershell
.\scripts\verify-domain-models.ps1 -WithDatabases
```

The script uses a unique Compose project and new disposable storage. It applies
the unchanged Flyway/security setup and runs all existing MySQL integration tests.
It invokes both writers twice against synthetic edge cases and an actual MySQL
snapshot, then reads MongoDB documents and Neo4j entities through these models.
Graph cleanup is restricted to that disposable test namespace. It also builds the
standalone migrator, runs Checkstyle/SQLFluff and verifies fixture checksums.
Optional external OpenRouter testing retains its existing environment gate; the
empty env file supplies no API key. Reports go under backend/target.

## Runtime integration boundary and coordination

This is complete model/storage-contract integration, not NoSQL API activation.
Only Spring Data mapping libraries are added; no NoSQL starters, repository scan,
driver bean, startup index creation, profile switch or database permission change
is introduced. Default MySQL startup remains the existing application.

Coordinate runtime repositories with Mounir: use the same MongoDB target as the
migrator, these field/ID/genre mappings and typed DTOs; preserve MySQL's bounded
queries, transactions and business endpoints. Agree on cascades, review timestamp
updates, watchlist cleanup, validation and mirrored aggregate maintenance before
claiming write parity. Model mappings do not implement those workflows.

Migrators verify an exact snapshot. MongoDB upserts occur before verification and
are not enclosed in a transaction. Neo4j verifies globally inside a transaction;
extra IdSequence or application nodes currently fail its totals. Both writers can
overwrite target edits on rerun. Runtime sequence nodes, normalized email fields,
additional properties and migration lifecycle need a separate coordinated change;
do not weaken current verification or broaden privileges in this integration.
