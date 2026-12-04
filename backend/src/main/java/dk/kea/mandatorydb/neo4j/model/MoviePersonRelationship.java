package dk.kea.mandatorydb.neo4j.model;

import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.RelationshipProperties;
import org.springframework.data.neo4j.core.schema.TargetNode;

/** Each relationship represents one role for one person in the source movie. */
@RelationshipProperties
public class MoviePersonRelationship {

  @Id @GeneratedValue private Long id;

  @org.springframework.data.annotation.Transient private MoviePersonRole roleType;

  @TargetNode private PersonNode person;

  public Long getId() {
    return id;
  }

  public MoviePersonRole getRoleType() {
    return roleType;
  }

  public void setRoleType(MoviePersonRole roleType) {
    this.roleType = roleType;
  }

  public PersonNode getPerson() {
    return person;
  }

  public void setPerson(PersonNode person) {
    this.person = person;
  }

  /** SQL role discriminator reconstructed from the relationship type. */
  public enum MoviePersonRole {
    DIRECTOR,
    WRITER,
    PRODUCER,
    COMPOSER,
    CINEMATOGRAPHER
  }
}
