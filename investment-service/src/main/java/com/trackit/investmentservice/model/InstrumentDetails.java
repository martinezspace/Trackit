package com.trackit.investmentservice.model;

//What an instrument is for one user: their own answer, or our guess until they confirmed it
public record InstrumentDetails(InstrumentType type, String country, boolean confirmed) {

    //choice is null when the user never said anything about it
    public static InstrumentDetails of(Instrument instrument, UserInstrument choice) {
        return choice != null && choice.isConfirmed()
                ? new InstrumentDetails(choice.getType(), choice.getCountry(), true)
                : new InstrumentDetails(instrument.getInstrumentType(), instrument.getCountry(), false);
    }
}
