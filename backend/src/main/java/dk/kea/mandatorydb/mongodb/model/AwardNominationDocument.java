package dk.kea.mandatorydb.mongodb.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "award_nominations")
public class AwardNominationDocument {

    @Id
    private String id;

    @Indexed(unique = true)
    private Integer nominationId;

    private Integer awardId;

    @Indexed
    private Integer movieId;

    @Indexed
    private Integer personId;

    private String category;

    private Integer awardYear;

    private Boolean winner;

    public AwardNominationDocument() {
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public Integer getNominationId() { return nominationId; }
    public void setNominationId(Integer nominationId) { this.nominationId = nominationId; }
    public Integer getAwardId() { return awardId; }
    public void setAwardId(Integer awardId) { this.awardId = awardId; }
    public Integer getMovieId() { return movieId; }
    public void setMovieId(Integer movieId) { this.movieId = movieId; }
    public Integer getPersonId() { return personId; }
    public void setPersonId(Integer personId) { this.personId = personId; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public Integer getAwardYear() { return awardYear; }
    public void setAwardYear(Integer awardYear) { this.awardYear = awardYear; }
    public Boolean getWinner() { return winner; }
    public void setWinner(Boolean winner) { this.winner = winner; }
}
