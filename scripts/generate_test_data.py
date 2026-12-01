"""Generate immutable V10 CSV fixtures and matching Flyway SQL offline."""

from pathlib import Path
import argparse
import csv
import hashlib
import random
from datetime import date

rng = random.Random(42)

rows = {}
columns_by_table = {}
refs = {}
lookups = {}

primary_keys = {
    'Person': 'person_id',
    'AppUser': 'user_id',
    'ProductionCompany': 'company_id',
    'Franchise': 'franchise_id',
    'Movie': 'movie_id',
    'MovieCharacter': 'character_id',
    'Watchlist': 'watchlist_id'
}


class Ref(str):
    pass


def add(table, columns, values, key=None):
    cols = columns.split()

    if key:
        cols = ['fixture_id'] + cols
        values = [len(rows.get(table, [])) + 1] + values
        refs['@seed_' + key] = (table, values[0])

    columns_by_table[table] = cols
    rows.setdefault(table, []).append(values)

    if key:
        return Ref('@seed_' + key)


def lookup(table, key, column, value):
    token = Ref(f'lookup:{table}:{value}')
    lookups[token] = (table, key, column, value)
    return token


regions = [
    ('Denmark', 'da', 'Danish'),
    ('United States', 'en', 'English'),
    ('United Kingdom', 'en', 'English'),
    ('France', 'fr', 'French')
]

first = [
    'Anna', 'Noah', 'Clara', 'Elias', 'Maya',
    'Oscar', 'Sofia', 'Leo', 'Nora', 'Julian',
    'Eva', 'Theo', 'Alice', 'Louis', 'Emma',
    'Hugo', 'Mila', 'Felix', 'Laura', 'Victor'
]

last = [
    'Bennett', 'Moreau', 'Larsen', 'Reed', 'Morgan',
    'Dubois', 'Hansen', 'Foster', 'Blake', 'Martin',
    'Ellis', 'Stone', 'Laurent', 'Brooks', 'Wells',
    'Parker', 'Jensen', 'Cole', 'Hayes', 'Miller'
]

names = [(a, b) for a in first for b in last]
rng.shuffle(names)

people = []

for i, (a, b) in enumerate(names[:300]):
    people.append(
        add(
            'Person',
            'first_name last_name birth_date biography',
            [
                a,
                b,
                f'{rng.randint(1950, 1985)}-'
                f'{rng.randint(1, 12):02d}-'
                f'{rng.randint(1, 28):02d}',
                'Fictional film industry professional.'
            ],
            f'p{i}'
        )
    )

users = []

for i, (a, b) in enumerate(names[300:400]):
    username = f'seed11_{a.lower()}_{b.lower()}'

    users.append(
        add(
            'AppUser',
            'username email password_hash is_active',
            [
                username,
                username + '@example.invalid',
                '!disabled-seed-account',
                False
            ],
            f'u{i}'
        )
    )

companies = []

for i in range(100):
    a, b = names[i]
    country, _, _ = regions[i % 4]

    companies.append(
        add(
            'ProductionCompany',
            'name founded_year country_id',
            [
                f'{a} {b} Pictures (Seed)',
                rng.randint(1920, 1989),
                lookup('Country', 'country_id', 'name', country)
            ],
            f'co{i}'
        )
    )

adjectives = [
    'Silent', 'Northern', 'Hidden', 'Golden',
    'Last', 'Lost', 'Midnight', 'Winter',
    'Blue', 'Distant'
]

nouns = [
    'Harbor', 'Signal', 'Garden', 'Horizon',
    'River', 'Station', 'Island', 'Road',
    'Echo', 'City'
]

premises = {
    'Drama': 'A family confronts a long-buried secret.',
    'Crime': 'An investigator follows a trail of missing evidence.',
    'Science Fiction': 'A crew discovers an unexpected signal.',
    'Thriller': 'A witness races to uncover the truth.',
    'Comedy': 'An unlikely team navigates a series of misunderstandings.'
}

movies = []

