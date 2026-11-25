# MongoDB and Neo4j data model

These names are the project's initial migration contract for points 02 and 09.
Keep changes to imported field names inside each repository adapter and importer.
The public API continues to expose numeric `movieId` and the current DTO fields.
The local Compose service pins MongoDB 7.0.43 and Neo4j 5.26 Community.

## MongoDB

Movies are stored in the `movies` collection. Mongo's `_id` is an internal string
key; `movieId` is a separate unique integer used by the API and imported data.
Each movie contains `title`, `originalTitle`, `description`, `releaseDate`,
`runtimeMinutes`, `ageRating`, `budget`, `revenue`, and `franchiseId`. `genres`
is an embedded array of genre names. `ratings` is an embedded array of objects
with `userId` and decimal `score`. Dates use BSON dates at midnight UTC; money
and rating values use decimal BSON values.

Embedding genre names makes genre filtering a single collection query and avoids
duplicating full genre records. Compact ratings are embedded because movie
details and rating summaries are read with the movie; user identity remains a
reference through `userId`. Full user accounts live in `users`, with numeric
`userId`, unique `username` and `email`, `passwordHash`, `role`, and `active`.
The `id_sequences` collection stores atomic numeric ID counters and is advanced
past imported IDs before allocating a new one.

The model declares unique indexes for `movieId`, `userId`, `username`, and
`email`, a compound title/release-date index, and a multikey genre index.
The MongoDB profile creates these declared indexes at startup.

## Neo4j

The graph uses `Movie`, `Genre`, `Franchise`, `User`, and (when present)
`IdSequence` nodes.
Movies have unique `movieId` plus the same scalar movie properties as the
MongoDB document. The Neo4j properties `budgetCents` and `revenueCents` store
money as integer minor units so values remain exact. Genre links point from
film to genre:

```text
(:Movie)-[:HAS_GENRE]->(:Genre)
```

Movies connect to their shared franchise with `IN_FRANCHISE`. Film-to-film
links use `SEQUEL_OF`, `PREQUEL_OF`, `REMAKE_OF`, and `SPIN_OFF_OF`, so a movie
update can retain these current relational links.

User ratings point from the user to the film. The score and timestamp belong on
the relationship; the numeric user ID stays on the `User` node:

```text
(:User)-[:RATED {score, createdAt}]->(:Movie)
```

Neo4j stores `score` as a floating-point value and `createdAt` as a local
datetime. MongoDB stores the same score as Decimal128 and dates as BSON dates.

This lets genre queries traverse from a genre to its movies and rating queries
traverse from a movie to the users who rated it. Unique constraints protect
movie, genre, user, and ID-sequence keys. Title and release date have indexes
for the current list filters and ordering.
