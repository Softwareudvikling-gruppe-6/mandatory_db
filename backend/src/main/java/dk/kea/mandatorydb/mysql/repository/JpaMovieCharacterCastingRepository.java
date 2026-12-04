package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.mysql.model.MovieCharacterCasting;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface JpaMovieCharacterCastingRepository extends JpaRepository<MovieCharacterCasting, MovieCharacterCasting.Id> {
    interface CastCredit {
        Integer getPersonId();
        String getFirstName();
        String getLastName();
        Integer getCharacterId();
        String getCharacterName();
        Integer getBillingOrder();
    }

    @Query("select p.personId as personId, p.firstName as firstName, p.lastName as lastName, " +
            "c.characterId as characterId, c.name as characterName, credit.billingOrder as billingOrder " +
            "from MovieCharacterCasting credit join credit.person p join credit.character c " +
            "where credit.movie.movieId = :movieId " +
            "order by case when credit.billingOrder is null then 1 else 0 end, credit.billingOrder, c.characterId, p.personId")
    List<CastCredit> findCastByMovieId(@Param("movieId") Integer movieId, Pageable pageable);
}
