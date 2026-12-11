package dk.kea.mandatorydb.mongodb.repository;

import dk.kea.mandatorydb.mongodb.MongoSupport;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.repository.PersonRepository;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoPersonRepository implements PersonRepository {
    private final MongoTemplate mongo;
    private final MongoSupport ids;

    public MongoPersonRepository(MongoTemplate mongo, MongoSupport ids) {
        this.mongo = mongo;
        this.ids = ids;
    }

    @Override
    public Optional<PersonDocument> randomPerson() {
        return mongo.aggregate(Aggregation.newAggregation(Aggregation.sample(1)),
                "people", PersonDocument.class).getMappedResults().stream().findFirst();
    }

    @Override
    public int save(PersonDocument person) {
        if (person.personId() != null && mongo.exists(Query.query(Criteria.where("_id").is(person.personId())), PersonDocument.class)) {
            var update = new Update().set("firstName", person.firstName())
                    .set("lastName", person.lastName()).set("birthDate", person.birthDate())
                    .set("deathDate", person.deathDate()).set("biography", person.biography());
            mongo.updateFirst(Query.query(Criteria.where("_id").is(person.personId())), update,
                    PersonDocument.class);
            return person.personId();
        }
        int personId = (int) ids.nextId("person", "people", "_id");
        mongo.insert(new PersonDocument(personId, person.firstName(), person.lastName(), person.birthDate(),
                person.deathDate(), person.biography()));
        return personId;
    }
}
