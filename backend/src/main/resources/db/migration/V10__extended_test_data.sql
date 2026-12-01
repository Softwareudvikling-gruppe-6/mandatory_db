-- Immutable synthetic demo/test fixture import (seed 42).
-- CSV SHA-256 values below are included in the migration checksum.
-- Do not modify V10 or its fixtures after applying it.

-- Person: 300 rows; SHA256 ec0cd31f4062a3aea63acbd014eba1f2641c3765c1b01b05d83065fbcd1ef439
-- AppUser: 100 rows; SHA256 312ab468d52af5a9b8c762f74283e362c255f8e58ca76190c39a601e26eceb35
-- ProductionCompany: 100 rows; SHA256 f0225b648b97e1d83865cf2d379ecbf0f3067d0475d5612a1e35fd8bf42fcbe0
-- Franchise: 100 rows; SHA256 80c642d0a21c4bf066ebab3c5c746319e252eaf9d68b0a89aa61155acfc3e449
-- Movie: 200 rows; SHA256 5457566224de9c6264d87d7a5086a9a93dba57e2d1163616ac2af19e2a83eee2
-- MovieCharacter: 200 rows; SHA256 3c46b1d51a7356021c45d41dd3ea53521556a5c9c99d1bd232541d2793b11d19
-- Watchlist: 100 rows; SHA256 766ab60ddccc4f129642a514204c5ab7972893888c7188c23d2ec2fbe9750108
-- MovieGenre: 200 rows; SHA256 45a2a542d525685e8f50704d55c87d3fa2dfba89253c32feba6049c99c849221
-- MovieCountry: 200 rows; SHA256 40ce5a8d1c61fd345c042bde944ebea5e9d869aad3a7f594c3e7ceeb1e17d1ff
-- MovieLanguage: 200 rows; SHA256 42f596ac6a879f9c761453602c3ddaa917325e60131fb823d76298aa19928c57
-- MovieProductionCompany: 200 rows; SHA256 54bf2b69fec5ecd124acdad417c6b1bc3107df179a3133a55fd4b11573e6e921
-- MoviePerson: 600 rows; SHA256 77aa3249baba762bb333ab21090a569f398da47f9f3f4fa132133394ffa57cdc
-- MovieCharacterCasting: 400 rows; SHA256 a4b43b3c63a5b3558deb225c6d2152a826e80d55502daaffeb3aa95807b953f0
-- MovieRelation: 100 rows; SHA256 6e5362ab0ac3bb8e387b50a72073ea42d3950bd02b8da6aae617fd09627d4409
-- AwardNomination: 200 rows; SHA256 1621e36001a6ff016f9ec41d69bc224cedbe130c62690cf1049f523afbfa6f6a
-- Rating: 500 rows; SHA256 9dd96edaff2dd9221f744df4859f0dd67d0bef540ed0be7ce534fc170dc512b3
-- Review: 300 rows; SHA256 e50056b9a34f2254e23ec7a88f9c0b8164da09b0ae82c0874a167f38e3e10997
-- WatchlistMovie: 500 rows; SHA256 507e50191b25f09a0b2adb30c12b1323d3ed4fb19331c15df93abb9875f78be6

CREATE TEMPORARY TABLE fixture_count_guard (
    valid_count INT NOT NULL CHECK (valid_count = 1)
);

START TRANSACTION;

CREATE TEMPORARY TABLE fixture_Person (
    fixture_id TEXT NOT NULL,
    first_name TEXT NOT NULL,
    last_name TEXT NOT NULL,
    birth_date TEXT NOT NULL,
    biography TEXT NOT NULL
);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/Person.csv'
INTO TABLE fixture_Person
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
    fixture_id,
    first_name,
    last_name,
    birth_date,
    biography
);
INSERT INTO fixture_count_guard (valid_count)
SELECT COUNT(*) = 300 FROM fixture_Person;

