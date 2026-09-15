-- =====================================================
-- 1. APPUSER
-- Gemmer brugerne i systemet, fx username, email, password
-- og om brugeren er aktiv.
-- =====================================================

CREATE TABLE AppUser (
    user_id INT AUTO_INCREMENT,
    username VARCHAR(50) NOT NULL,
    email VARCHAR(150) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,

    PRIMARY KEY (user_id),

    CONSTRAINT uq_user_username UNIQUE (username),
    CONSTRAINT uq_user_email UNIQUE (email)
);


-- =====================================================
-- 2. MOVIE
-- Gemmer selve filmene, fx titel, beskrivelse, premieredato,
-- spilletid, budget og omsætning.
-- =====================================================

CREATE TABLE Movie (
    movie_id INT AUTO_INCREMENT,
    title VARCHAR(200) NOT NULL,
    original_title VARCHAR(200),
    description TEXT,
    release_date DATE,
    runtime_minutes INT,
    age_rating VARCHAR(10),
    budget DECIMAL(15,2),
    revenue DECIMAL(15,2),

    PRIMARY KEY (movie_id),

    CONSTRAINT chk_movie_runtime
        CHECK (runtime_minutes IS NULL OR runtime_minutes > 0),

    CONSTRAINT chk_movie_budget
        CHECK (budget IS NULL OR budget >= 0),

    CONSTRAINT chk_movie_revenue
        CHECK (revenue IS NULL OR revenue >= 0)
);


-- =====================================================
-- 3. PERSON
-- Gemmer personer som skuespillere, instruktører,
-- manuskriptforfattere osv.
-- =====================================================

CREATE TABLE Person (
    person_id INT AUTO_INCREMENT,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100),
    birth_date DATE,
    death_date DATE,
    biography TEXT,

    PRIMARY KEY (person_id),

    CONSTRAINT chk_person_dates
        CHECK (
            death_date IS NULL
            OR birth_date IS NULL
            OR death_date >= birth_date
        )
);


-- =====================================================
-- 4. GENRE
-- Gemmer genrer som horror, comedy, action osv.
-- =====================================================

CREATE TABLE Genre (
    genre_id INT AUTO_INCREMENT,
    name VARCHAR(50) NOT NULL,
    description VARCHAR(255),

    PRIMARY KEY (genre_id),

    CONSTRAINT uq_genre_name UNIQUE (name)
);


-- =====================================================
-- 5. COUNTRY
-- Gemmer lande, fx Danmark, USA og England.
-- =====================================================

CREATE TABLE Country (
    country_id INT AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    country_code CHAR(2) NOT NULL,

    PRIMARY KEY (country_id),

    CONSTRAINT uq_country_name UNIQUE (name),
    CONSTRAINT uq_country_code UNIQUE (country_code)
);


-- =====================================================
-- 6. LANGUAGE
-- Gemmer sprog, fx dansk, engelsk og fransk.
-- =====================================================

CREATE TABLE Language (
    language_id INT AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    language_code VARCHAR(10) NOT NULL,

    PRIMARY KEY (language_id),

    CONSTRAINT uq_language_name UNIQUE (name),
    CONSTRAINT uq_language_code UNIQUE (language_code)
);


-- =====================================================
-- 7. PRODUCTION COMPANY
-- Gemmer produktionsselskaber, fx Warner Bros. eller Universal.
-- =====================================================

CREATE TABLE ProductionCompany (
    company_id INT AUTO_INCREMENT,
    name VARCHAR(150) NOT NULL,
    founded_year INT,
    country_id INT,

    PRIMARY KEY (company_id),

    CONSTRAINT uq_company_name UNIQUE (name),

    CONSTRAINT chk_company_year
        CHECK (
            founded_year IS NULL
            OR founded_year BETWEEN 1800 AND 2100
        ),

    CONSTRAINT fk_company_country
        FOREIGN KEY (country_id)
        REFERENCES Country(country_id)
        ON DELETE SET NULL
);


