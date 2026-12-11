package dk.kea.mandatorydb.service;

import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import java.math.BigDecimal;
import java.util.List;

public final class BatchImportMapper {
    private BatchImportMapper() {
    }

    public static MovieDocument remapMovie(MovieDocument movie, int storedMovieId, BatchImportIds ids) {
        return new MovieDocument(storedMovieId, movie.title(), movie.originalTitle(), movie.description(),
                movie.releaseDate(), movie.runtimeMinutes(), movie.ageRating(), movie.budget(), movie.revenue(),
                movie.franchise(), movie.genres(), movie.countries(), movie.languages(), movie.productionCompanies(),
                remapCast(movie.cast(), ids), remapCrew(movie.crew(), ids), remapRelations(movie.relations(), ids),
                List.of(), List.of(), List.of(),
                new MovieDocument.RatingSummary(0, BigDecimal.ZERO));
    }

    private static List<MovieDocument.CastCredit> remapCast(List<MovieDocument.CastCredit> cast, BatchImportIds ids) {
        if (cast == null) {
            return List.of();
        }
        return cast.stream().map(c -> new MovieDocument.CastCredit(
                new MovieDocument.PersonName(ids.person(c.actor().personId()), c.actor().firstName(), c.actor().lastName()),
                c.character(), c.billingOrder())).toList();
    }

    private static List<MovieDocument.CrewCredit> remapCrew(List<MovieDocument.CrewCredit> crew, BatchImportIds ids) {
        if (crew == null) {
            return List.of();
        }
        return crew.stream().map(c -> new MovieDocument.CrewCredit(
                new MovieDocument.PersonName(ids.person(c.person().personId()), c.person().firstName(),
                        c.person().lastName()),
                c.roleType())).toList();
    }

    private static List<MovieDocument.Relation> remapRelations(List<MovieDocument.Relation> relations, BatchImportIds ids) {
        if (relations == null) {
            return List.of();
        }
        return relations.stream()
                .map(r -> new MovieDocument.Relation(ids.movie(r.relatedMovieId()), r.relationType()))
                .toList();
    }

    private static List<MovieDocument.Nomination> remapMovieNominations(List<MovieDocument.Nomination> awards,
                                                                      BatchImportIds ids) {
        if (awards == null) {
            return List.of();
        }
        return awards.stream().map(n -> new MovieDocument.Nomination(n.nominationId(), ids.award(n.awardId()),
                ids.movie(n.movieId()), ids.person(n.personId()), n.category(), n.awardYear(), n.isWinner(),
                n.awardName())).toList();
    }

    private static List<MovieDocument.Rating> remapRatings(List<MovieDocument.Rating> ratings, BatchImportIds ids) {
        if (ratings == null) {
            return List.of();
        }
        return ratings.stream()
                .map(r -> new MovieDocument.Rating(r.ratingId(), ids.user(r.userId()), r.score(), r.createdAt()))
                .toList();
    }

    private static List<MovieDocument.Review> remapReviews(List<MovieDocument.Review> reviews, BatchImportIds ids) {
        if (reviews == null) {
            return List.of();
        }
        return reviews.stream()
                .map(r -> new MovieDocument.Review(r.reviewId(), ids.user(r.userId()), r.title(), r.reviewText(),
                        r.createdAt(), r.updatedAt(), r.containsSpoilers()))
                .toList();
    }
}