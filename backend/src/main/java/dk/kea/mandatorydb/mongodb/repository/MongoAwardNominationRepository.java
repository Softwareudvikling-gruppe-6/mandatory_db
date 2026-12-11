package dk.kea.mandatorydb.mongodb.repository;

import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.in;
import static com.mongodb.client.model.Updates.pull;
import static com.mongodb.client.model.Updates.push;

import com.mongodb.client.ClientSession;
import com.mongodb.client.model.Projections;
import dk.kea.mandatorydb.dto.awardnomination.AwardNominationResponse;
import dk.kea.mandatorydb.mongodb.MongoSupport;
import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.repository.AwardNominationRepository;
import dk.kea.mandatorydb.repository.AwardRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.bson.Document;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

/**
 * Nominations are stored in awards.nominations. A nomination of a movie is also copied to
 * movies.awards with the award name, and both copies change in one transaction.
 */
@Repository
@Profile("mongodb")
public class MongoAwardNominationRepository implements AwardNominationRepository, AwardRepository {

    private final MongoSupport mongo;

    public MongoAwardNominationRepository(MongoSupport mongo) {
        this.mongo = mongo;
    }

    @Override
    public int save(AwardDocument award) {
        int awardId = (int) mongo.nextId("award", "awards", "_id");
        mongo.collection("awards").insertOne(mongo.document(new AwardDocument(awardId, award.name(),
                award.organization(), award.countryId(), award.country(), List.of())));
        return awardId;
    }

    @Override
    public AwardNominationResponse create(Nomination request) {
        AwardDocument award = requireAward(null, request.awardId());
        requireTargets(null, request);
        int nominationId = (int) mongo.nextId("nomination", "awards", "nominations.nominationId");
        var nomination = nomination(nominationId, request);
        mongo.transaction(session -> {
            insertCopies(session, nomination, award.name());
            return null;
        });
        return toResponses(List.of(nomination), award.name()).getFirst();
    }

    @Override
    public AwardNominationResponse update(int nominationId, Nomination request) {
        return mongo.transaction(session -> {
            AwardDocument.Nomination old = findNomination(session, nominationId);
            if (old == null) {
                throw notFound("Nomination not found");
            }
            AwardDocument award = requireAward(session, request.awardId());
            requireTargets(session, request);
            removeCopies(session, old);
            var nomination = nomination(nominationId, request);
            insertCopies(session, nomination, award.name());
            return toResponses(List.of(nomination), award.name()).getFirst();
        });
    }

    @Override
    public void delete(int nominationId) {
        mongo.transaction(session -> {
            AwardDocument.Nomination old = findNomination(session, nominationId);
            if (old == null) {
                throw notFound("Nomination not found");
            }
            removeCopies(session, old);
            return null;
        });
    }

    @Override
    public AwardNominationResponse findById(int nominationId) {
        AwardDocument.Nomination nomination = findNomination(null, nominationId);
        if (nomination == null) {
            throw notFound("Nomination not found");
        }
        return toResponses(List.of(nomination), requireAward(null, nomination.awardId()).name()).getFirst();
    }

    @Override
    public List<AwardNominationResponse> findByAwardAndYear(int awardId, int year, int page, int size) {
        AwardDocument award = requireAward(null, awardId);
        var pipeline = List.of(
                new Document("$match", new Document("_id", awardId)),
                new Document("$unwind", "$nominations"),
                new Document("$replaceRoot", new Document("newRoot", "$nominations")),
                new Document("$match", new Document("awardYear", year)),
                new Document("$sort", new Document("category", 1).append("nominationId", 1)),
                new Document("$skip", (long) page * size),
                new Document("$limit", size));
        var nominations = new ArrayList<AwardDocument.Nomination>();
        for (Document stored : mongo.collection("awards").aggregate(pipeline).collation(MongoSupport.CASE_INSENSITIVE)) {
            nominations.add(mongo.read(AwardDocument.Nomination.class, stored));
        }
        return toResponses(nominations, award.name());
    }

