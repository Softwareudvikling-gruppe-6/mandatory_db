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

START TRANSACTION;

SET @base_Person = (SELECT COALESCE(MAX(person_id), 0) FROM Person);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/Person.csv'
INTO TABLE Person
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(@fixture_id, first_name, last_name, birth_date, biography)
SET person_id = @base_Person + CAST(@fixture_id AS UNSIGNED);

SET @base_AppUser = (SELECT COALESCE(MAX(user_id), 0) FROM AppUser);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/AppUser.csv'
INTO TABLE AppUser
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(@fixture_id, username, email, password_hash, is_active)
SET user_id = @base_AppUser + CAST(@fixture_id AS UNSIGNED);

SET @base_ProductionCompany = (SELECT COALESCE(MAX(company_id), 0) FROM ProductionCompany);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/ProductionCompany.csv'
INTO TABLE ProductionCompany
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(@fixture_id, name, founded_year, @fixture_country_id)
SET company_id = @base_ProductionCompany + CAST(@fixture_id AS UNSIGNED),
    country_id = (
        SELECT Country.country_id
        FROM Country
        WHERE Country.name = @fixture_country_id
    );

SET @base_Franchise = (SELECT COALESCE(MAX(franchise_id), 0) FROM Franchise);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/Franchise.csv'
INTO TABLE Franchise
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(@fixture_id, name, description)
SET franchise_id = @base_Franchise + CAST(@fixture_id AS UNSIGNED);

SET @base_Movie = (SELECT COALESCE(MAX(movie_id), 0) FROM Movie);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/Movie.csv'
INTO TABLE Movie
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
    @fixture_id,
    title,
    @fixture_original_title,
    description,
    release_date,
    runtime_minutes,
    age_rating,
    budget,
    revenue,
    @fixture_franchise_id
)
SET movie_id = @base_Movie + CAST(@fixture_id AS UNSIGNED),
    original_title = NULLIF(@fixture_original_title, '__NULL__'),
    franchise_id = @base_Franchise + CAST(@fixture_franchise_id AS UNSIGNED);

SET @base_MovieCharacter = (SELECT COALESCE(MAX(character_id), 0) FROM MovieCharacter);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieCharacter.csv'
INTO TABLE MovieCharacter
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(@fixture_id, name, description)
SET character_id = @base_MovieCharacter + CAST(@fixture_id AS UNSIGNED);

SET @base_Watchlist = (SELECT COALESCE(MAX(watchlist_id), 0) FROM Watchlist);
LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/Watchlist.csv'
INTO TABLE Watchlist
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(@fixture_id, @fixture_user_id, name, description, is_public)
SET watchlist_id = @base_Watchlist + CAST(@fixture_id AS UNSIGNED),
    user_id = @base_AppUser + CAST(@fixture_user_id AS UNSIGNED);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieGenre.csv'
INTO TABLE MovieGenre
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(@fixture_movie_id, @fixture_genre_id)
SET movie_id = @base_Movie + CAST(@fixture_movie_id AS UNSIGNED),
    genre_id = (
        SELECT Genre.genre_id
        FROM Genre
        WHERE Genre.name = @fixture_genre_id
    );

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieCountry.csv'
INTO TABLE MovieCountry
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(@fixture_movie_id, @fixture_country_id)
SET movie_id = @base_Movie + CAST(@fixture_movie_id AS UNSIGNED),
    country_id = (
        SELECT Country.country_id
        FROM Country
        WHERE Country.name = @fixture_country_id
    );

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieLanguage.csv'
INTO TABLE MovieLanguage
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(@fixture_movie_id, @fixture_language_id, is_original_language)
SET movie_id = @base_Movie + CAST(@fixture_movie_id AS UNSIGNED),
    language_id = (
        SELECT Language.language_id
        FROM Language
        WHERE Language.language_code = @fixture_language_id
    );

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieProductionCompany.csv'
INTO TABLE MovieProductionCompany
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(@fixture_movie_id, @fixture_company_id)
SET movie_id = @base_Movie + CAST(@fixture_movie_id AS UNSIGNED),
    company_id = @base_ProductionCompany + CAST(@fixture_company_id AS UNSIGNED);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MoviePerson.csv'
INTO TABLE MoviePerson
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(@fixture_movie_id, @fixture_person_id, role_type)
SET movie_id = @base_Movie + CAST(@fixture_movie_id AS UNSIGNED),
    person_id = @base_Person + CAST(@fixture_person_id AS UNSIGNED);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieCharacterCasting.csv'
INTO TABLE MovieCharacterCasting
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(@fixture_movie_id, @fixture_character_id, @fixture_person_id, billing_order)
SET movie_id = @base_Movie + CAST(@fixture_movie_id AS UNSIGNED),
    character_id = @base_MovieCharacter + CAST(@fixture_character_id AS UNSIGNED),
    person_id = @base_Person + CAST(@fixture_person_id AS UNSIGNED);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieRelation.csv'
INTO TABLE MovieRelation
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(@fixture_movie_id, @fixture_related_movie_id, relation_type)
SET movie_id = @base_Movie + CAST(@fixture_movie_id AS UNSIGNED),
    related_movie_id = @base_Movie + CAST(@fixture_related_movie_id AS UNSIGNED);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/AwardNomination.csv'
INTO TABLE AwardNomination
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(@fixture_award_id, @fixture_movie_id, @fixture_person_id, category, award_year, is_winner)
SET award_id = (
        SELECT Award.award_id
        FROM Award
        WHERE Award.name = @fixture_award_id
    ),
    movie_id = @base_Movie + CAST(@fixture_movie_id AS UNSIGNED),
    person_id = @base_Person + CAST(NULLIF(@fixture_person_id, '__NULL__') AS UNSIGNED);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/Rating.csv'
INTO TABLE Rating
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(@fixture_user_id, @fixture_movie_id, score)
SET user_id = @base_AppUser + CAST(@fixture_user_id AS UNSIGNED),
    movie_id = @base_Movie + CAST(@fixture_movie_id AS UNSIGNED);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/Review.csv'
INTO TABLE Review
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(@fixture_user_id, @fixture_movie_id, title, review_text, contains_spoilers)
SET user_id = @base_AppUser + CAST(@fixture_user_id AS UNSIGNED),
    movie_id = @base_Movie + CAST(@fixture_movie_id AS UNSIGNED);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/WatchlistMovie.csv'
INTO TABLE WatchlistMovie
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(@fixture_watchlist_id, @fixture_movie_id)
SET watchlist_id = @base_Watchlist + CAST(@fixture_watchlist_id AS UNSIGNED),
    movie_id = @base_Movie + CAST(@fixture_movie_id AS UNSIGNED);

COMMIT;