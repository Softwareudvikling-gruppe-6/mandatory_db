package dk.kea.mandatorydb.mysql.model;

import jakarta.persistence.*;

@Entity
@Table(name = "AwardNomination")
public class AwardNomination {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "nomination_id")
    private Integer nominationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "award_id", nullable = false)
    private Award award;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "movie_id")
    private Movie movie;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "person_id")
    private Person person;

    @Column(name = "category", nullable = false, length = 150)
    private String category;

    @Column(name = "award_year", nullable = false)
    private Integer awardYear;

    @Column(name = "is_winner", nullable = false)
    private Boolean winner;

    protected AwardNomination() {
    }

    public AwardNomination(Award award, Movie movie, Person person, String category, Integer awardYear, boolean winner) {
        this.award = award;
        this.movie = movie;
        this.person = person;
        this.category = category;
        this.awardYear = awardYear;
        this.winner = winner;
    }
    public Integer getNominationId() { return nominationId; }
    public Award getAward() { return award; }
    public Movie getMovie() { return movie; }
    public Person getPerson() { return person; }
    public String getCategory() { return category; }
    public Integer getAwardYear() { return awardYear; }
    public Boolean getWinner() { return winner; }

    public void update(Award award, Movie movie, Person person, String category, Integer awardYear, boolean winner) {
        this.award = award;
        this.movie = movie;
        this.person = person;
        this.category = category;
        this.awardYear = awardYear;
        this.winner = winner;
    }
}