SET @base_Person = (SELECT COALESCE(MAX(person_id), 0) FROM Person);
INSERT INTO Person (
    person_id,
    first_name,
    last_name,
    birth_date,
    biography
)
SELECT
    @base_Person + CAST(s.fixture_id AS UNSIGNED) AS person_id,
    NULLIF(s.first_name, '__NULL__') AS first_name,
    NULLIF(s.last_name, '__NULL__') AS last_name,
    NULLIF(s.birth_date, '__NULL__') AS birth_date,
    NULLIF(s.biography, '__NULL__') AS biography
FROM fixture_Person s;
DROP TEMPORARY TABLE fixture_Person;

CREATE TEMPORARY TABLE fixture_AppUser (
    fixture_id TEXT NOT NULL,
    username TEXT NOT NULL,
    email TEXT NOT NULL,
    password_hash TEXT NOT NULL,
    is_active TEXT NOT NULL
);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/AppUser.csv'
INTO TABLE fixture_AppUser
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
    fixture_id,
    username,
    email,
    password_hash,
    is_active
);
INSERT INTO fixture_count_guard (valid_count)
SELECT COUNT(*) = 100 FROM fixture_AppUser;

SET @base_AppUser = (SELECT COALESCE(MAX(user_id), 0) FROM AppUser);
INSERT INTO AppUser (
    user_id,
    username,
    email,
    password_hash,
    is_active
)
SELECT
    @base_AppUser + CAST(s.fixture_id AS UNSIGNED) AS user_id,
    NULLIF(s.username, '__NULL__') AS username,
    NULLIF(s.email, '__NULL__') AS email,
    NULLIF(s.password_hash, '__NULL__') AS password_hash,
    NULLIF(s.is_active, '__NULL__') AS is_active
FROM fixture_AppUser s;
DROP TEMPORARY TABLE fixture_AppUser;

CREATE TEMPORARY TABLE fixture_ProductionCompany (
    fixture_id TEXT NOT NULL,
    name TEXT NOT NULL,
    founded_year TEXT NOT NULL,
    country_id TEXT NOT NULL
);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/ProductionCompany.csv'
INTO TABLE fixture_ProductionCompany
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
    fixture_id,
    name,
    founded_year,
    country_id
);
INSERT INTO fixture_count_guard (valid_count)
SELECT COUNT(*) = 100 FROM fixture_ProductionCompany;

SET @base_ProductionCompany = (SELECT COALESCE(MAX(company_id), 0) FROM ProductionCompany);
INSERT INTO ProductionCompany (
    company_id,
    name,
    founded_year,
    country_id
)
SELECT
    @base_ProductionCompany + CAST(s.fixture_id AS UNSIGNED) AS company_id,
    NULLIF(s.name, '__NULL__') AS name,
    NULLIF(s.founded_year, '__NULL__') AS founded_year,
    (
        SELECT Country.country_id
        FROM Country
        WHERE Country.name = s.country_id
    ) AS country_id
FROM fixture_ProductionCompany s;
DROP TEMPORARY TABLE fixture_ProductionCompany;

CREATE TEMPORARY TABLE fixture_Franchise (
    fixture_id TEXT NOT NULL,
    name TEXT NOT NULL,
    description TEXT NOT NULL
);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/Franchise.csv'
INTO TABLE fixture_Franchise
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
    fixture_id,
    name,
    description
);
INSERT INTO fixture_count_guard (valid_count)
SELECT COUNT(*) = 100 FROM fixture_Franchise;

SET @base_Franchise = (SELECT COALESCE(MAX(franchise_id), 0) FROM Franchise);
INSERT INTO Franchise (
    franchise_id,
    name,
    description
)
SELECT
    @base_Franchise + CAST(s.fixture_id AS UNSIGNED) AS franchise_id,
    NULLIF(s.name, '__NULL__') AS name,
    NULLIF(s.description, '__NULL__') AS description
FROM fixture_Franchise s;
DROP TEMPORARY TABLE fixture_Franchise;

