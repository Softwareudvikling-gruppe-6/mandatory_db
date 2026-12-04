package dk.kea.mandatorydb.migrator;

import static org.assertj.core.api.Assertions.assertThat;

import dk.kea.mandatorydb.neo4j.model.AwardNode;
import dk.kea.mandatorydb.neo4j.model.AwardNominationNode;
import dk.kea.mandatorydb.neo4j.model.CastingNode;
import dk.kea.mandatorydb.neo4j.model.CountryNode;
import dk.kea.mandatorydb.neo4j.model.FranchiseNode;
import dk.kea.mandatorydb.neo4j.model.GenreNode;
import dk.kea.mandatorydb.neo4j.model.LanguageNode;
import dk.kea.mandatorydb.neo4j.model.MovieAuditNode;
import dk.kea.mandatorydb.neo4j.model.MovieCharacterNode;
import dk.kea.mandatorydb.neo4j.model.MovieNode;
import dk.kea.mandatorydb.neo4j.model.PersonNode;
import dk.kea.mandatorydb.neo4j.model.ProductionCompanyNode;
import dk.kea.mandatorydb.neo4j.model.ReviewNode;
import dk.kea.mandatorydb.neo4j.model.UserNode;
import dk.kea.mandatorydb.neo4j.model.WatchlistNode;
import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.data.annotation.Transient;
import org.springframework.data.neo4j.core.mapping.Neo4jMappingContext;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;
import org.springframework.data.neo4j.core.schema.TargetNode;

class Neo4jMigrationContractTest {
  static final Set<Class<?>> NODES =
      Set.of(
          MovieNode.class,
          UserNode.class,
          PersonNode.class,
          GenreNode.class,
          CountryNode.class,
          LanguageNode.class,
          ProductionCompanyNode.class,
          FranchiseNode.class,
          ReviewNode.class,
          MovieCharacterNode.class,
          WatchlistNode.class,
          AwardNode.class,
          AwardNominationNode.class,
          CastingNode.class,
          MovieAuditNode.class);

  @Test
  void realWriterNodePropertiesHaveCompleteSpringDataBindings() throws Exception {
    var context = new Neo4jMappingContext();
    context.setInitialEntitySet(NODES);
    context.afterPropertiesSet();
    var convert = Neo4jWriter.class.getDeclaredMethod("convert", String.class, Map.class);
    convert.setAccessible(true);
    Class<?> kind = Class.forName(Neo4jWriter.class.getName() + "$Node");
    var nodes = Neo4jWriter.class.getDeclaredMethod("nodes", kind, List.class);
    nodes.setAccessible(true);
    var snapshot = ContractSnapshot.create();
    int checked = 0;
    for (Class<?> model : NODES) {
      String label = label(model);
      Object node =
          java.util.Arrays.stream(kind.getEnumConstants())
              .filter(value -> value.toString().equals(label))
              .findFirst()
              .orElseThrow();
      String table = label.equals("Casting") ? "MovieCharacterCasting" : label;
      List<Object> converted = new ArrayList<>();
      for (Map<String, Object> row : snapshot.get(table)) {
        converted.add(convert.invoke(null, table, row));
      }
      Object batch = nodes.invoke(null, node, converted);
      for (Object row : (List<?>) accessor(batch, "rows")) {
        Map<?, ?> props = (Map<?, ?>) ((Map<?, ?>) row).get("props");
        var entity = context.getRequiredPersistentEntity(model);
        Set<String> mapped = new HashSet<>();
        entity.doWithProperties(
            (org.springframework.data.mapping.PropertyHandler<
                    org.springframework.data.neo4j.core.mapping.Neo4jPersistentProperty>)
                property -> {
                  if (!property.isRelationship()) {
                    mapped.add(property.getPropertyName());
                  }
                });
        assertThat(mapped)
            .as(label)
            .containsAll(props.keySet().stream().map(Object::toString).toList());
        checked++;
      }
    }
    assertThat(checked).isEqualTo(31);
  }

  @Test
  void everyRealWriterEdgeHasTheCorrectMappedEndpointsTypeAndDirection() throws Exception {
    var field = Neo4jWriter.class.getDeclaredField("EDGES");
    field.setAccessible(true);
    Set<String> bindings = new HashSet<>();
    for (Class<?> model : NODES) {
      for (Field relationship : model.getDeclaredFields()) {
        Relationship annotation = relationship.getAnnotation(Relationship.class);
        if (annotation == null) {
          continue;
        }
        Class<?> target = relationship.getType();
        if (Set.class.isAssignableFrom(target)) {
          target =
              (Class<?>)
                  ((ParameterizedType) relationship.getGenericType()).getActualTypeArguments()[0];
        }
        if (!target.isAnnotationPresent(Node.class)) {
          target =
              java.util.Arrays.stream(target.getDeclaredFields())
                  .filter(f -> f.isAnnotationPresent(TargetNode.class))
                  .findFirst()
                  .orElseThrow()
                  .getType();
        }
        boolean outgoing = annotation.direction() == Relationship.Direction.OUTGOING;
        bindings.add(
            (outgoing ? label(model) : label(target))
                + ":"
                + annotation.type()
                + ":"
                + (outgoing ? label(target) : label(model)));
      }
    }
    for (Object edge : (List<?>) field.get(null)) {
      String key =
          accessor(edge, "from") + ":" + accessor(edge, "type") + ":" + accessor(edge, "to");
      assertThat(bindings).contains(key);
    }
    for (String fieldName : List.of("CREW_TYPES", "FILM_TYPES")) {
      var types = Neo4jWriter.class.getDeclaredField(fieldName);
      types.setAccessible(true);
      for (Object type : ((Map<?, ?>) types.get(null)).values()) {
        String from = fieldName.equals("CREW_TYPES") ? "Person" : "Movie";
        assertThat(bindings).contains(from + ":" + type + ":Movie");
      }
    }
    assertThat(bindings).doesNotContain("Movie:HAS_CREDIT:Person");
    assertThat(
            dk.kea.mandatorydb.neo4j.model.MoviePersonRelationship.class
                .getDeclaredField("roleType")
                .isAnnotationPresent(Transient.class))
        .isTrue();
  }

  private static String label(Class<?> model) {
    return model.getAnnotation(Node.class).value()[0];
  }

  private static Object accessor(Object object, String name) throws ReflectiveOperationException {
    var method = object.getClass().getDeclaredMethod(name);
    method.setAccessible(true);
    return method.invoke(object);
  }
}
