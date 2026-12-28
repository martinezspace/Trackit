package com.trackit.investmentservice.csv;

/** What a company does to its shares: splits, mergers, spin-offs. Splits come with the prices, for every broker alike. */
final class CompanyChange {

    static final String REASON = "A change the company made to its shares, such as a split or a merger. "
            + "TrackIt gets splits with the prices, and the others aren't supported yet";

    private CompanyChange() {
    }
}
