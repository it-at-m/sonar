package de.muenchen.oss.sonar.backend.berechnung;

import de.muenchen.oss.sonar.backend.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Entity
@Table(name = "berechnung_flaechenverteilung")
@Getter
@Setter
@ToString(callSuper = true)
@NoArgsConstructor
public class BerechnungFlaechenverteilungEntity extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "nutzungsobjekt_id", nullable = false)
    @NotNull private UUID nutzungsobjektId;

    @Column(nullable = false, precision = 12, scale = 2)
    @NotNull private BigDecimal flaecheQm;

}