    private void insertCopies(ClientSession session, AwardDocument.Nomination nomination, String awardName) {
        mongo.collection("awards").updateOne(session, eq("_id", nomination.awardId()),
                push("nominations", mongo.document(nomination)));
        if (nomination.movieId() != null) {
            var copy = new MovieDocument.Nomination(nomination.nominationId(), nomination.awardId(), nomination.movieId(),
                    nomination.personId(), nomination.category(), nomination.awardYear(), nomination.isWinner(),
                    awardName);
            if (mongo.collection("movies").updateOne(session, eq("_id", nomination.movieId()),
                    push("awards", mongo.document(copy))).getMatchedCount() == 0) {
                throw notFound("Movie not found");
            }
        }
    }

    private void removeCopies(ClientSession session, AwardDocument.Nomination nomination) {
        mongo.collection("awards").updateOne(session, eq("_id", nomination.awardId()),
                pull("nominations", eq("nominationId", nomination.nominationId())));
        if (nomination.movieId() != null) {
            mongo.collection("movies").updateOne(session, eq("_id", nomination.movieId()),
                    pull("awards", eq("nominationId", nomination.nominationId())));
        }
    }

    private static AwardDocument.Nomination nomination(int nominationId, Nomination request) {
        return new AwardDocument.Nomination(nominationId, request.awardId(), request.movieId(), request.personId(),
                request.category(), request.awardYear(), request.winner());
    }

    /** The nomination from its award document, found with an elemMatch projection. */
    private AwardDocument.Nomination findNomination(ClientSession session, int nominationId) {
        var awards = mongo.collection("awards");
        var filter = eq("nominations.nominationId", nominationId);
        var query = session == null ? awards.find(filter) : awards.find(session, filter);
        AwardDocument award = mongo.read(AwardDocument.class,
                query.projection(Projections.elemMatch("nominations", eq("nominationId", nominationId))).first());
        return award == null ? null : award.nominations().getFirst();
    }

    private AwardDocument requireAward(ClientSession session, int awardId) {
        var awards = mongo.collection("awards");
        var query = session == null ? awards.find(eq("_id", awardId)) : awards.find(session, eq("_id", awardId));
        AwardDocument award = mongo.read(AwardDocument.class, query.projection(Projections.include("name")).first());
        if (award == null) {
            throw notFound("Award not found");
        }
        return award;
    }

    /** Same check order as MySQL, so several missing IDs give the same 404 message. */
    private void requireTargets(ClientSession session, Nomination request) {
        if (request.movieId() != null && count(session, "movies", request.movieId()) == 0) {
            throw notFound("Movie not found");
        }
        if (request.personId() != null && count(session, "people", request.personId()) == 0) {
            throw notFound("Person not found");
        }
    }

    private long count(ClientSession session, String collection, int id) {
        var target = mongo.collection(collection);
        return session == null ? target.countDocuments(eq("_id", id)) : target.countDocuments(session, eq("_id", id));
    }

    /** Titles and names are read with one query each per page instead of $lookup. */
    private List<AwardNominationResponse> toResponses(List<AwardDocument.Nomination> nominations, String awardName) {
        Map<Integer, String> titles = new HashMap<>();
        for (Document stored : mongo.collection("movies")
                .find(in("_id", nominations.stream().map(AwardDocument.Nomination::movieId).filter(Objects::nonNull).toList()))
                .projection(Projections.include("title"))) {
            MovieDocument movie = mongo.read(MovieDocument.class, stored);
            titles.put(movie.movieId(), movie.title());
        }
        Map<Integer, PersonDocument> people = new HashMap<>();
        for (Document stored : mongo.collection("people")
                .find(in("_id", nominations.stream().map(AwardDocument.Nomination::personId).filter(Objects::nonNull).toList()))
                .projection(Projections.include("firstName", "lastName"))) {
            PersonDocument person = mongo.read(PersonDocument.class, stored);
            people.put(person.personId(), person);
        }
        return nominations.stream().map(n -> {
            PersonDocument person = n.personId() == null ? null : people.get(n.personId());
            return new AwardNominationResponse(n.nominationId(), n.awardId(), awardName, n.category(), n.awardYear(),
                    n.isWinner(), n.movieId(), n.movieId() == null ? null : titles.get(n.movieId()), n.personId(),
                    person == null ? null : person.firstName(), person == null ? null : person.lastName());
        }).toList();
    }

    private static ResponseStatusException notFound(String reason) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, reason);
    }
}
