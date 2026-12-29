package com.trackit.investmentservice.property;

import java.time.LocalDate;

//A flat that was sold, from the register of prices. Nothing in it says who sold or bought it.
public record Sale(double north, double east, double area, double price, LocalDate date) {

    public double pricePerMetre() {
        return price / area;
    }
}
