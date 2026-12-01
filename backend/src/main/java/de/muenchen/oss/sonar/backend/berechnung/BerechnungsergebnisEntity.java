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
import java.time.LocalDate;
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
@Table(name = "berechnungsergebnis")
@Getter
@Setter
@ToString(callSuper = true)
@NoArgsConstructor
public class BerechnungsergebnisEntity extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "abrechnung_id", nullable = false, unique = true)
    @NotNull private UUID abrechnungId;

    @Column(nullable = false)
    @NotNull private LocalDate abrechnungszeitraumVon;

    @Column(nullable = false)
    @NotNull private LocalDate abrechnungszeitraumBis;

    @Column(nullable = false, precision = 12, scale = 2)
    @NotNull private BigDecimal gebuehrFlaechen;

    @Column(nullable = false, precision = 12, scale = 2)
    @NotNull private BigDecimal gebuehrUeberspannungen;

    @Column(nullable = false, precision = 12, scale = 2)
    @NotNull private BigDecimal gebuehrVerwaltung;

    @Column(nullable = false, precision = 12, scale = 2)
    @NotNull private BigDecimal gebuehrGesamt;

    @Column(nullable = false, precision = 12, scale = 2)
    @NotNull private BigDecimal gebuehrZahlung;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "berechnungsergebnis_id", nullable = false)
    @OrderColumn(name = "sort_order", nullable = false)
    @Setter(AccessLevel.NONE)
    @ToString.Exclude
    private List<BerechnungFlaechenabschnittEntity> flaechenabschnitte = new ArrayList<>();

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "berechnungsergebnis_id", nullable = false)
    @OrderColumn(name = "sort_order", nullable = false)
    @Setter(AccessLevel.NONE)
    @ToString.Exclude
    private List<BerechnungUeberspannungsadresseEntity> ueberspannungsadressen = new ArrayList<>();

    public List<BerechnungFlaechenabschnittEntity> getFlaechenabschnitte() {
        return Collections.unmodifiableList(flaechenabschnitte);
    }

    public void addFlaechenabschnitt(final BerechnungFlaechenabschnittEntity flaechenabschnitt) {
        flaechenabschnitte.add(flaechenabschnitt);
    }

    public List<BerechnungUeberspannungsadresseEntity> getUeberspannungsadressen() {
        return Collections.unmodifiableList(ueberspannungsadressen);
    }

    public void addUeberspannungsadresse(final BerechnungUeberspannungsadresseEntity ueberspannungsadresse) {
        ueberspannungsadressen.add(ueberspannungsadresse);
    }

}
