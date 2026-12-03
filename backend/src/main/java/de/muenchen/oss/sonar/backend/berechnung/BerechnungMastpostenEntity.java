package de.muenchen.oss.sonar.backend.berechnung;

import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Mastzahlstufe;
import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Mastzeitindex;
import de.muenchen.oss.sonar.backend.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Entity
@Table(name = "berechnung_mastposten")
@Getter
@Setter
@ToString(callSuper = true)
@NoArgsConstructor
public class BerechnungMastpostenEntity extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @NotNull private Mastzahlstufe gebuehrenstufe;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @NotNull private Mastzeitindex zeitindex;

    @Column(nullable = false, precision = 12, scale = 2)
    @NotNull private BigDecimal gebuehr;

}
