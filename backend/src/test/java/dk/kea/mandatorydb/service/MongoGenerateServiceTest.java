package dk.kea.mandatorydb.service;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;

class MongoGenerateServiceTest {

    @Test
    void insertsTheDocumentsFromTheCall() throws Exception {
        OpenRouter openRouter = org.mockito.Mockito.mock(OpenRouter.class);
        MongoTemplate mongo = org.mockito.Mockito.mock(MongoTemplate.class);
        when(openRouter.movieDocuments()).thenReturn("""
                {"movies":[{"_id":1,"title":"A"}],"users":[],"people":[],"awards":{"_id":2,"name":"Oscar"}}
                """);

        new MongoGenerateService(openRouter, mongo).generate();

        verify(mongo).insert(Document.parse("{\"_id\":1,\"title\":\"A\"}"), "movies");
        verify(mongo).insert(Document.parse("{\"_id\":2,\"name\":\"Oscar\"}"), "awards");
    }
}