-- =====================================================
-- 8. FRANCHISE
-- Gemmer filmserier/universer, fx Harry Potter,
-- Star Wars eller Marvel.
-- =====================================================

CREATE TABLE Franchise (
    franchise_id INT AUTO_INCREMENT,
    name VARCHAR(150) NOT NULL,
    description TEXT,

    PRIMARY KEY (franchise_id),

    CONSTRAINT uq_franchise_name UNIQUE (name)
);


ALTER TABLE Movie
ADD COLUMN franchise_id INT NULL,

ADD CONSTRAINT fk_movie_franchise
    FOREIGN KEY (franchise_id)
    REFERENCES Franchise(franchise_id)
    ON DELETE SET NULL;


-- =====================================================
-- 9. REVIEW
-- Gemmer skrevne anmeldelser fra brugere.
-- =====================================================

CREATE TABLE Review (
    review_id INT AUTO_INCREMENT,
    user_id INT NOT NULL,
    movie_id INT NOT NULL,
    title VARCHAR(150),
    review_text TEXT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME,
    contains_spoilers BOOLEAN NOT NULL DEFAULT FALSE,

    PRIMARY KEY (review_id),

    CONSTRAINT fk_review_user
        FOREIGN KEY (user_id)
        REFERENCES AppUser(user_id)
        ON DELETE CASCADE,

    CONSTRAINT fk_review_movie
        FOREIGN KEY (movie_id)
        REFERENCES Movie(movie_id)
        ON DELETE CASCADE,

    CONSTRAINT uq_review_user_movie
        UNIQUE (user_id, movie_id)
);


-- =====================================================
-- 10. RATING
-- Gemmer brugernes karakterer til film, fx 8/10.
-- =====================================================

CREATE TABLE Rating (
    rating_id INT AUTO_INCREMENT,
    user_id INT NOT NULL,
    movie_id INT NOT NULL,
    score DECIMAL(3,1) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (rating_id),

    CONSTRAINT chk_rating_score
        CHECK (score BETWEEN 1.0 AND 10.0),

    CONSTRAINT fk_rating_user
        FOREIGN KEY (user_id)
        REFERENCES AppUser(user_id)
        ON DELETE CASCADE,

    CONSTRAINT fk_rating_movie
        FOREIGN KEY (movie_id)
        REFERENCES Movie(movie_id)
        ON DELETE CASCADE,

    CONSTRAINT uq_rating_user_movie
        UNIQUE (user_id, movie_id)
);


-- =====================================================
-- 11. MOVIE CHARACTER
-- Gemmer karakterer fra film, fx Batman eller Hermione Granger.
-- =====================================================

CREATE TABLE MovieCharacter (
    character_id INT AUTO_INCREMENT,
    name VARCHAR(150) NOT NULL,
    description TEXT,

    PRIMARY KEY (character_id)
);


-- =====================================================
-- 12. WATCHLIST
-- Gemmer brugerens egne lister med film, de fx vil se senere.
-- =====================================================

CREATE TABLE Watchlist (
    watchlist_id INT AUTO_INCREMENT,
    user_id INT NOT NULL,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(255),
    is_public BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (watchlist_id),

    CONSTRAINT fk_watchlist_user
        FOREIGN KEY (user_id)
        REFERENCES AppUser(user_id)
        ON DELETE CASCADE,

    CONSTRAINT uq_watchlist_user_name
        UNIQUE (user_id, name)
);


-- =====================================================
-- 13. AWARD
-- Gemmer priser/award-shows, fx Oscars eller Golden Globes.
-- =====================================================

CREATE TABLE Award (
    award_id INT AUTO_INCREMENT,
    name VARCHAR(150) NOT NULL,
    organization VARCHAR(150),
    country_id INT,

    PRIMARY KEY (award_id),

    CONSTRAINT uq_award_name UNIQUE (name),

    CONSTRAINT fk_award_country
        FOREIGN KEY (country_id)
        REFERENCES Country(country_id)
        ON DELETE SET NULL
);


-- =====================================================
-- 14. AWARD NOMINATION
-- Gemmer nomineringer og vindere til awards.
-- =====================================================

