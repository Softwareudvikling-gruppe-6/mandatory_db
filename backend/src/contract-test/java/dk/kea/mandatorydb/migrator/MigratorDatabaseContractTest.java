package dk.kea.mandatorydb.migrator;

import static org.assertj.core.api.Assertions.assertThat;

import com.mongodb.client.MongoClients;
import dk.kea.mandatorydb.mongodb.mapping.MongoModelIndexes;
import dk.kea.mandatorydb.mongodb.mapping.MongoStorageMapper;
import dk.kea.mandatorydb.neo4j.model.AwardNominationNode;
import dk.kea.mandatorydb.neo4j.model.CastingNode;
import dk.kea.mandatorydb.neo4j.model.MovieAuditNode;
import dk.kea.mandatorydb.neo4j.model.MovieNode;
import dk.kea.mandatorydb.neo4j.model.ReviewNode;
import dk.kea.mandatorydb.neo4j.model.UserNode;
import dk.kea.mandatorydb.neo4j.model.WatchlistNode;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.GraphDatabase;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.mapping.Neo4jMappingContext;

/** Runs only against new disposable containers supplied by verify-domain-models.ps1. */
@EnabledIfEnvironmentVariable(named = "RUN_MODEL_DATABASE_TESTS", matches = "true")
class MigratorDatabaseContractTest {
  @Test
  void actualWritersPersistSnapshotsThatTheModelsCanRead() throws Exception {
    for (String key : List.of("MODEL_MONGO_URI", "MODEL_NEO4J_URI")) {
      String host = java.net.URI.create(required(key)).getHost();
      if (host == null || !host.startsWith("domain-model-contract-")) {
        throw new IllegalStateException("Refusing a target outside the disposable test namespace");
      }
    }
    var synthetic = ContractSnapshot.create();
    var mysql =
        MySqlReader.read(
            required("MODEL_MYSQL_URL"), "database_readonly", "55555555555555555555555555555555");
    assertThat(mysql).hasSize(23);
    assertThat(mysql.get("Movie")).isNotEmpty();
    try (var mongo = MongoClients.create(required("MODEL_MONGO_URI"));
        var driver =
            GraphDatabase.driver(
                required("MODEL_NEO4J_URI"),
                AuthTokens.basic("neo4j", "domain-contract-password"))) {
      verifyMongo(mongo.getDatabase("domain_contract_edge_cases"), synthetic);
      verifyMongo(mongo.getDatabase("domain_contract_mysql"), mysql);
      var context = new Neo4jMappingContext();
      context.setInitialEntitySet(Neo4jMigrationContractTest.NODES);
      context.afterPropertiesSet();
      var template =
          new Neo4jTemplate(
              Neo4jClient.create(driver),
              context,
              new org.springframework.data.neo4j.core.transaction.Neo4jTransactionManager(driver));
      try (var session = driver.session()) {
        session.run("MATCH (n) DETACH DELETE n").consume();
        Neo4jWriter.migrate(session, synthetic);
        Neo4jWriter.migrate(session, synthetic);
        MovieNode movie = template.findById(1, MovieNode.class).orElseThrow();
        assertThat(movie.getBudgetCents()).isEqualTo(999999999999999L);
        assertThat(movie.getReleaseDate()).hasToString("2020-02-29");
        assertThat(movie.getGenres()).hasSize(1);
        assertThat(movie.getCountries()).hasSize(1);
        assertThat(movie.getProductionCompanies()).hasSize(1);
        assertThat(movie.getLanguages()).hasSize(2);
        assertThat(movie.getCastings()).hasSize(2);
        assertThat(movie.getCredits())
            .extracting(credit -> credit.getRoleType().name())
            .containsExactlyInAnyOrder(
                "DIRECTOR", "WRITER", "PRODUCER", "COMPOSER", "CINEMATOGRAPHER");
        assertThat(movie.getSequelOf()).hasSize(1);
        assertThat(movie.getPrequelOf()).hasSize(1);
        assertThat(movie.getRemakeOf()).hasSize(1);
        assertThat(movie.getSpinOffOf()).hasSize(1);
        UserNode user = template.findById(1, UserNode.class).orElseThrow();
        assertThat(user.getRole()).isEqualTo("USER");
        assertThat(user.getActive()).isTrue();
        assertThat(user.getCreatedAt()).isEqualTo(ContractSnapshot.TIME);
        assertThat(user.getRatings())
            .extracting(rating -> rating.getRatingId())
            .containsExactly(31);
        var nomination = template.findById(61, AwardNominationNode.class).orElseThrow();
        assertThat(nomination.getWinner()).isTrue();
        assertThat(nomination.getAward().getAwardId()).isEqualTo(1);
        assertThat(nomination.getPerson()).isNull();
        assertThat(template.findById(62, AwardNominationNode.class).orElseThrow().getMovie())
            .isNull();
        var review = template.findById(41, ReviewNode.class).orElseThrow();
        assertThat(review.getUser().getUserId()).isEqualTo(1);
        assertThat(review.getMovie().getMovieId()).isEqualTo(1);
        assertThat(review.getCreatedAt()).isEqualTo(ContractSnapshot.TIME);
        assertThat(review.getUpdatedAt()).isNull();
        var watchlist = template.findById(51, WatchlistNode.class).orElseThrow();
        assertThat(watchlist.getUser().getUserId()).isEqualTo(1);
        assertThat(watchlist.getMovies()).hasSize(2);
        assertThat(watchlist.getMovies())
            .allSatisfy(
                membership -> assertThat(membership.getAddedAt()).isEqualTo(ContractSnapshot.TIME));
        assertThat(
                template
                    .findById("1:1:2", CastingNode.class)
                    .orElseThrow()
                    .getPerson()
                    .getPersonId())
            .isEqualTo(2);
        MovieAuditNode audit =
            template.findById(ContractSnapshot.AUDIT_ID, MovieAuditNode.class).orElseThrow();
        assertThat(audit.getMovieId()).isEqualTo(999);
        assertThat(audit.getChangedAt()).isEqualTo(ContractSnapshot.AUDIT_TIME);
        // Only this disposable graph is cleared, after all synthetic edge-case assertions.
        session.run("MATCH (n) DETACH DELETE n").consume();
        Neo4jWriter.migrate(session, mysql);
        Neo4jWriter.migrate(session, mysql);
        for (Class<?> model : Neo4jMigrationContractTest.NODES) {
          String label =
              model.getAnnotation(org.springframework.data.neo4j.core.schema.Node.class).value()[0];
          String table = label.equals("Casting") ? "MovieCharacterCasting" : label;
          assertThat(template.count(model)).as(table).isEqualTo(mysql.get(table).size());
        }
        Object movieId = mysql.get("Movie").getFirst().get("movie_id");
        assertThat(template.findById(movieId, MovieNode.class)).isPresent();
      }
    }
  }

