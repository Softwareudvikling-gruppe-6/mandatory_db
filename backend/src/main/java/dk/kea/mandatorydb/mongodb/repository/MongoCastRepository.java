package dk.kea.mandatorydb.mongodb.repository;

import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.elemMatch;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.not;
import static com.mongodb.client.model.Updates.pull;
import static com.mongodb.client.model.Updates.push;
import static com.mongodb.client.model.Updates.set;

import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.Projections;
import com.mongodb.client.model.ReturnDocument;
import dk.kea.mandatorydb.dto.casting.BillingOrderRequest;
import dk.kea.mandatorydb.dto.casting.CastCreditRequest;
import dk.kea.mandatorydb.dto.casting.CastCreditResponse;
import dk.kea.mandatorydb.mongodb.MongoSupport;
import dk.kea.mandatorydb.mongodb.model.CatalogEntryDocument;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mongodb.model.MovieDocument.CastCredit;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.repository.CastRepository;
import java.util.Comparator;
import java.util.List;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

/**
 * Cast credits are embedded in movies.cast with a copy of the actor name and the character. Every
 * write is a single atomic update of the movie document.
 */
@Repository
@Profile("mongodb")
public class MongoCastRepository implements CastRepository {

    private static final Comparator<CastCreditResponse> ORDER = Comparator
            .comparing(CastCreditResponse::billingOrder, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(CastCreditResponse::characterId)
            .thenComparing(CastCreditResponse::personId);

    private final MongoSupport mongo;

    public MongoCastRepository(MongoSupport mongo) {
        this.mongo = mongo;
    }

    @Override
    public CastCreditResponse addCredit(int movieId, CastCreditRequest request) {
        // Same check order as MySQL, so several missing IDs give the same 404 message.
        requireMovie(movieId);
        CatalogEntryDocument character = mongo.read(CatalogEntryDocument.class,
                require("catalogEntries", "movieCharacter:" + request.characterId(), "Character not found"));
        PersonDocument person = mongo.read(PersonDocument.class, require("people", request.personId(), "Person not found"));
        var credit = new CastCredit(
                new MovieDocument.PersonName(person.personId(), person.firstName(), person.lastName()),
                new MovieDocument.MovieCharacter(request.characterId(), character.name(), character.description()),
                request.billingOrder());
        var result = mongo.collection("movies").updateOne(
                and(eq("_id", movieId), not(elemMatch("cast", key(request.characterId(), request.personId())))),
                push("cast", mongo.document(credit)));
        if (result.getMatchedCount() == 0) {
            requireMovie(movieId);
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This cast credit already exists");
        }
        return toResponse(credit);
    }

    @Override
    public CastCreditResponse updateBillingOrder(int movieId, int characterId, int personId, BillingOrderRequest request) {
        MovieDocument movie = mongo.read(MovieDocument.class, mongo.collection("movies").findOneAndUpdate(
                and(eq("_id", movieId), elemMatch("cast", key(characterId, personId))),
                set("cast.$.billingOrder", request.billingOrder()),
                new FindOneAndUpdateOptions().returnDocument(ReturnDocument.AFTER)
                        .projection(Projections.elemMatch("cast", key(characterId, personId)))));
        if (movie == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cast credit not found");
        }
        return toResponse(movie.cast().getFirst());
    }

    @Override
    public void deleteCredit(int movieId, int characterId, int personId) {
        var result = mongo.collection("movies").updateOne(
                and(eq("_id", movieId), elemMatch("cast", key(characterId, personId))),
                pull("cast", key(characterId, personId)));
        if (result.getModifiedCount() == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cast credit not found");
        }
    }

    @Override
    public List<CastCreditResponse> getCast(int movieId, int page, int size) {
        MovieDocument movie = mongo.read(MovieDocument.class, mongo.collection("movies").find(eq("_id", movieId))
                .projection(Projections.include("cast")).first());
        if (movie == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found");
        }
        return movie.cast().stream().map(MongoCastRepository::toResponse)
                .sorted(ORDER).skip((long) page * size).limit(size).toList();
    }

    private void requireMovie(int movieId) {
        if (mongo.collection("movies").countDocuments(eq("_id", movieId)) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found");
        }
    }

    private Document require(String collection, Object id, String reason) {
        Document document = mongo.collection(collection).find(eq("_id", id)).first();
        if (document == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, reason);
        }
        return document;
    }

    private static Bson key(int characterId, int personId) {
        return new Document("character.characterId", characterId).append("actor.personId", personId);
    }

    private static CastCreditResponse toResponse(CastCredit credit) {
        return new CastCreditResponse(credit.actor().personId(), credit.actor().firstName(), credit.actor().lastName(),
                credit.character().characterId(), credit.character().name(), credit.billingOrder());
    }
}
