package de.muenchen.oss.sonar.backend.projekt;

import de.muenchen.oss.sonar.backend.common.BaseEntity;
import de.muenchen.oss.sonar.backend.stadtbezirk.Stadtbezirk;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
@Table(name = "projekt")
@Getter
@Setter
@ToString(callSuper = true)
@NoArgsConstructor
public class ProjektEntity extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @Column(nullable = false, length = 20)
    @NotNull @Size(min = 1, max = 20) private String projektnummer;

    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    @NotNull private ProjektArt projektArt;

    @Column(nullable = false, length = 100)
    @Enumerated(EnumType.STRING)
    @NotNull private Stadtbezirk stadtbezirk;

    @Column(nullable = false)
    @NotNull private LocalDate abrechnungBeginn;

    @Column(nullable = false)
    @NotNull private LocalDate abrechnungEnde;

    @Column(name = "vorgaenger_projekt_id", unique = true)
    private UUID vorgaengerProjektId;

    @Column(nullable = false)
    private boolean verknuepfungAbgelehnt;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "projekt_id", nullable = false)
    @OrderColumn(name = "sort_order", nullable = false)
    @BatchSize(size = 25)
    @Setter(AccessLevel.NONE)
    @ToString.Exclude
    @NotEmpty private List<ProjektAdresseEntity> adressen = new ArrayList<>();

    public List<ProjektAdresseEntity> getAdressen() {
        return Collections.unmodifiableList(adressen);
    }

    public void addAdresse(final ProjektAdresseEntity adresse) {
        adressen.add(adresse);
    }

}
