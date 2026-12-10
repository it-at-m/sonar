package de.muenchen.oss.sonar.backend.berechnung;

import de.muenchen.oss.sonar.backend.common.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Entity
@Table(name = "berechnung_ueberspannungsadresse")
@Getter
@Setter
@ToString(callSuper = true)
@NoArgsConstructor
public class BerechnungUeberspannungsadresseEntity extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "nutzungsobjekt_id", nullable = false)
    @NotNull private UUID nutzungsobjektId;

    @Column(nullable = false, precision = 12, scale = 2)
    @NotNull private BigDecimal gebuehr;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "ueberspannungsadresse_id", nullable = false)
    @OrderColumn(name = "sort_order", nullable = false)
    @Setter(AccessLevel.NONE)
    @ToString.Exclude
    private List<BerechnungUeberspannungsabschnittEntity> abschnitte = new ArrayList<>();

    public List<BerechnungUeberspannungsabschnittEntity> getAbschnitte() {
        return Collections.unmodifiableList(abschnitte);
    }

    public void addAbschnitt(final BerechnungUeberspannungsabschnittEntity abschnitt) {
        abschnitte.add(abschnitt);
    }

}
