package dk.kea.mandatorydb.neo4j.repository;

import dk.kea.mandatorydb.neo4j.model.UserNode;
import java.util.Optional;
import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.neo4j.repository.query.Query;
import org.springframework.data.repository.query.Param;

public interface Neo4jUserDbRepository extends Neo4jRepository<UserNode, Integer> {

    @Query("MATCH (user:User) WHERE toLower(user.email) = toLower($email) AND user.active = true RETURN user LIMIT 1")
    Optional<UserNode> findByEmailAndActiveTrue(@Param("email") String email);

    @Query("MATCH (user:User) WHERE toLower(user.email) = toLower($email) RETURN user LIMIT 1")
    Optional<UserNode> findByEmail(@Param("email") String email);

    Optional<UserNode> findByUsername(String username);

}
