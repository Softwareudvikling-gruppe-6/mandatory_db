package dk.kea.mandatorydb.mongodb.mapping;

import java.util.List;
import java.util.Map;
import org.bson.Document;

/** Index specifications for the canonical collections; defining these never changes a database. */
public final class MongoModelIndexes {
  private MongoModelIndexes() {}

  /** Embedded identities require owner-aware validation, not unique multikey indexes. */
  public static Map<String, List<Document>> definitions() {
    return Map.of(
        "movies",
            List.of(
                index(new Document("genres.name", 1), false),
                index(new Document("title", 1).append("releaseDate", 1), false)),
        "users",
            List.of(
                index(new Document("username", 1), true), index(new Document("email", 1), true)),
        "people", List.of(),
        "awards", List.of(index(new Document("name", 1), true)),
        "movieAudit", List.of(index(new Document("movieId", 1), false)),
        "catalogEntries",
            List.of(
                index(new Document("type", 1).append("sourceId", 1), true),
                index(new Document("type", 1).append("name", 1), true)
                    .append(
                        "partialFilterExpression",
                        new Document(
                            "type",
                            new Document(
                                "$in",
                                List.of(
                                    "genre",
                                    "country",
                                    "language",
                                    "franchise",
                                    "productionCompany")))),
                index(new Document("countryCode", 1), true)
                    .append("partialFilterExpression", new Document("type", "country")),
                index(new Document("languageCode", 1), true)
                    .append("partialFilterExpression", new Document("type", "language"))));
  }

  private static Document index(Document keys, boolean unique) {
    return new Document("key", keys).append("unique", unique);
  }
}