CREATE TEMPORARY TABLE fixture_Movie (
    fixture_id TEXT NOT NULL,
    title TEXT NOT NULL,
    original_title TEXT NOT NULL,
    description TEXT NOT NULL,
    release_date TEXT NOT NULL,
    runtime_minutes TEXT NOT NULL,
    age_rating TEXT NOT NULL,
    budget TEXT NOT NULL,
    revenue TEXT NOT NULL,
    franchise_id TEXT NOT NULL
);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/Movie.csv'
INTO TABLE fixture_Movie
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
    fixture_id,
    title,
    original_title,
    description,
    release_date,
    runtime_minutes,
    age_rating,
    budget,
    revenue,
    franchise_id
);
INSERT INTO fixture_count_guard (valid_count)
SELECT COUNT(*) = 200 FROM fixture_Movie;

SET @base_Movie = (SELECT COALESCE(MAX(movie_id), 0) FROM Movie);
INSERT INTO Movie (
    movie_id,
    title,
    original_title,
    description,
    release_date,
    runtime_minutes,
    age_rating,
    budget,
    revenue,
    franchise_id
)
SELECT
    @base_Movie + CAST(s.fixture_id AS UNSIGNED) AS movie_id,
    NULLIF(s.title, '__NULL__') AS title,
    NULLIF(s.original_title, '__NULL__') AS original_title,
    NULLIF(s.description, '__NULL__') AS description,
    NULLIF(s.release_date, '__NULL__') AS release_date,
    NULLIF(s.runtime_minutes, '__NULL__') AS runtime_minutes,
    NULLIF(s.age_rating, '__NULL__') AS age_rating,
    NULLIF(s.budget, '__NULL__') AS budget,
    NULLIF(s.revenue, '__NULL__') AS revenue,
    @base_Franchise + CAST(NULLIF(s.franchise_id, '__NULL__') AS UNSIGNED) AS franchise_id
FROM fixture_Movie s;
DROP TEMPORARY TABLE fixture_Movie;

CREATE TEMPORARY TABLE fixture_MovieCharacter (
    fixture_id TEXT NOT NULL,
    name TEXT NOT NULL,
    description TEXT NOT NULL
);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieCharacter.csv'
INTO TABLE fixture_MovieCharacter
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
    fixture_id,
    name,
    description
);
INSERT INTO fixture_count_guard (valid_count)
SELECT COUNT(*) = 200 FROM fixture_MovieCharacter;

SET @base_MovieCharacter = (SELECT COALESCE(MAX(character_id), 0) FROM MovieCharacter);
INSERT INTO MovieCharacter (
    character_id,
    name,
    description
)
SELECT
    @base_MovieCharacter + CAST(s.fixture_id AS UNSIGNED) AS character_id,
    NULLIF(s.name, '__NULL__') AS name,
    NULLIF(s.description, '__NULL__') AS description
FROM fixture_MovieCharacter s;
DROP TEMPORARY TABLE fixture_MovieCharacter;

CREATE TEMPORARY TABLE fixture_Watchlist (
    fixture_id TEXT NOT NULL,
    user_id TEXT NOT NULL,
    name TEXT NOT NULL,
    description TEXT NOT NULL,
    is_public TEXT NOT NULL
);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/Watchlist.csv'
INTO TABLE fixture_Watchlist
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
    fixture_id,
    user_id,
    name,
    description,
    is_public
);
INSERT INTO fixture_count_guard (valid_count)
SELECT COUNT(*) = 100 FROM fixture_Watchlist;

SET @base_Watchlist = (SELECT COALESCE(MAX(watchlist_id), 0) FROM Watchlist);
INSERT INTO Watchlist (
    watchlist_id,
    user_id,
    name,
    description,
    is_public
)
SELECT
    @base_Watchlist + CAST(s.fixture_id AS UNSIGNED) AS watchlist_id,
    @base_AppUser + CAST(NULLIF(s.user_id, '__NULL__') AS UNSIGNED) AS user_id,
    NULLIF(s.name, '__NULL__') AS name,
    NULLIF(s.description, '__NULL__') AS description,
    NULLIF(s.is_public, '__NULL__') AS is_public