  private static void verifyMongo(
      com.mongodb.client.MongoDatabase database, Map<String, List<Map<String, Object>>> snapshot) {
    MongoWriter.migrate(database, snapshot);
    MongoWriter.migrate(database, snapshot);
    MongoModelIndexes.definitions()
        .forEach(
            (collection, definitions) -> {
              for (var definition : definitions) {
                var options =
                    new com.mongodb.client.model.IndexOptions()
                        .unique(definition.getBoolean("unique"));
                if (definition.containsKey("partialFilterExpression")) {
                  options.partialFilterExpression(
                      definition.get("partialFilterExpression", org.bson.Document.class));
                }
                database
                    .getCollection(collection)
                    .createIndex(definition.get("key", org.bson.Document.class), options);
              }
            });
    var mapper = new MongoStorageMapper();
    for (String collection : database.listCollectionNames()) {
      for (var document : database.getCollection(collection).find()) {
        assertThat(mapper.write(mapper.read(collection, document)))
            .as("%s %s", collection, document.get("_id"))
            .isEqualTo(document);
      }
    }
  }

  private static String required(String key) {
    String value = System.getenv(key);
    if (value == null || value.isBlank()) {
      throw new IllegalStateException("Missing isolated test setting: " + key);
    }
    return value;
  }
}
