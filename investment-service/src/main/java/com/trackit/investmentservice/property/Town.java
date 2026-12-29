package com.trackit.investmentservice.property;

//id: its number in the TERYT register (SIMC), always seven digits
public record Town(String id, String name, String commune, String county, String voivodeship) {

    //What tells it apart from others with the same name
    public String where() {
        return isCity() ? voivodeship : commune + ", " + voivodeship;
    }

    //A city that is a county of its own, such as Gdynia
    boolean isCity() {
        return name.equals(county);
    }

    boolean isSeatOfItsCommune() {
        return name.equals(commune);
    }
}
