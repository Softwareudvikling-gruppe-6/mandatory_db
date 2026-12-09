package dk.kea.mandatorydb.mongodb.model;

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
        @Id Integer movieId,
        @Schema(minLength = 1, maxLength = 200) String title,
        String originalTitle,
        String description,
        String releaseDate,
        @Schema(minimum = "1") Integer runtimeMinutes,
        String ageRating,
        @Schema(minimum = "0") @Field(targetType = FieldType.DECIMAL128) BigDecimal budget,
        @Schema(minimum = "0") @Field(targetType = FieldType.DECIMAL128) BigDecimal revenue,
        Franchise franchise,
        List<Genre> genres,
        List<Country> countries,
        List<Language> languages,
        List<ProductionCompany> productionCompanies,
        List<CastCredit> cast,
        List<CrewCredit> crew,
        List<Relation> relations,
        List<Nomination> awards,
        List<Rating> ratings,
        List<Review> reviews,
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
    public record Nomination(Integer nominationId, Integer awardId, Integer movieId, Integer personId,
                             @Schema(minLength = 1, maxLength = 150) String category,
                             @Schema(minimum = "1900", maximum = "2100") Integer awardYear, Boolean isWinner,
                             String awardName) {
    }

    /** The movie's copy of a rating. It references the user. */
    public record Rating(Integer ratingId, Integer userId,
                         @Schema(minimum = "1.0", maximum = "10.0") @Field(targetType = FieldType.DECIMAL128)
                         BigDecimal score, String createdAt) {
    }

    /** The movie's copy of a review. It references the user. */
    public record Review(Integer reviewId, Integer userId, String title, String reviewText, String createdAt,
                         String updatedAt, Boolean containsSpoilers) {
    }

    public record RatingSummary(Integer count, @Field(targetType = FieldType.DECIMAL128) BigDecimal sum) {
    }
}