FROM fixture_Watchlist s;
DROP TEMPORARY TABLE fixture_Watchlist;

CREATE TEMPORARY TABLE fixture_MovieGenre (
    movie_id TEXT NOT NULL,
    genre_id TEXT NOT NULL
);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieGenre.csv'
INTO TABLE fixture_MovieGenre
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
    movie_id,
    genre_id
);
INSERT INTO fixture_count_guard (valid_count)
SELECT COUNT(*) = 200 FROM fixture_MovieGenre;

INSERT INTO MovieGenre (
    movie_id,
    genre_id
)
SELECT
    @base_Movie + CAST(NULLIF(s.movie_id, '__NULL__') AS UNSIGNED) AS movie_id,
    (
        SELECT Genre.genre_id
        FROM Genre
        WHERE Genre.name = s.genre_id
    ) AS genre_id
FROM fixture_MovieGenre s;
DROP TEMPORARY TABLE fixture_MovieGenre;

CREATE TEMPORARY TABLE fixture_MovieCountry (
    movie_id TEXT NOT NULL,
    country_id TEXT NOT NULL
);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieCountry.csv'
INTO TABLE fixture_MovieCountry
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
    movie_id,
    country_id
);
INSERT INTO fixture_count_guard (valid_count)
SELECT COUNT(*) = 200 FROM fixture_MovieCountry;

INSERT INTO MovieCountry (
    movie_id,
    country_id
)
SELECT
    @base_Movie + CAST(NULLIF(s.movie_id, '__NULL__') AS UNSIGNED) AS movie_id,
    (
        SELECT Country.country_id
        FROM Country
        WHERE Country.name = s.country_id
    ) AS country_id
FROM fixture_MovieCountry s;
DROP TEMPORARY TABLE fixture_MovieCountry;

CREATE TEMPORARY TABLE fixture_MovieLanguage (
    movie_id TEXT NOT NULL,
    language_id TEXT NOT NULL,
    is_original_language TEXT NOT NULL
);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieLanguage.csv'
INTO TABLE fixture_MovieLanguage
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
    movie_id,
    language_id,
    is_original_language
);
INSERT INTO fixture_count_guard (valid_count)
SELECT COUNT(*) = 200 FROM fixture_MovieLanguage;

INSERT INTO MovieLanguage (
    movie_id,
    language_id,
    is_original_language
)
SELECT
    @base_Movie + CAST(NULLIF(s.movie_id, '__NULL__') AS UNSIGNED) AS movie_id,
    (
        SELECT Language.language_id
        FROM Language
        WHERE Language.language_code = s.language_id
    ) AS language_id,
    NULLIF(s.is_original_language, '__NULL__') AS is_original_language
FROM fixture_MovieLanguage s;
DROP TEMPORARY TABLE fixture_MovieLanguage;

CREATE TEMPORARY TABLE fixture_MovieProductionCompany (
    movie_id TEXT NOT NULL,
    company_id TEXT NOT NULL
);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieProductionCompany.csv'
INTO TABLE fixture_MovieProductionCompany
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
    movie_id,
    company_id
);
INSERT INTO fixture_count_guard (valid_count)
SELECT COUNT(*) = 200 FROM fixture_MovieProductionCompany;

INSERT INTO MovieProductionCompany (
    movie_id,
    company_id
)
SELECT
    @base_Movie + CAST(NULLIF(s.movie_id, '__NULL__') AS UNSIGNED) AS movie_id,
    @base_ProductionCompany + CAST(NULLIF(s.company_id, '__NULL__') AS UNSIGNED) AS company_id
FROM fixture_MovieProductionCompany s;
DROP TEMPORARY TABLE fixture_MovieProductionCompany;

