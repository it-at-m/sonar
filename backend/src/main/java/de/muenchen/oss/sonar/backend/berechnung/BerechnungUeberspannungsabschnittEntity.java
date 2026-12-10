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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Entity
@Table(name = "berechnung_ueberspannungsabschnitt")
@Getter
@Setter
@ToString(callSuper = true)
@NoArgsConstructor
public class BerechnungUeberspannungsabschnittEntity extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @Column(nullable = false)
    private int monatBeginn;

    @Column(nullable = false)
    private int monatEnde;

    @Column(nullable = false)
    private int monatDauer;

    @Column(nullable = false, precision = 12, scale = 2)
    @NotNull private BigDecimal gebuehr;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "ueberspannungsabschnitt_id", nullable = false)
    @OrderColumn(name = "sort_order", nullable = false)
    @Setter(AccessLevel.NONE)
    @ToString.Exclude
    private List<BerechnungMastpostenEntity> posten = new ArrayList<>();

    public List<BerechnungMastpostenEntity> getPosten() {
        return Collections.unmodifiableList(posten);
    }

    public void addPosten(final BerechnungMastpostenEntity mastposten) {
        posten.add(mastposten);
    }

}
