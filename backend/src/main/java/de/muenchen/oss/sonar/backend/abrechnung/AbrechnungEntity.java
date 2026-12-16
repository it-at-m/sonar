package de.muenchen.oss.sonar.backend.abrechnung;

import de.muenchen.oss.sonar.backend.common.BaseEntity;
import de.muenchen.oss.sonar.backend.widerspruch.WiderspruchEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "abrechnung")
@Getter
@Setter
@ToString(callSuper = true)
@NoArgsConstructor
// The Nutzungsobjekte, the Positionen and the Masten all hang off the same column of this table.
@SuppressWarnings("PMD.AvoidDuplicateLiterals")
public class AbrechnungEntity extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @Column(name = "projekt_id", nullable = false)
    @NotNull private UUID projektId;

    @Column(nullable = false)
    @NotNull @Min(1) private Integer versionsnummer;

    @Column(name = "vorgaenger_abrechnung_id", unique = true)
    private UUID vorgaengerAbrechnungId;

    @Column(nullable = false, length = 10)
    @NotNull @Size(min = 1, max = 10) private String geschaeftspartnerId;

    @Column(nullable = false)
    private boolean zustellungsbevollmaechtigterGenutzt;

    @Column(length = 10)
    @Size(min = 1, max = 10) private String zustellungsbevollmaechtigterId;

    @Enumerated(EnumType.STRING)
    @Column(length = 50)
    private ZustellungsbevollmaechtigterTyp zustellungsbevollmaechtigterTyp;

    @Column(nullable = false)
    @NotNull private LocalDate zeitraumVon;

    @Column(nullable = false)
    @NotNull private LocalDate zeitraumBis;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @NotNull private AbrechnungsArt abrechnungsArt;

    @Column(nullable = false, precision = 5, scale = 2)
    @NotNull @DecimalMin("0") @Digits(integer = 3, fraction = 2) private BigDecimal verwaltungsgebuehr;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "widerspruch_id")
    @ToString.Exclude
    private WiderspruchEntity widerspruch;

    @ManyToMany(cascade = CascadeType.PERSIST)
    @JoinTable(
            name = "abrechnung_nutzungsobjekt",
            joinColumns = @JoinColumn(name = "abrechnung_id", nullable = false),
            inverseJoinColumns = @JoinColumn(name = "nutzungsobjekt_id", nullable = false),
            uniqueConstraints = @UniqueConstraint(
                    name = "uq_abrechnung_nutzungsobjekt__nutzungsobjekt_id",
                    columnNames = { "abrechnung_id", "nutzungsobjekt_id" }
            )
    )
    @OrderColumn(name = "sort_order", nullable = false)
    @BatchSize(size = 25)
    @Setter(AccessLevel.NONE)
    @ToString.Exclude
    @NotEmpty private List<NutzungsobjektEntity> nutzungsobjekte = new ArrayList<>();

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "abrechnung_id", nullable = false)
    @OrderColumn(name = "sort_order", nullable = false)
    @BatchSize(size = 25)
    @Setter(AccessLevel.NONE)
    @ToString.Exclude
    private List<AbrechnungPositionEntity> positionen = new ArrayList<>();

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "abrechnung_id", nullable = false)
    @OrderColumn(name = "sort_order", nullable = false)
    @BatchSize(size = 25)
    @Setter(AccessLevel.NONE)
    @ToString.Exclude
    private List<AbrechnungMastEntity> masten = new ArrayList<>();

    public List<NutzungsobjektEntity> getNutzungsobjekte() {
        return Collections.unmodifiableList(nutzungsobjekte);
    }

    public void addNutzungsobjekt(final NutzungsobjektEntity nutzungsobjekt) {
        nutzungsobjekte.add(nutzungsobjekt);
    }

    public List<AbrechnungPositionEntity> getPositionen() {
        return Collections.unmodifiableList(positionen);
    }

    public void addPosition(final AbrechnungPositionEntity position) {
        positionen.add(position);
    }

    public List<AbrechnungMastEntity> getMasten() {
        return Collections.unmodifiableList(masten);
    }

    public void addMast(final AbrechnungMastEntity mast) {
        masten.add(mast);
    }

}
