package dk.kea.mandatorydb.mongodb.mapping;

import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.mongodb.model.CatalogEntryDocument;
import dk.kea.mandatorydb.mongodb.model.CountryDocument;
import dk.kea.mandatorydb.mongodb.model.FranchiseDocument;
import dk.kea.mandatorydb.mongodb.model.GenreDocument;
import dk.kea.mandatorydb.mongodb.model.LanguageDocument;
import dk.kea.mandatorydb.mongodb.model.MovieAuditDocument;
import dk.kea.mandatorydb.mongodb.model.MovieCharacterDocument;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.mongodb.model.ProductionCompanyDocument;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.springframework.core.convert.converter.Converter;
import org.springframework.data.convert.ReadingConverter;
import org.springframework.data.convert.WritingConverter;
import org.springframework.data.mongodb.core.convert.DefaultMongoTypeMapper;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.core.convert.MongoCustomConversions;
import org.springframework.data.mongodb.core.convert.NoOpDbRefResolver;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;

/** Explicit, connection-free mapping of the unchanged MongoModel storage contract. */
public final class MongoStorageMapper {
  private static final DateTimeFormatter MICROSECONDS =
      DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSSSS");
  private static final Map<String, Class<?>> ROOTS =
      Map.of(
          "movies",
          MovieDocument.class,
          "users",
          UserDocument.class,
          "people",
          PersonDocument.class,
          "awards",
          AwardDocument.class,
          "movieAudit",
          MovieAuditDocument.class);
  private static final Map<String, Catalog> CATALOGS =
      Map.of(
          "genre", new Catalog(GenreDocument.class, "genreId"),
          "country", new Catalog(CountryDocument.class, "countryId"),
          "language", new Catalog(LanguageDocument.class, "languageId"),
          "franchise", new Catalog(FranchiseDocument.class, "franchiseId"),
          "productionCompany", new Catalog(ProductionCompanyDocument.class, "companyId"),
          "movieCharacter", new Catalog(MovieCharacterDocument.class, "characterId"));

  private final MappingMongoConverter converter;

  /** Does not open connections, register repositories, or create collections/indexes. */
  public MongoStorageMapper() {
    var conversions =
        new MongoCustomConversions(
            List.of(
                DateReader.INSTANCE,
                DateWriter.INSTANCE,
                TimeReader.INSTANCE,
                TimeWriter.INSTANCE));
    var context = new MongoMappingContext();
    context.setSimpleTypeHolder(conversions.getSimpleTypeHolder());
    context.afterPropertiesSet();
    converter = new MappingMongoConverter(NoOpDbRefResolver.INSTANCE, context);
    converter.setCustomConversions(conversions);
    converter.setTypeMapper(new DefaultMongoTypeMapper(null));
    converter.afterPropertiesSet();
  }

  /** Reads a root or a typed catalog entry; feedback owner IDs remain on the enclosing root. */
  public Object read(String collection, Document document) {
    if (collection.equals("catalogEntries")) {
      String type = document.getString("type");
      final Catalog catalog = catalog(type);
      Integer sourceId = document.getInteger("sourceId");
      String id = document.getString("_id");
      if (sourceId == null || !java.util.Objects.equals(id, type + ":" + sourceId)) {
        throw new IllegalArgumentException("Invalid catalog identity");
      }
      var value = new Document(document);
      value.remove("_id");
      value.remove("type");
      value.remove("sourceId");
      value.put(catalog.key(), sourceId);
      return new CatalogEntryDocument<>(id, type, sourceId, converter.read(catalog.type(), value));
    }
    Class<?> type = ROOTS.get(collection);
    if (type == null) {
      throw new IllegalArgumentException("Unknown collection: " + collection);
    }
    Object id = document.get("_id");
    if (type == MovieAuditDocument.class ? !(id instanceof Long) : !(id instanceof Integer)) {
      throw new IllegalArgumentException("Root ID must retain its canonical BSON integer type");
    }
    return converter.read(type, document);
  }

  /** Writes only the canonical fields, including BSON decimals and ISO local date/time strings. */
  public Document write(Object model) {
    var document = new Document();
    if (model instanceof CatalogEntryDocument<?> entry) {
      Catalog catalog = catalog(entry.type());
      if (!catalog.type().isInstance(entry.value())
          || !entry.id().equals(entry.type() + ":" + entry.sourceId())) {
        throw new IllegalArgumentException("Invalid typed catalog entry");
      }
      converter.write(entry.value(), document);
      Object valueId = document.remove(catalog.key());
      if (!entry.sourceId().equals(valueId)) {
        throw new IllegalArgumentException("Catalog value has a different source ID");
      }
      document.put("_id", entry.id());
      document.put("type", entry.type());
      document.put("sourceId", entry.sourceId());
      return document;
    }
    if (!ROOTS.containsValue(model.getClass())) {
      throw new IllegalArgumentException("Only canonical roots or catalog entries may be written");
    }
    converter.write(model, document);
    if (model instanceof MovieAuditDocument audit) {
      if (audit.getChangedAt().getNano() % 1000 != 0) {
        throw new IllegalArgumentException("Audit precision must not exceed MySQL microseconds");
      }
      document.put("changedAt", audit.getChangedAt().format(MICROSECONDS));
    }
    return document;
  }

  private static Catalog catalog(String type) {
    Catalog result = CATALOGS.get(type);
    if (result == null) {
      throw new IllegalArgumentException("Unknown catalog type: " + type);
    }
    return result;
  }

  private record Catalog(Class<?> type, String key) {}

  @ReadingConverter
  private enum DateReader implements Converter<String, LocalDate> {
    INSTANCE;

    public LocalDate convert(String value) {
      return LocalDate.parse(value);
    }
  }

  @WritingConverter
  private enum DateWriter implements Converter<LocalDate, String> {
    INSTANCE;

    public String convert(LocalDate value) {
      return value.toString();
    }
  }

  @ReadingConverter
  private enum TimeReader implements Converter<String, LocalDateTime> {
    INSTANCE;

    public LocalDateTime convert(String value) {
      return LocalDateTime.parse(value);
    }
  }

  @WritingConverter
  private enum TimeWriter implements Converter<LocalDateTime, String> {
    INSTANCE;

    public String convert(LocalDateTime value) {
      return value.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    }
  }
}
