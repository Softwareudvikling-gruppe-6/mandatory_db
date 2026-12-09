package dk.kea.mandatorydb.mongodb.model;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * A document in "movies". Everything the movie page shows is embedded, so one read returns it all.
 * Genres, countries, languages, companies and the franchise are copies of catalog entries. Cast and
 * crew copy the person's name and reference the full person in "people" by personId. Ratings,
 * reviews and award nominations are copies that also exist on the user or the award.
 * ratingSummary is kept up to date with every rating, so the average never has to read all ratings.
 * Dates are ISO strings and money is Decimal128, as the migrator stores them.
 */
@Document(collection = "movies", collation = "{ 'locale': 'en', 'strength': 2 }")
public record MovieDocument(
        @Id @Schema(nullable = false) Integer movieId,
        @Schema(minLength = 1, maxLength = 200, nullable = true) String title,
        String originalTitle,
        String description,
        String releaseDate,
        @Schema(minimum = "1", nullable = true) Integer runtimeMinutes,
        String ageRating,
        @Field(targetType = FieldType.DECIMAL128) BigDecimal budget,
        @Field(targetType = FieldType.DECIMAL128) BigDecimal revenue,
        Franchise franchise,
        @ArraySchema(minItems = 1) List<Genre> genres,
        @ArraySchema(minItems = 1) List<Country> countries,
        @ArraySchema(minItems = 1) List<Language> languages,
        @ArraySchema(minItems = 1) List<ProductionCompany> productionCompanies,
        @ArraySchema(minItems = 1) List<CastCredit> cast,
        @ArraySchema(minItems = 1) List<CrewCredit> crew,
        @ArraySchema(minItems = 1) List<Relation> relations,
        @ArraySchema(minItems = 1) List<Nomination> awards,
        @ArraySchema(minItems = 1) List<Rating> ratings,
        @ArraySchema(minItems = 1) List<Review> reviews,
        RatingSummary ratingSummary) {

    public record Franchise(Integer franchiseId, String name, String description) {
    }

    public record Genre(Integer genreId, String name, String description) {
    }

    public record Country(Integer countryId, String name, String countryCode) {
    }

    public record Language(Integer languageId, String name, String languageCode, Boolean isOriginalLanguage) {
    }

    public record ProductionCompany(Integer companyId, String name, Integer foundedYear, Integer countryId,
                                    Country country) {
    }

    /** The part of a person that is copied into cast and crew entries. */
    public record PersonName(Integer personId, String firstName, String lastName) {
    }

    public record MovieCharacter(Integer characterId, String name, String description) {
    }

    public record CastCredit(PersonName actor, MovieCharacter character, Integer billingOrder) {
    }

    public record CrewCredit(PersonName person, String roleType) {
    }

    /** References the other movie by ID, because it is a full movie document of its own. */
    public record Relation(Integer relatedMovieId, String relationType) {
    }

    /** Copy of a nomination in awards, with the award name so the movie page needs no extra read. */
    public record Nomination(
            Integer nominationId,
            Integer awardId,
            Integer movieId,
            Integer personId,
            @Schema(minLength = 1, maxLength = 150, nullable = true) String category,
            @Schema(minimum = "1900", maximum = "2100", nullable = true) Integer awardYear,
            Boolean isWinner,
            String awardName) {
    }

    /** The movie's copy of a rating. It references the user. */
    public record Rating(
            Integer ratingId,
            Integer userId,
            @Schema(minimum = "1.0", maximum = "10.0", nullable = true)
            @Field(targetType = FieldType.DECIMAL128) BigDecimal score,
            String createdAt) {
    }

    /** The movie's copy of a review. It references the user. */
    public record Review(Integer reviewId, Integer userId, String title, String reviewText, String createdAt,
                         String updatedAt, Boolean containsSpoilers) {
    }

    public record RatingSummary(Integer count, @Field(targetType = FieldType.DECIMAL128) BigDecimal sum) {
    }
}
