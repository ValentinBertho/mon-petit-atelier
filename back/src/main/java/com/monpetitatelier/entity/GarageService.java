package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.ServiceCategory;
import com.monpetitatelier.util.MoneyMath;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/** Une ligne de la liste de prix de l'atelier : prestation, pièce ou main d'œuvre. */
@Entity
@Table(name = "garage_services")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GarageService extends BaseEntity {

    @Column(nullable = false)
    private String name;

    @Column(length = 1000)
    private String description;

    /** Durée du rendez-vous. Absente d'une ligne qui ne se réserve pas (pièce, main d'œuvre). */
    @Column(name = "duration_minutes")
    private Integer durationMinutes;

    /** Prix TTC, celui que voit le client. Va de pair avec {@link #priceHt} : voir {@link #priceFromTtc}. */
    @Column(name = "estimated_price", precision = 10, scale = 2)
    private BigDecimal estimatedPrice;

    /** Prix HT, repris sur les devis, les OR et les factures. */
    @Column(name = "price_ht", precision = 10, scale = 2)
    private BigDecimal priceHt;

    @Builder.Default
    @Column(name = "tva_rate", precision = 5, scale = 2, nullable = false)
    private BigDecimal tvaRate = new BigDecimal("20.00");

    /** PART, LABOR ou OTHER (forfait). */
    @Builder.Default
    @Column(name = "line_type", length = 20, nullable = false)
    private String lineType = "OTHER";

    /** Proposée à l'agenda et à la réservation en ligne. */
    @Builder.Default
    @Column(nullable = false)
    private boolean bookable = true;

    @Column(nullable = false)
    private boolean active = true;

    /** Catégorie commune à tous les ateliers, facultative : le nom de la prestation reste libre. */
    @Enumerated(EnumType.STRING)
    @Column(name = "category", length = 40)
    private ServiceCategory category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "garage_id", nullable = false)
    private Garage garage;

    /** Prix saisi TTC : le HT en découle. */
    public void priceFromTtc(BigDecimal ttc, BigDecimal rate) {
        this.tvaRate = rate;
        this.estimatedPrice = ttc;
        this.priceHt = MoneyMath.htFromTtc(ttc, rate);
    }

    /** Prix saisi HT : le TTC en découle. */
    public void priceFromHt(BigDecimal ht, BigDecimal rate) {
        this.tvaRate = rate;
        this.priceHt = ht;
        this.estimatedPrice = ht == null ? null : MoneyMath.lineTtc(ht, rate);
    }
}
