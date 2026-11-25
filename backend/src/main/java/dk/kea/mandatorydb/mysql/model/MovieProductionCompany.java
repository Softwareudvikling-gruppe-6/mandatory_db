package dk.kea.mandatorydb.mysql.model;

import jakarta.persistence.*;

import java.io.Serializable;
import java.util.Objects;

@Entity
@Table(name = "MovieProductionCompany")
public class MovieProductionCompany {
    @EmbeddedId
    private Id id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("movieId")
    @JoinColumn(name = "movie_id")
    private Movie movie;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("companyId")
    @JoinColumn(name = "company_id")
    private ProductionCompany company;

    protected MovieProductionCompany() {
    }

    @Embeddable
    public static class Id implements Serializable {
        @Column(name = "movie_id")
        private Integer movieId;

        @Column(name = "company_id")
        private Integer companyId;

        protected Id() {
        }

        public Id(final Integer movieId, final Integer companyId) {
            this.movieId = movieId;
            this.companyId = companyId;
        }

        @Override
        public boolean equals(final Object other) {
            return other instanceof Id id
                    && Objects.equals(movieId, id.movieId)
                    && Objects.equals(companyId, id.companyId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(movieId, companyId);
        }
    }
}
