package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.FacadeBuilding;
import com.monpetitatelier.entity.enums.FacadeSign;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Façade choisie par le gérant pour sa page publique. Absente tant qu'il n'a rien réglé : le site la
 * dessine alors d'après le nom et le code postal ({@code front/src/app/core/facade/facade.mjs}).
 */
@Embeddable
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Facade {

    @Enumerated(EnumType.STRING)
    @Column(name = "facade_building", length = 20)
    private FacadeBuilding building;

    @Enumerated(EnumType.STRING)
    @Column(name = "facade_sign", length = 20)
    private FacadeSign sign;

    /** Portes d'atelier, de 1 à 3. */
    @Column(name = "facade_bays")
    private Integer bays;

    /** Couleur de l'enseigne et des boutons de la page, en #RRGGBB comme les deux suivantes. */
    @Column(name = "facade_accent", length = 7)
    private String accent;

    @Column(name = "facade_wall", length = 7)
    private String wall;

    @Column(name = "facade_door", length = 7)
    private String door;

    /** Texte de l'enseigne. Vide : le nom du garage. */
    @Column(name = "facade_sign_text", length = 40)
    private String signText;
}
