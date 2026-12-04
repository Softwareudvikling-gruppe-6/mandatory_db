package dk.kea.mandatorydb.mongodb.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A document in "catalogEntries", the master list that movies copy genres, characters and other
 * entries from. The ID combines type and MySQL ID, for example "genre:3". Only the fields shared by
 * all types are mapped.
 */
@Document(collection = "catalogEntries")
public record CatalogEntryDocument(
        @Id String id,
        String type,
        Integer sourceId,
        String name,
        String description) {
}
