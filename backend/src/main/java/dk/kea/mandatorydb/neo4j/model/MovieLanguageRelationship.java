package dk.kea.mandatorydb.neo4j.model;

import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.RelationshipProperties;
import org.springframework.data.neo4j.core.schema.TargetNode;

/** Source attributes carried by a graph relationship. */
@RelationshipProperties
public class MovieLanguageRelationship {

  @Id @GeneratedValue private Long id;

  private Boolean isOriginalLanguage;

  @TargetNode private LanguageNode language;

  public Long getId() {
    return id;
  }

  public Boolean getIsOriginalLanguage() {
    return isOriginalLanguage;
  }

  public void setIsOriginalLanguage(Boolean isOriginalLanguage) {
    this.isOriginalLanguage = isOriginalLanguage;
  }

  public LanguageNode getLanguage() {
    return language;
  }

  public void setLanguage(LanguageNode language) {
    this.language = language;
  }
}
