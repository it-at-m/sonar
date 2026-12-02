package de.muenchen.oss.sonar.backend.berechnung;

import java.util.UUID;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BerechnungRepository extends CrudRepository<BerechnungEntity, UUID> {

}
