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
@Table(name = "berechnung_flaechenabschnitt")
@Getter
@Setter
@ToString(callSuper = true)
@NoArgsConstructor
public class BerechnungFlaechenabschnittEntity extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @Column(nullable = false)
    private int wocheBeginn;

    @Column(nullable = false)
    private int wocheEnde;

    @Column(nullable = false)
    private int wocheDauer;

    @Column(nullable = false, precision = 12, scale = 2)
    @NotNull private BigDecimal gebuehr;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "flaechenabschnitt_id", nullable = false)
    @OrderColumn(name = "sort_order", nullable = false)
    @Setter(AccessLevel.NONE)
    @ToString.Exclude
    private List<BerechnungFlaechenpostenEntity> posten = new ArrayList<>();

    public List<BerechnungFlaechenpostenEntity> getPosten() {
        return Collections.unmodifiableList(posten);
    }

    public void addPosten(final BerechnungFlaechenpostenEntity flaechenposten) {
        posten.add(flaechenposten);
    }

}
