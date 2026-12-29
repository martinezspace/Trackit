package com.trackit.investmentservice.model;

//What an instrument is for one user: their own answer, or our guess until they confirmed it
//okiTaxFree: whether it counts towards the tax-free amount on an OKI. Null when the user has to say.
public record InstrumentDetails(InstrumentType type, String country, boolean confirmed, Boolean okiTaxFree) {

    private static final String POLAND = "PL";

    //choice is null when the user never said anything about it
    public static InstrumentDetails of(Instrument instrument, UserInstrument choice) {
        //Nothing to ask about: we made it ourselves. On an OKI only a part of the tax-free amount is for these (OkiTax).
        if (instrument.getInstrumentType() == InstrumentType.TREASURY_BOND) {
            return new InstrumentDetails(InstrumentType.TREASURY_BOND, POLAND, true, true);
        }
        boolean confirmed = choice != null && choice.isConfirmed();
        InstrumentType type = confirmed ? choice.getType() : instrument.getInstrumentType();
        String country = confirmed ? choice.getCountry() : instrument.getCountry();
        Boolean answer = confirmed ? choice.getOkiTaxFree() : null;
        return new InstrumentDetails(type, country, confirmed,
                answer != null ? answer : guessOkiTaxFree(type, country, instrument.getIsin()));
    }

    //The law asks whether a company's share capital is in PLN (art. 26 of the act on OKI). The ISIN's country is close
    //to that, but a foreign company can have it in PLN. Funds and bonds can't be told apart by anything we know.
    private static Boolean guessOkiTaxFree(InstrumentType type, String country, String isin) {
        if (type != InstrumentType.STOCK) return null;
        if (isin != null) return isin.startsWith(POLAND);
        return country == null ? null : country.equals(POLAND);
    }
}
