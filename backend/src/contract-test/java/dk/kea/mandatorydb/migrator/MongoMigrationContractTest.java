package dk.kea.mandatorydb.migrator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dk.kea.mandatorydb.mongodb.mapping.MongoModelIndexes;
import dk.kea.mandatorydb.mongodb.mapping.MongoStorageMapper;
import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.mongodb.model.CatalogEntryDocument;
import dk.kea.mandatorydb.mongodb.model.MovieAuditDocument;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
import java.math.BigDecimal;
import java.util.Map;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.junit.jupiter.api.Test;

class MongoMigrationContractTest {
  private final MongoStorageMapper mapper = new MongoStorageMapper();

  @Test
  void everyActualMigratorDocumentRoundTripsWithoutDroppingOrAddingFields() throws Exception {
    var documents = new MongoModel(ContractSnapshot.create()).documents();
    assertThat(documents)
        .containsOnlyKeys("movies", "users", "people", "awards", "movieAudit", "catalogEntries");
    int checked = 0;
    for (var collection : documents.entrySet()) {
      for (Document original : collection.getValue().values()) {
        Object model = mapper.read(collection.getKey(), original);
        assertThat(mapper.write(model))
            .as("%s %s", collection.getKey(), original.get("_id"))
            .isEqualTo(original);
        checked++;
      }
    }
    assertThat(checked).isEqualTo(22);
  }

  @Test
  void all101SourceColumnsAnd23TablesAreIncluded() throws Exception {
    var columns = ContractSnapshot.columns();
    assertThat(columns).hasSize(23);
    assertThat(columns.values().stream().mapToInt(java.util.List::size).sum()).isEqualTo(101);
    var snapshot = ContractSnapshot.create();
    snapshot.forEach(
        (table, rows) -> {
          assertThat(rows).as(table).isNotEmpty();
          rows.forEach(
              row -> assertThat(row.keySet()).containsExactlyElementsOf(columns.get(table)));
        });
  }

  @Test
  void readerInventoryMatchesTheUnchangedFlywaySchema() throws Exception {
    Map<String, java.util.Set<String>> schema = new java.util.LinkedHashMap<>();
    for (String migration :
        java.util.List.of("V1__init.sql", "V7__add_app_user_role.sql", "V9__movie_auditing.sql")) {
      String sql =
          java.nio.file.Files.readString(
              java.nio.file.Path.of("src/main/resources/db/migration", migration));
      var tables =
          java.util.regex.Pattern.compile(
                  "CREATE TABLE (\\w+) \\((.*?)\\n\\)(?:\\s+ENGINE\\s*=\\s*\\w+)?;",
                  java.util.regex.Pattern.DOTALL)
              .matcher(sql);
      while (tables.find()) {
        var columns =
            java.util.regex.Pattern.compile(
                    "(?m)^    (\\w+)"
                        + " (?:INT|BIGINT|VARCHAR|CHAR|TEXT|DATE|DATETIME|BOOLEAN|DECIMAL|ENUM|JSON)\\b")
                .matcher(tables.group(2));
        var names = new java.util.LinkedHashSet<String>();
        while (columns.find()) {
          names.add(columns.group(1));
        }
        schema.put(tables.group(1), names);
      }
      var alterations =
          java.util.regex.Pattern.compile("ALTER TABLE (\\w+)\\s+ADD COLUMN (\\w+)").matcher(sql);
      while (alterations.find()) {
        schema.get(alterations.group(1)).add(alterations.group(2));
      }
    }
    var columns = ContractSnapshot.columns();
    assertThat(schema).hasSize(23);
    assertThat(schema.keySet()).isEqualTo(columns.keySet());
    columns.forEach(
        (table, names) ->
            assertThat(schema.get(table)).as(table).containsExactlyInAnyOrderElementsOf(names));
  }

