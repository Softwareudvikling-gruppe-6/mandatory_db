package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.model.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, Integer> {
}
