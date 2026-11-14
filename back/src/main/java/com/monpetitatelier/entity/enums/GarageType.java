package com.monpetitatelier.entity.enums;

public enum GarageType {
    AUTO("Atelier automobile"),
    MOTO("Atelier moto"),
    CYCLE("Atelier vélo"),
    MULTI("Atelier auto et vélo");

    private final String label;

    GarageType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
