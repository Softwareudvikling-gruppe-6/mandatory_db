package dk.kea.mandatorydb.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dk.kea.mandatorydb.neo4j.mapping.Neo4jStorageValues;
import dk.kea.mandatorydb.neo4j.model.CastingNode;
import dk.kea.mandatorydb.neo4j.model.MovieCharacterNode;
import dk.kea.mandatorydb.neo4j.model.MovieNode;
import dk.kea.mandatorydb.neo4j.model.PersonNode;
import jakarta.persistence.Column;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.util.ClassUtils;

class DomainModelIsolationTest {
  @Test
  void mappingLibrariesDoNotBringInNoSqlBootAutoConfiguration() {
    ClassLoader loader = getClass().getClassLoader();
    for (String type :
        new String[] {
          "org.springframework.boot.mongodb.autoconfigure.MongoAutoConfiguration",
          "org.springframework.boot.neo4j.autoconfigure.Neo4jAutoConfiguration"
        }) {
      assertThat(ClassUtils.isPresent(type, loader)).as(type).isFalse();
    }
  }

  @Test
  void roleMappingCannotBroadenJpaWrites() throws Exception {
    Column column = AppUser.class.getDeclaredField("role").getAnnotation(Column.class);
    assertThat(column.name()).isEqualTo("app_role");
    assertThat(column.insertable()).isFalse();
    assertThat(column.updatable()).isFalse();
  }

  @Test
  void monetaryConversionsAreExactAndCastingUsesTheEntireSqlKey() {
    BigDecimal maximum = new BigDecimal("9999999999999.99");
    assertThat(Neo4jStorageValues.amount(Neo4jStorageValues.minorUnits(maximum)))
        .isEqualTo(maximum);
    assertThat(Neo4jStorageValues.minorUnits(new BigDecimal("0.01"))).isEqualTo(1L);
    assertThat(Neo4jStorageValues.rating(9.1)).isEqualTo(new BigDecimal("9.1"));
    assertThatThrownBy(() -> Neo4jStorageValues.minorUnits(new BigDecimal("0.001")))
        .isInstanceOf(ArithmeticException.class);
    MovieNode movie = new MovieNode();
    movie.setMovieId(10);
    MovieCharacterNode character = new MovieCharacterNode();
    character.setCharacterId(20);
    PersonNode person = new PersonNode();
    person.setPersonId(30);
    assertThat(new CastingNode(movie, character, person, null).getCastingId())
        .isEqualTo("10:20:30");
    assertThatThrownBy(() -> new CastingNode(new MovieNode(), character, person, null))
        .isInstanceOf(NullPointerException.class);
  }
}