CREATE TEMPORARY TABLE fixture_MoviePerson (
    movie_id TEXT NOT NULL,
    person_id TEXT NOT NULL,
    role_type TEXT NOT NULL
);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MoviePerson.csv'
INTO TABLE fixture_MoviePerson
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
    movie_id,
    person_id,
    role_type
);
INSERT INTO fixture_count_guard (valid_count)
SELECT COUNT(*) = 600 FROM fixture_MoviePerson;

INSERT INTO MoviePerson (
    movie_id,
    person_id,
    role_type
)
SELECT
    @base_Movie + CAST(NULLIF(s.movie_id, '__NULL__') AS UNSIGNED) AS movie_id,
    @base_Person + CAST(NULLIF(s.person_id, '__NULL__') AS UNSIGNED) AS person_id,
    NULLIF(s.role_type, '__NULL__') AS role_type
FROM fixture_MoviePerson s;
DROP TEMPORARY TABLE fixture_MoviePerson;

CREATE TEMPORARY TABLE fixture_MovieCharacterCasting (
    movie_id TEXT NOT NULL,
    character_id TEXT NOT NULL,
    person_id TEXT NOT NULL,
    billing_order TEXT NOT NULL
);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieCharacterCasting.csv'
INTO TABLE fixture_MovieCharacterCasting
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
    movie_id,
    character_id,
    person_id,
    billing_order
);
INSERT INTO fixture_count_guard (valid_count)
SELECT COUNT(*) = 400 FROM fixture_MovieCharacterCasting;

INSERT INTO MovieCharacterCasting (
    movie_id,
    character_id,
    person_id,
    billing_order
)
SELECT
    @base_Movie + CAST(NULLIF(s.movie_id, '__NULL__') AS UNSIGNED) AS movie_id,
    @base_MovieCharacter + CAST(NULLIF(s.character_id, '__NULL__') AS UNSIGNED) AS character_id,
    @base_Person + CAST(NULLIF(s.person_id, '__NULL__') AS UNSIGNED) AS person_id,
    NULLIF(s.billing_order, '__NULL__') AS billing_order
FROM fixture_MovieCharacterCasting s;
DROP TEMPORARY TABLE fixture_MovieCharacterCasting;

CREATE TEMPORARY TABLE fixture_MovieRelation (
    movie_id TEXT NOT NULL,
    related_movie_id TEXT NOT NULL,
    relation_type TEXT NOT NULL
);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieRelation.csv'
INTO TABLE fixture_MovieRelation
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
    movie_id,
    related_movie_id,
    relation_type
);
INSERT INTO fixture_count_guard (valid_count)
SELECT COUNT(*) = 100 FROM fixture_MovieRelation;

INSERT INTO MovieRelation (
    movie_id,
    related_movie_id,
    relation_type
)
SELECT
    @base_Movie + CAST(NULLIF(s.movie_id, '__NULL__') AS UNSIGNED) AS movie_id,
    @base_Movie + CAST(NULLIF(s.related_movie_id, '__NULL__') AS UNSIGNED) AS related_movie_id,
    NULLIF(s.relation_type, '__NULL__') AS relation_type
FROM fixture_MovieRelation s;
DROP TEMPORARY TABLE fixture_MovieRelation;

CREATE TEMPORARY TABLE fixture_AwardNomination (
    award_id TEXT NOT NULL,
    movie_id TEXT NOT NULL,
    person_id TEXT NOT NULL,
    category TEXT NOT NULL,
    award_year TEXT NOT NULL,
    is_winner TEXT NOT NULL
);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/AwardNomination.csv'
INTO TABLE fixture_AwardNomination
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
    award_id,
    movie_id,
    person_id,
    category,
    award_year,
    is_winner
);
INSERT INTO fixture_count_guard (valid_count)
SELECT COUNT(*) = 200 FROM fixture_AwardNomination;