for i, (a, b) in enumerate(
    (a, b) for a in adjectives for b in nouns
):
    title = f'{a} {b}'
    genre = list(premises)[i % 5]
    country, lang, langname = regions[i % 4]

    franchise = add(
        'Franchise',
        'name description',
        [
            title + ' (Seed Series)',
            f'Fictional {genre.lower()} film series.'
        ],
        f'f{i}'
    )

    previous = None

    for part in range(2):
        j = i * 2 + part
        year = 2000 + i % 20 + part * 2

        movie = add(
            'Movie',
            'title original_title description release_date '
            'runtime_minutes age_rating budget revenue franchise_id',
            [
                title + (' II' if part else '') + ' (Seed)',
                None,
                premises[genre] if not part else
                'The protagonists face the consequences of their earlier choices.',
                str(date(year, 1 + i % 12, 1 + i % 27)),
                rng.randint(85, 155),
                '15' if genre in ('Crime', 'Thriller') else '12',
                rng.randint(2, 30) * 1000000,
                rng.randint(1, 90) * 1000000,
                franchise
            ],
            f'm{j}'
        )

        movies.append(movie)

        add(
            'MovieGenre',
            'movie_id genre_id',
            [
                movie,
                lookup('Genre', 'genre_id', 'name', genre)
            ]
        )

        add(
            'MovieCountry',
            'movie_id country_id',
            [
                movie,
                lookup('Country', 'country_id', 'name', country)
            ]
        )

        add(
            'MovieLanguage',
            'movie_id language_id is_original_language',
            [
                movie,
                lookup('Language', 'language_id', 'language_code', lang),
                True
            ]
        )

        add(
            'MovieProductionCompany',
            'movie_id company_id',
            [movie, companies[i]]
        )

        for k, role in enumerate([
            'DIRECTOR', 'WRITER', 'COMPOSER'
        ]):
            add(
                'MoviePerson',
                'movie_id person_id role_type',
                [
                    movie,
                    people[(i * 3 + k) % 300],
                    role
                ]
            )

        for k in range(2):
            aa, bb = names[(i * 2 + k) % 300]

            if not part:
                character = add(
                    'MovieCharacter',
                    'name description',
                    [
                        f'{aa} {bb}',
                        f'Fictional character in {title}.'
                    ],
                    f'ch{j}_{k}'
                )
            else:
                character = Ref(f'@seed_ch{j - 1}_{k}')

            add(
                'MovieCharacterCasting',
                'movie_id character_id person_id billing_order',
                [
                    movie,
                    character,
                    people[(i * 2 + k + 100) % 300],
                    k + 1
                ]
            )

        if previous is not None:
            add(
                'MovieRelation',
                'movie_id related_movie_id relation_type',
                [movie, previous, 'SEQUEL']
            )

        previous = movie

        if part == 0:
            award = lookup(
                'Award',
                'award_id',
                'name',
                'Academy Awards'
            )

            add(
                'AwardNomination',
                'award_id movie_id person_id category award_year is_winner',
                [
                    award,
                    movie,
                    None,
                    'Best Picture',
                    year + 1,
                    False
                ]
            )

            add(
                'AwardNomination',
                'award_id movie_id person_id category award_year is_winner',
                [
                    award,
                    movie,
                    people[i * 3],
                    'Best Director',
                    year + 1,
                    False
                ]
            )

reviews = [
    (
        'Strong performances',
        'The performances made the central conflict convincing.',
        8.0
    ),
    (
        'Mixed feelings',
        'The premise was interesting, but the pacing felt uneven.',
        6.0
    ),
    (
        'Memorable atmosphere',
        'The cinematography and score worked particularly well.',
        9.0
    ),
    (
        'Not quite there',
        'The ending felt rushed despite a promising setup.',
        4.5
    )
]

for i, user in enumerate(users):
    selected = rng.sample(movies, 5)

    for k, movie in enumerate(selected):
        title, body, score = rng.choice(reviews)

        add(
            'Rating',
            'user_id movie_id score',
            [user, movie, score]
        )

        if k < 3:
            add(
                'Review',
                'user_id movie_id title review_text contains_spoilers',
                [user, movie, title, body, False]
            )

    wl = add(
        'Watchlist',
        'user_id name description is_public',
        [
            user,
            'Weekend watchlist',
            'Films to watch next.',
            i % 3 == 0
        ],
        f'w{i}'
    )

    for movie in rng.sample(movies, 5):
        add(
            'WatchlistMovie',
            'watchlist_id movie_id',
            [wl, movie]
        )


ORDER = [
    'Person',
    'AppUser',
    'ProductionCompany',
    'Franchise',
    'Movie',
    'MovieCharacter',
    'Watchlist',
    'MovieGenre',
    'MovieCountry',
    'MovieLanguage',
    'MovieProductionCompany',
    'MoviePerson',
    'MovieCharacterCasting',
    'MovieRelation',
    'AwardNomination',
    'Rating',
    'Review',
    'WatchlistMovie'
]


def encode(value):
    if value is None:
        return '__NULL__'

    if isinstance(value, bool):
        return int(value)

    if isinstance(value, Ref):
        if value in refs:
            return refs[value][1]

        return lookups[value][3]

    return value