CREATE TABLE AwardNomination (
    nomination_id INT AUTO_INCREMENT,
    award_id INT NOT NULL,
    movie_id INT,
    person_id INT,
    category VARCHAR(150) NOT NULL,
    award_year INT NOT NULL,
    is_winner BOOLEAN NOT NULL DEFAULT FALSE,

    PRIMARY KEY (nomination_id),

    CONSTRAINT chk_award_year
        CHECK (award_year BETWEEN 1900 AND 2100),

    CONSTRAINT chk_award_nominee
        CHECK (
            movie_id IS NOT NULL
            OR person_id IS NOT NULL
        ),

    CONSTRAINT fk_nomination_award
        FOREIGN KEY (award_id)
        REFERENCES Award(award_id)
        ON DELETE CASCADE,

    CONSTRAINT fk_nomination_movie
        FOREIGN KEY (movie_id)
        REFERENCES Movie(movie_id)
        ON DELETE CASCADE,

    CONSTRAINT fk_nomination_person
        FOREIGN KEY (person_id)
        REFERENCES Person(person_id)
        ON DELETE CASCADE
);


-- =====================================================
-- RELATION TABLES
-- =====================================================


-- =====================================================
-- MOVIE GENRE
-- Kobler film sammen med genrer.
-- =====================================================

CREATE TABLE MovieGenre (
    movie_id INT NOT NULL,
    genre_id INT NOT NULL,

    PRIMARY KEY (movie_id, genre_id),

    CONSTRAINT fk_moviegenre_movie
        FOREIGN KEY (movie_id)
        REFERENCES Movie(movie_id)
        ON DELETE CASCADE,

    CONSTRAINT fk_moviegenre_genre
        FOREIGN KEY (genre_id)
        REFERENCES Genre(genre_id)
        ON DELETE CASCADE
);


-- =====================================================
-- MOVIE PERSON
-- Kobler personer til film og fortæller deres rolle,
-- fx actor eller director.
-- =====================================================

CREATE TABLE MoviePerson (
    movie_id INT NOT NULL,
    person_id INT NOT NULL,

    role_type ENUM(
        'DIRECTOR',
        'WRITER',
        'PRODUCER',
        'COMPOSER',
        'CINEMATOGRAPHER'
    ) NOT NULL,

    PRIMARY KEY (movie_id, person_id, role_type),

    CONSTRAINT fk_movieperson_movie
        FOREIGN KEY (movie_id)
        REFERENCES Movie(movie_id)
        ON DELETE CASCADE,

    CONSTRAINT fk_movieperson_person
        FOREIGN KEY (person_id)
        REFERENCES Person(person_id)
        ON DELETE CASCADE
);


-- =====================================================
-- MOVIE CHARACTER CASTING
-- Kobler en skuespiller til en bestemt karakter
-- i en bestemt film.
-- =====================================================

CREATE TABLE MovieCharacterCasting (
    movie_id INT NOT NULL,
    character_id INT NOT NULL,
    person_id INT NOT NULL,

    billing_order INT,

    PRIMARY KEY (movie_id, character_id, person_id),

    CONSTRAINT chk_billing_order
        CHECK (billing_order IS NULL OR billing_order > 0),

    CONSTRAINT fk_cast_movie
        FOREIGN KEY (movie_id)
        REFERENCES Movie(movie_id)
        ON DELETE CASCADE,

    CONSTRAINT fk_cast_character
        FOREIGN KEY (character_id)
        REFERENCES MovieCharacter(character_id)
        ON DELETE CASCADE,

    CONSTRAINT fk_cast_person
        FOREIGN KEY (person_id)
        REFERENCES Person(person_id)
        ON DELETE CASCADE
);


-- =====================================================
-- MOVIE PRODUCTION COMPANY
-- Kobler film til produktionsselskaber.
-- =====================================================

