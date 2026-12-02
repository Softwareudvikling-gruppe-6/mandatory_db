-- Immutable synthetic demo/test fixture import (seed 42).
-- Fixed fixture IDs and lookup IDs are based on V2 seed data.
-- Do not modify V10 or its fixtures after applying it.

-- Person: 300 rows; SHA256 1872fd4feefd7164e96f006c7a338d228f0e76b437f78c5f61364ac85973cf9b
-- AppUser: 100 rows; SHA256 21e0bdd809711c53c5548955551f9a8e4c10d2c443e892222dd35861b737aaf7
-- ProductionCompany: 100 rows; SHA256 eb32878ce53d4bab014f139fe4256a90f39b521f1b831b349e5951119f760232
-- Franchise: 100 rows; SHA256 fb92e62ffd39d3be95432b09491032efe26e323fccb40ccf73fed43d0d8a3ee5
-- Movie: 200 rows; SHA256 7bf82148e293e477e45f46bfa623c961ce9d66b43d2fe4b6ad6690d0ed46c011
-- MovieCharacter: 200 rows; SHA256 d5784770eed4366c69071e425e6fb73d614c206707868955995b69cf7bf12a05
-- Watchlist: 100 rows; SHA256 d9917fe8be42b8e8933199f3928e7e5c540edbf32904dfd2dc203bd8ef2d7d88
-- MovieGenre: 200 rows; SHA256 93f2844727a839040b64b7165d28f11b126b955d720e1f81d8d682ee178ee462
-- MovieCountry: 200 rows; SHA256 483039517d88ca379832b9c5d616b0f4abb93867ae59fec58b660004edee41d5
-- MovieLanguage: 200 rows; SHA256 8ab9cb1d2e59babc3cf84c4e78eec06fffa8909b72878a56061542053368306b
-- MovieProductionCompany: 200 rows; SHA256 e3b23ff194565fc8315751ba740eda304341c3544222c31d0d41a63784e9e3ad
-- MoviePerson: 600 rows; SHA256 c5ab59a0f178147b71fdb24ff6297476b252ca364bcca5cba960ed3b50ae7705
-- MovieCharacterCasting: 400 rows; SHA256 1738d8d8a9b0728e538c4640dae50e377cf992e221c231a9ecb1fd29b718e98d
-- MovieRelation: 100 rows; SHA256 c2730e53f083b000dcb296c3482f884bf2a73897dcf3babf76763ee6b0128c87
-- AwardNomination: 200 rows; SHA256 4e79206b35744867c958130810371a96c321c7027f7d6993643de6f42ac74e71
-- Rating: 500 rows; SHA256 1e80ce0a1ae2ed67fcebece09adcbb785b7648ae4f5260c92d43f84ea3cc8e70
-- Review: 300 rows; SHA256 279212f9648657036798ac6559ae34170bbefd48fc1b894261899f806bca9ef5
-- WatchlistMovie: 500 rows; SHA256 aa5493a9d10e66e1a719115d0bcba4e455b7c1d86d214172e06f607c1da4448d

START TRANSACTION;

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/Person.csv'
INTO TABLE Person
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(person_id, first_name, last_name, birth_date, biography);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/AppUser.csv'
INTO TABLE AppUser
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(user_id, username, email, password_hash, is_active);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/ProductionCompany.csv'
INTO TABLE ProductionCompany
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(company_id, name, founded_year, country_id);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/Franchise.csv'
INTO TABLE Franchise
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(franchise_id, name, description);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/Movie.csv'
INTO TABLE Movie
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(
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
);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieCharacter.csv'
INTO TABLE MovieCharacter
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(character_id, name, description);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/Watchlist.csv'
INTO TABLE Watchlist
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(watchlist_id, user_id, name, description, is_public);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieGenre.csv'
INTO TABLE MovieGenre
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(movie_id, genre_id);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieCountry.csv'
INTO TABLE MovieCountry
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(movie_id, country_id);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieLanguage.csv'
INTO TABLE MovieLanguage
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(movie_id, language_id, is_original_language);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieProductionCompany.csv'
INTO TABLE MovieProductionCompany
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(movie_id, company_id);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MoviePerson.csv'
INTO TABLE MoviePerson
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(movie_id, person_id, role_type);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieCharacterCasting.csv'
INTO TABLE MovieCharacterCasting
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(movie_id, character_id, person_id, billing_order);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/MovieRelation.csv'
INTO TABLE MovieRelation
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(movie_id, related_movie_id, relation_type);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/AwardNomination.csv'
INTO TABLE AwardNomination
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(award_id, movie_id, person_id, category, award_year, is_winner);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/Rating.csv'
INTO TABLE Rating
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(user_id, movie_id, score);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/Review.csv'
INTO TABLE Review
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(user_id, movie_id, title, review_text, contains_spoilers);

LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/WatchlistMovie.csv'
INTO TABLE WatchlistMovie
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' ESCAPED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES
(watchlist_id, movie_id);

COMMIT;
