-- =====================================================
-- TEST DATA
-- =====================================================


-- =====================================================
-- USERS
-- =====================================================

INSERT INTO AppUser (
    username,
    email,
    password_hash
)
VALUES
    ('andreas', 'andreas@example.com', '$2a$10$T4vJk6knU6ifKN5UNCBhyuOjkfNTxRjxQut1sjZUVcocyvCNHQ.CG'),
    ('alice', 'alice@example.com', '$2a$10$KGRBoeCUt5NsR7W6l.O0h.cqgUBVpHIw8uYEer7ml7r0WWR199uXK'),
    ('bob', 'bob@example.com', '$2a$10$CxqXraf/jferS0h.EsIPCeTMc66f6DgLr64mnN8BbyzY3xvChU0gO');


-- =====================================================
-- COUNTRIES
-- =====================================================

INSERT INTO Country (
    name,
    country_code
)
VALUES
    ('Denmark', 'DK'),
    ('United States', 'US'),
    ('United Kingdom', 'GB'),
    ('France', 'FR');


-- =====================================================
-- LANGUAGES
-- =====================================================

INSERT INTO Language (
    name,
    language_code
)
VALUES
    ('Danish', 'da'),
    ('English', 'en'),
    ('French', 'fr');


-- =====================================================
-- GENRES
-- =====================================================

INSERT INTO Genre (
    name,
    description
)
VALUES
    ('Drama', 'Drama films'),
    ('Crime', 'Crime films'),
    ('Science Fiction', 'Science fiction films'),
    ('Thriller', 'Thriller films'),
    ('Comedy', 'Comedy films');


-- =====================================================
-- FRANCHISES
-- =====================================================

INSERT INTO Franchise (
    name,
    description
)
VALUES
    (
        'Blade Runner',
        'Science fiction franchise based around replicants and artificial humans'
    ),
    (
        'The Godfather',
        'Crime film series about the Corleone family'
    );


-- =====================================================
-- MOVIES
-- =====================================================