CREATE TABLE MovieProductionCompany (
    movie_id INT NOT NULL,
    company_id INT NOT NULL,

    PRIMARY KEY (movie_id, company_id),

    CONSTRAINT fk_moviecompany_movie
        FOREIGN KEY (movie_id)
        REFERENCES Movie(movie_id)
        ON DELETE CASCADE,

    CONSTRAINT fk_moviecompany_company
        FOREIGN KEY (company_id)
        REFERENCES ProductionCompany(company_id)
        ON DELETE CASCADE
);


-- =====================================================
-- MOVIE COUNTRY
-- Kobler film til de lande, de kommer fra.
-- =====================================================

CREATE TABLE MovieCountry (
    movie_id INT NOT NULL,
    country_id INT NOT NULL,

    PRIMARY KEY (movie_id, country_id),

    CONSTRAINT fk_moviecountry_movie
        FOREIGN KEY (movie_id)
        REFERENCES Movie(movie_id)
        ON DELETE CASCADE,

    CONSTRAINT fk_moviecountry_country
        FOREIGN KEY (country_id)
        REFERENCES Country(country_id)
        ON DELETE CASCADE
);


-- =====================================================
-- MOVIE LANGUAGE
-- Kobler film til de sprog, de bruger.
-- =====================================================

CREATE TABLE MovieLanguage (
    movie_id INT NOT NULL,
    language_id INT NOT NULL,

    is_original_language BOOLEAN NOT NULL DEFAULT FALSE,

    PRIMARY KEY (movie_id, language_id),

    CONSTRAINT fk_movielanguage_movie
        FOREIGN KEY (movie_id)
        REFERENCES Movie(movie_id)
        ON DELETE CASCADE,

    CONSTRAINT fk_movielanguage_language
        FOREIGN KEY (language_id)
        REFERENCES Language(language_id)
        ON DELETE CASCADE
);


-- =====================================================
-- MOVIE RELATION
-- Kobler film sammen som sequel, prequel, remake eller spin-off.
-- =====================================================

CREATE TABLE MovieRelation (
    movie_id INT NOT NULL,
    related_movie_id INT NOT NULL,

    relation_type ENUM(
        'SEQUEL',
        'PREQUEL',
        'REMAKE',
        'SPIN_OFF'
    ) NOT NULL,

    PRIMARY KEY (
        movie_id,
        related_movie_id,
        relation_type
    ),

    CONSTRAINT chk_movie_relation
        CHECK (movie_id <> related_movie_id),

    CONSTRAINT fk_movierelation_movie
        FOREIGN KEY (movie_id)
        REFERENCES Movie(movie_id)
        ON DELETE CASCADE,

    CONSTRAINT fk_movierelation_related
        FOREIGN KEY (related_movie_id)
        REFERENCES Movie(movie_id)
        ON DELETE CASCADE
);


-- =====================================================
-- WATCHLIST MOVIE
-- Kobler film til en bestemt watchlist.
-- =====================================================

CREATE TABLE WatchlistMovie (
    watchlist_id INT NOT NULL,
    movie_id INT NOT NULL,
    added_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (watchlist_id, movie_id),

    CONSTRAINT fk_watchlistmovie_watchlist
        FOREIGN KEY (watchlist_id)
        REFERENCES Watchlist(watchlist_id)
        ON DELETE CASCADE,

    CONSTRAINT fk_watchlistmovie_movie
        FOREIGN KEY (movie_id)
        REFERENCES Movie(movie_id)
        ON DELETE CASCADE
);


-- =====================================================
-- INDEXES
-- Bruges til at gøre almindelige søgninger hurtigere.
-- =====================================================

CREATE INDEX idx_movie_title
    ON Movie(title);

CREATE INDEX idx_movie_release_date
    ON Movie(release_date);

CREATE INDEX idx_person_name
    ON Person(last_name, first_name);

CREATE INDEX idx_review_movie
    ON Review(movie_id);

CREATE INDEX idx_rating_movie
    ON Rating(movie_id);

CREATE INDEX idx_rating_score
    ON Rating(score);

CREATE INDEX idx_nomination_movie
    ON AwardNomination(movie_id);

CREATE INDEX idx_nomination_person
    ON AwardNomination(person_id);
