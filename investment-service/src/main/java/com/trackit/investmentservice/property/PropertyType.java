package com.trackit.investmentservice.property;

public enum PropertyType {
    FLAT,
    HOUSE,
    LAND,
    OTHER;

    //The register has too few houses with their area, and land differs too much from one plot to the next
    public boolean canBeEstimated() {
        return this == FLAT;
    }
}