INSERT INTO AwardNomination (
    award_id,
    movie_id,
    person_id,
    category,
    award_year,
    is_winner
)
SELECT
    (
        SELECT Award.award_id
        FROM Award
        WHERE Award.name = s.award_id
    ) AS award_id,
    @base_Movie + CAST(NULLIF(s.movie_id, '__NULL__') AS UNSIGNED) AS movie_id,
    @base_Person + CAST(NULLIF(s.person_id, '__NULL__') AS UNSIGNED) AS person_id,
    NULLIF(s.category, '__NULL__') AS category,
    NULLIF(s.award_year, '__NULL__') AS award_year,
    NULLIF(s.is_winner, '__NULL__') AS is_winner
FROM fixture_AwardNomination s;
DROP TEMPORARY TABLE fixture_AwardNomination;

CREATE TEMPORARY TABLE fixture_Rating (
    user_id TEXT NOT NULL,
    movie_id TEXT NOT NULL,
    score TEXT NOT NULL
);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/Rating.csv'
INTO TABLE fixture_Rating
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
    user_id,
    movie_id,
    score
);
INSERT INTO fixture_count_guard (valid_count)
SELECT COUNT(*) = 500 FROM fixture_Rating;

INSERT INTO Rating (
    user_id,
    movie_id,
    score
)
SELECT
    @base_AppUser + CAST(NULLIF(s.user_id, '__NULL__') AS UNSIGNED) AS user_id,
    @base_Movie + CAST(NULLIF(s.movie_id, '__NULL__') AS UNSIGNED) AS movie_id,
    NULLIF(s.score, '__NULL__') AS score
FROM fixture_Rating s;
DROP TEMPORARY TABLE fixture_Rating;

CREATE TEMPORARY TABLE fixture_Review (
    user_id TEXT NOT NULL,
    movie_id TEXT NOT NULL,
    title TEXT NOT NULL,
    review_text TEXT NOT NULL,
    contains_spoilers TEXT NOT NULL
);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/Review.csv'
INTO TABLE fixture_Review
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
    user_id,
    movie_id,
    title,
    review_text,
    contains_spoilers
);
INSERT INTO fixture_count_guard (valid_count)
SELECT COUNT(*) = 300 FROM fixture_Review;

INSERT INTO Review (
    user_id,
    movie_id,
    title,
    review_text,
    contains_spoilers
)
SELECT
    @base_AppUser + CAST(NULLIF(s.user_id, '__NULL__') AS UNSIGNED) AS user_id,
    @base_Movie + CAST(NULLIF(s.movie_id, '__NULL__') AS UNSIGNED) AS movie_id,
    NULLIF(s.title, '__NULL__') AS title,
    NULLIF(s.review_text, '__NULL__') AS review_text,
    NULLIF(s.contains_spoilers, '__NULL__') AS contains_spoilers
FROM fixture_Review s;
DROP TEMPORARY TABLE fixture_Review;

CREATE TEMPORARY TABLE fixture_WatchlistMovie (
    watchlist_id TEXT NOT NULL,
    movie_id TEXT NOT NULL
);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/WatchlistMovie.csv'
INTO TABLE fixture_WatchlistMovie
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
    watchlist_id,
    movie_id
);
INSERT INTO fixture_count_guard (valid_count)
SELECT COUNT(*) = 500 FROM fixture_WatchlistMovie;

INSERT INTO WatchlistMovie (
    watchlist_id,
    movie_id
)
SELECT
    @base_Watchlist + CAST(NULLIF(s.watchlist_id, '__NULL__') AS UNSIGNED) AS watchlist_id,
    @base_Movie + CAST(NULLIF(s.movie_id, '__NULL__') AS UNSIGNED) AS movie_id
FROM fixture_WatchlistMovie s;
DROP TEMPORARY TABLE fixture_WatchlistMovie;

COMMIT;
DROP TEMPORARY TABLE fixture_count_guard;