  @Test
  void completeAssociationsMoneyFeedbackAndHistoryMaterialize() throws Exception {
    var documents = new MongoModel(ContractSnapshot.create()).documents();
    MovieDocument movie = (MovieDocument) mapper.read("movies", documents.get("movies").get(1));
    assertThat(movie.getMovieId()).isEqualTo(1);
    assertThat(movie.getBudget()).isEqualTo(new BigDecimal("9999999999999.99"));
    assertThat(movie.getRevenue()).isEqualTo(new BigDecimal("0.01"));
    assertThat(movie.getReleaseDate()).hasToString("2020-02-29");
    assertThat(movie.getFranchise().getFranchiseId()).isEqualTo(1);
    assertThat(movie.getGenres().getFirst().getGenreId()).isEqualTo(1);
    assertThat(movie.getCountries().getFirst().getCountryId()).isEqualTo(1);
    assertThat(movie.getProductionCompanies().getFirst().getCountry().getCountryCode())
        .isEqualTo("DK");
    assertThat(movie.getLanguages())
        .extracting(MovieDocument.EmbeddedLanguage::isOriginalLanguage)
        .containsExactly(true, false);
    assertThat(movie.getCredits())
        .extracting(MovieDocument.EmbeddedCredit::roleType)
        .containsExactly(MovieDocument.MoviePersonRole.values());
    assertThat(movie.getCastings()).hasSize(2);
    assertThat(movie.getCastings().getFirst().billingOrder()).isNull();
    assertThat(movie.getCastings().get(1).actor().personId()).isEqualTo(2);
    assertThat(movie.getRelatedMovies())
        .extracting(MovieDocument.EmbeddedMovieRelation::relationType)
        .containsExactly(MovieDocument.MovieRelationType.values());
    assertThat(movie.getRatings())
        .extracting(MovieDocument.EmbeddedRating::ratingId)
        .containsExactly(31, 32);
    assertThat(movie.getRatingSummary().sum()).isEqualTo(new BigDecimal("11.0"));
    assertThat(movie.getReviews().getFirst().getReviewId()).isEqualTo(41);
    UserDocument user = (UserDocument) mapper.read("users", documents.get("users").get(1));
    assertThat(user.getRole()).isEqualTo("USER");
    assertThat(user.getActive()).isTrue();
    assertThat(user.getCreatedAt()).isEqualTo(ContractSnapshot.TIME);
    assertThat(user.getRatings().getFirst().movieId()).isEqualTo(1);
    assertThat(user.getWatchlists().getFirst().getMovies().get(1).movieId())
        .isEqualTo(Integer.MAX_VALUE);
    AwardDocument award = (AwardDocument) mapper.read("awards", documents.get("awards").get(1));
    assertThat(award.getNominations()).hasSize(3);
    assertThat(award.getNominations().get(1).getMovieId()).isNull();
    assertThat(award.getNominations().get(1).getPersonId()).isEqualTo(1);
    MovieAuditDocument audit =
        (MovieAuditDocument)
            mapper.read("movieAudit", documents.get("movieAudit").get(ContractSnapshot.AUDIT_ID));
    assertThat(audit.getAuditId()).isEqualTo(ContractSnapshot.AUDIT_ID);
    assertThat(audit.getMovieId()).isEqualTo(999);
    assertThat(audit.getChangedAt()).isEqualTo(ContractSnapshot.AUDIT_TIME);
    assertThat(audit.getOldDataJson()).contains("Deleted");
    assertThat(mapper.write(audit).getString("changedAt")).endsWith(".123456");
    assertThat(documents.get("movies").get(1).get("budget")).isInstanceOf(Decimal128.class);
  }

  @Test
  void catalogDiscriminatorsIdentitiesAndIndexesDoNotAssumeExtraCollections() throws Exception {
    var documents = new MongoModel(ContractSnapshot.create()).documents();
    assertThat(documents.get("catalogEntries")).hasSize(12);
    assertThat(mapper.read("catalogEntries", documents.get("catalogEntries").get("genre:2")))
        .isInstanceOf(CatalogEntryDocument.class);
    assertThatThrownBy(
            () ->
                mapper.read(
                    "catalogEntries",
                    new Document("_id", "genre:9").append("type", "genre").append("sourceId", 2)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> mapper.read("genres", new Document()))
        .isInstanceOf(IllegalArgumentException.class);
    Map<String, java.util.List<Document>> indexes = MongoModelIndexes.definitions();
    assertThat(indexes.keySet()).isEqualTo(documents.keySet());
    assertThat(indexes.get("movies").getFirst().get("key"))
        .isEqualTo(new Document("genres.name", 1));
    assertThat(indexes.get("catalogEntries").get(1).get("partialFilterExpression").toString())
        .doesNotContain("movieCharacter");
  }

  @Test
  void invalidRootIdTypesAndSubMicrosecondAuditTimesAreRejected() throws Exception {
    var documents = new MongoModel(ContractSnapshot.create()).documents();
    var movie = new Document(documents.get("movies").get(1));
    movie.put("_id", "1");
    assertThatThrownBy(() -> mapper.read("movies", movie))
        .isInstanceOf(IllegalArgumentException.class);
    var audit =
        (MovieAuditDocument)
            mapper.read("movieAudit", documents.get("movieAudit").get(ContractSnapshot.AUDIT_ID));
    audit.setChangedAt(ContractSnapshot.AUDIT_TIME.plusNanos(1));
    assertThatThrownBy(() -> mapper.write(audit)).isInstanceOf(IllegalArgumentException.class);
  }
}