INSERT INTO Movie (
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
VALUES
    (
        'Blade Runner',
        'Blade Runner',
        'A detective hunts artificial humans known as replicants.',
        '1982-06-25',
        117,
        '15',
        28000000.00,
        41700000.00,
        1
    ),
    (
        'Blade Runner 2049',
        'Blade Runner 2049',
        'A new blade runner uncovers a long-buried secret.',
        '2017-10-06',
        164,
        '15',
        150000000.00,
        267500000.00,
        1
    ),
    (
        'The Godfather',
        'The Godfather',
        'The aging patriarch of an organized crime dynasty transfers control to his son.',
        '1972-03-24',
        175,
        '15',
        6000000.00,
        250000000.00,
        2
    ),
    (
        'The Godfather Part II',
        'The Godfather Part II',
        'The story of the Corleone family continues.',
        '1974-12-20',
        202,
        '15',
        13000000.00,
        48000000.00,
        2
    ),
    (
        'Pulp Fiction',
        'Pulp Fiction',
        'Several interconnected stories from the criminal underworld.',
        '1994-10-14',
        154,
        '18',
        8000000.00,
        213900000.00,
        NULL
    );


-- =====================================================
-- PEOPLE
-- =====================================================

INSERT INTO Person (
    first_name,
    last_name,
    birth_date,
    biography
)
VALUES
    (
        'Ridley',
        'Scott',
        '1937-11-30',
        'British film director.'
    ),
    (
        'Denis',
        'Villeneuve',
        '1967-10-03',
        'Canadian film director.'
    ),
    (
        'Francis Ford',
        'Coppola',
        '1939-04-07',
        'American film director.'
    ),
    (
        'Quentin',
        'Tarantino',
        '1963-03-27',
        'American film director and writer.'
    ),
    (
        'Harrison',
        'Ford',
        '1942-07-13',
        'American actor.'
    ),
    (
        'Ryan',
        'Gosling',
        '1980-11-12',
        'Canadian actor.'
    ),
    (
        'Marlon',
        'Brando',
        '1924-04-03',
        'American actor.'
    ),
    (
        'Al',
        'Pacino',
        '1940-04-25',
        'American actor.'
    ),
    (
        'John',
        'Travolta',
        '1954-02-18',
        'American actor.'
    );


-- =====================================================
-- PRODUCTION COMPANIES
-- =====================================================

INSERT INTO ProductionCompany (
    name,
    founded_year,
    country_id
)
VALUES
    (
        'Warner Bros.',
        1923,
        2
    ),
    (
        'Paramount Pictures',
        1912,
        2
    ),
    (
        'Miramax',
        1979,
        2
    );


-- =====================================================
-- MOVIE GENRES
-- =====================================================

INSERT INTO MovieGenre (
    movie_id,
    genre_id
)
VALUES
    (1, 3),
    (1, 4),

    (2, 3),
    (2, 4),

    (3, 1),
    (3, 2),

    (4, 1),
    (4, 2),

    (5, 1),
    (5, 2);


-- =====================================================
-- MOVIE PERSON
-- Directors / writers etc.
-- =====================================================

INSERT INTO MoviePerson (
    movie_id,
    person_id,
    role_type
)
VALUES
    (1, 1, 'DIRECTOR'),
    (2, 2, 'DIRECTOR'),
    (3, 3, 'DIRECTOR'),
    (4, 3, 'DIRECTOR'),
    (5, 4, 'DIRECTOR'),
    (5, 4, 'WRITER');


-- =====================================================
-- CHARACTERS
-- =====================================================

INSERT INTO MovieCharacter (
    name,
    description
)
VALUES
    (
        'Rick Deckard',
        'Blade runner tasked with hunting replicants.'
    ),
    (
        'Officer K',
        'Blade runner working for the LAPD.'
    ),
    (
        'Vito Corleone',
        'Head of the Corleone crime family.'
    ),
    (
        'Michael Corleone',
        'Son of Vito Corleone.'
    ),
    (
        'Vincent Vega',
        'Hitman working in Los Angeles.'
    );


-- =====================================================
-- CASTING
-- =====================================================

INSERT INTO MovieCharacterCasting (
    movie_id,
    character_id,
    person_id,
    billing_order
)
VALUES
    (1, 1, 5, 1),
    (2, 2, 6, 1),
    (3, 3, 7, 1),
    (3, 4, 8, 2),
    (4, 4, 8, 1),
    (5, 5, 9, 1);


-- =====================================================
-- MOVIE PRODUCTION COMPANIES
-- =====================================================

INSERT INTO MovieProductionCompany (
    movie_id,
    company_id
)
VALUES
    (1, 1),
    (2, 1),
    (3, 2),
    (4, 2),
    (5, 3);


-- =====================================================
-- MOVIE COUNTRIES
-- =====================================================

INSERT INTO MovieCountry (
    movie_id,
    country_id
)
VALUES
    (1, 2),
    (2, 2),
    (3, 2),
    (4, 2),
    (5, 2);


-- =====================================================
-- MOVIE LANGUAGES
-- =====================================================

INSERT INTO MovieLanguage (
    movie_id,
    language_id,
    is_original_language
)
VALUES
    (1, 2, TRUE),
    (2, 2, TRUE),
    (3, 2, TRUE),
    (4, 2, TRUE),
    (5, 2, TRUE);


-- =====================================================
-- MOVIE RELATIONS
-- =====================================================

INSERT INTO MovieRelation (
    movie_id,
    related_movie_id,
    relation_type
)
VALUES
    (2, 1, 'SEQUEL'),
    (4, 3, 'SEQUEL');


-- =====================================================
-- RATINGS
-- =====================================================

INSERT INTO Rating (
    user_id,
    movie_id,
    score
)
VALUES
    (1, 1, 9.0),
    (1, 3, 9.5),
    (1, 5, 8.5),

    (2, 1, 8.5),
    (2, 2, 9.0),
    (2, 3, 10.0),

    (3, 2, 8.0),
    (3, 4, 9.0),
    (3, 5, 9.0);


-- =====================================================
-- REVIEWS
-- =====================================================

INSERT INTO Review (
    user_id,
    movie_id,
    title,
    review_text,
    contains_spoilers
)
VALUES
    (
        1,
        1,
        'Amazing atmosphere',
        'The visual atmosphere and soundtrack are incredible.',
        FALSE
    ),
    (
        2,
        3,
        'A classic',
        'One of the strongest crime films I have seen.',
        FALSE
    ),
    (
        3,
        5,
        'Great dialogue',
        'Fantastic dialogue and memorable characters.',
        FALSE
    );


-- =====================================================
-- WATCHLISTS
-- =====================================================

INSERT INTO Watchlist (
    user_id,
    name,
    description,
    is_public
)
VALUES
    (
        1,
        'Movies I need to watch',
        'Movies I want to watch soon.',
        TRUE
    ),
    (
        2,
        'Favourite movies',
        'My favourite films.',
        TRUE
    );


-- =====================================================
-- WATCHLIST MOVIES
-- =====================================================

INSERT INTO WatchlistMovie (
    watchlist_id,
    movie_id
)
VALUES
    (1, 2),
    (1, 4),

    (2, 1),
    (2, 3),
    (2, 5);


-- =====================================================
-- AWARDS
-- =====================================================

INSERT INTO Award (
    name,
    organization,
    country_id
)
VALUES
    (
        'Academy Awards',
        'Academy of Motion Picture Arts and Sciences',
        2
    );


-- =====================================================
-- AWARD NOMINATIONS
-- =====================================================

INSERT INTO AwardNomination (
    award_id,
    movie_id,
    person_id,
    category,
    award_year,
    is_winner
)
VALUES
    (
        1,
        3,
        NULL,
        'Best Picture',
        1973,
        TRUE
    ),
    (
        1,
        NULL,
        7,
        'Best Actor',
        1973,
        TRUE
    ),
    (
        1,
        NULL,
        8,
        'Best Actor',
        1973,
        FALSE
    );
