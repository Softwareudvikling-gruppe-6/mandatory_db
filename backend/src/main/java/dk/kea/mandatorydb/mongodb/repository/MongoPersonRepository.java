package dk.kea.mandatorydb.mongodb.repository;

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

    public MongoPersonRepository(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Override
    public Optional<PersonDocument> randomPerson() {
        return mongo.aggregate(Aggregation.newAggregation(Aggregation.sample(1)),
                "people", PersonDocument.class).getMappedResults().stream().findFirst();
    }

    @Override
    public void save(PersonDocument person) {
        var update = new Update().set("firstName", person.firstName())
                .set("lastName", person.lastName()).set("birthDate", person.birthDate())
                .set("deathDate", person.deathDate()).set("biography", person.biography());
        mongo.updateFirst(Query.query(Criteria.where("_id").is(person.personId())), update,
                PersonDocument.class);
    }
}