def expression(table, column, index):
    field = f's.{column}'

    if column == 'fixture_id':
        return (
            f'@base_{table} + CAST({field} AS UNSIGNED)'
        )

    examples = [
        row[index]
        for row in rows[table]
        if row[index] is not None
    ]

    if examples and isinstance(examples[0], Ref):
        sample = examples[0]

        if sample in refs:
            parent = refs[sample][0]

            return (
                f"@base_{parent} + "
                f"CAST(NULLIF({field}, '__NULL__') AS UNSIGNED)"
            )

        target, pk, natural, _ = lookups[sample]

        return (
            '(\n'
            f'        SELECT {target}.{pk}\n'
            f'        FROM {target}\n'
            f'        WHERE {target}.{natural} = {field}\n'
            '    )'
        )

    return f"NULLIF({field}, '__NULL__')"


def main():
    parser = argparse.ArgumentParser(description=__doc__)

    parser.add_argument(
        '--resources',
        type=Path,
        default=Path('backend/src/main/resources')
    )

    args = parser.parse_args()

    folder = args.resources / 'db/fixtures/v10'

    migration = (
        args.resources /
        'db/migration/V10__extended_test_data.sql'
    )

    if migration.exists() or folder.exists():
        parser.error(
            'V10 already exists. Never regenerate an '
            'applied migration; create a new version.'
        )

    folder.mkdir(parents=True)
    migration.parent.mkdir(parents=True, exist_ok=True)

    sql = [
        '-- Immutable synthetic demo/test fixture import (seed 42).',
        '-- CSV SHA-256 values below are included in the migration checksum.',
        '-- Do not modify V10 or its fixtures after applying it.',
        ''
    ]

    for table in ORDER:
        cols = columns_by_table[table]
        path = folder / (table + '.csv')

        with path.open('w', encoding='utf-8', newline='') as f:
            writer = csv.writer(f, lineterminator='\n')

            writer.writerow(cols)

            writer.writerows(
                [encode(v) for v in row]
                for row in rows[table]
            )

        checksum = hashlib.sha256(path.read_bytes()).hexdigest()

        sql.append(
            f'-- {table}: {len(rows[table])} rows; '
            f'SHA256 {checksum}'
        )

    sql.extend([
        '',
        'CREATE TEMPORARY TABLE fixture_count_guard (',
        '    valid_count INT NOT NULL CHECK (valid_count = 1)',
        ');',
        '',
        'START TRANSACTION;',
        ''
    ])

    for table in ORDER:
        cols = columns_by_table[table]
        stage = 'fixture_' + table

        sql.append(f'CREATE TEMPORARY TABLE {stage} (')

        sql.append(
            ',\n'.join(f'    {c} TEXT NOT NULL' for c in cols)
        )

        sql.extend([
            ');',
            f"LOAD DATA LOCAL INFILE '/flyway/fixtures/v10/{table}.csv'",
            f'INTO TABLE {stage}',
            'CHARACTER SET utf8mb4',
            "FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '\"' ESCAPED BY '\"'",
            "LINES TERMINATED BY '\\n'",
            'IGNORE 1 LINES',
            '(',
            ',\n'.join(f'    {c}' for c in cols),
            ');',
            'INSERT INTO fixture_count_guard (valid_count)',
            f'SELECT COUNT(*) = {len(rows[table])} FROM {stage};',
            ''
        ])

        if table in primary_keys:
            pk = primary_keys[table]

            sql.append(
                f'SET @base_{table} = '
                f'(SELECT COALESCE(MAX({pk}), 0) FROM {table});'
            )

        target_cols = [
            primary_keys[table] if c == 'fixture_id' else c
            for c in cols
        ]

        sql.extend([
            f'INSERT INTO {table} (',
            ',\n'.join(f'    {c}' for c in target_cols),
            ')',
            'SELECT',
            ',\n'.join(
                f'    {expression(table, c, i)} AS {target_cols[i]}'
                for i, c in enumerate(cols)
            ),
            f'FROM {stage} s;',
            f'DROP TEMPORARY TABLE {stage};',
            ''
        ])

    sql.extend([
        'COMMIT;',
        'DROP TEMPORARY TABLE fixture_count_guard;',
        ''
    ])

    migration.write_text(
        '\n'.join(sql),
        encoding='utf-8',
        newline='\n'
    )

    for table in ORDER:
        print(f'{table}: {len(rows[table])} rows')


if __name__ == '__main__':
    main()