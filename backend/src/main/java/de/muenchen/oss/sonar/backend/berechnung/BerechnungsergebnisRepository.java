package de.muenchen.oss.sonar.backend.berechnung;

import java.util.UUID;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BerechnungsergebnisRepository extends CrudRepository<BerechnungsergebnisEntity, UUID> {

}
