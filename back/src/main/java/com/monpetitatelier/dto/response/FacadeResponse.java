package com.monpetitatelier.dto.response;

import com.monpetitatelier.entity.Facade;

public record FacadeResponse(String building, String sign, Integer bays, String accent, String wall, String door,
                             String signText) {

    /** {@code null} pour un garage qui n'a rien réglé. */
    public static FacadeResponse of(Facade facade) {
        return facade == null ? null : new FacadeResponse(facade.getBuilding().name(), facade.getSign().name(),
                facade.getBays(), facade.getAccent(), facade.getWall(), facade.getDoor(), facade.getSignText());
    }
}
