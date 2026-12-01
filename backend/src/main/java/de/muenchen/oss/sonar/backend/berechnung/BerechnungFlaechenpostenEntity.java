package de.muenchen.oss.sonar.backend.berechnung;

import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Flaechengroessenstufe;
import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Flaechenzeitindex;
import de.muenchen.oss.sonar.backend.common.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
@Table(name = "berechnung_flaechenposten")
@Getter
@Setter
@ToString(callSuper = true)
@NoArgsConstructor
public class BerechnungFlaechenpostenEntity extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @NotNull private Flaechengroessenstufe gebuehrenstufe;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @NotNull private Flaechenzeitindex zeitindex;

    @Column(nullable = false)
    private boolean aufschlag50prozent;

    @Column(nullable = false)
    private int flaecheQm;

    @Column(nullable = false, precision = 12, scale = 2)
    @NotNull private BigDecimal gebuehr;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "flaechenposten_id", nullable = false)
    @OrderColumn(name = "sort_order", nullable = false)
    @Setter(AccessLevel.NONE)
    @ToString.Exclude
    private List<BerechnungFlaechenverteilungEntity> verteilung = new ArrayList<>();

    public List<BerechnungFlaechenverteilungEntity> getVerteilung() {
        return Collections.unmodifiableList(verteilung);
    }

    public void addVerteilung(final BerechnungFlaechenverteilungEntity flaechenverteilung) {
        verteilung.add(flaechenverteilung);
    }

}
