package dk.kea.mandatorydb.mongodb.model;

/**
 * A typed view of one flat catalogEntries document. Use MongoStorageMapper for persistence: value
 * is an in-memory view, not a nested field in the stored document.
 *
 * @param id canonical type:sourceId key
 * @param type canonical catalog discriminator
 * @param sourceId original SQL identifier
 * @param value complete catalog attributes
 * @param <T> catalog value type
 */
public record CatalogEntryDocument<T>(String id, String type, Integer sourceId, T value) {}
