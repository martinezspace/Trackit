package com.trackit.investmentservice.dto;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

//What the chosen accounts brought in during one calendar year, and the tax on it, in the main currency
@Getter
@Setter
public class IncomeResponseDTO {

    private String currency;
    private int year;
    //The first year with any transaction, so that no earlier one is offered
    private int firstYear;
    //What instruments paid out, as it arrived on the account. The interest of treasury bonds is in it too.
    @Nullable private String dividends;
    //On cash that waited on the accounts
    @Nullable private String interest;
    //Of what was sold, with losses taken off
    @Nullable private String saleProfit;
    //Fees written in the brokers' files. Those of trades are in the profit already.
    @Nullable private String costs;
    //All twelve, January first
    private List<MonthResponseDTO> months;
    //Who paid the most first
    private List<PayerResponseDTO> payers;
    //Null when none of the accounts is taxed every year
    @Nullable private TaxResponseDTO tax;

    @Getter
    @Setter
    public static class MonthResponseDTO {

        //2026-01
        private String month;
        @Nullable private String dividends;
    }

    @Getter
    @Setter
    public static class PayerResponseDTO {

        private String instrumentId;
        private String name;
        @Nullable private String ticker;
        @Nullable private String amount;
        //On how many days something came
        private int times;
        //Held at the end of the year, or now
        private String quantity;
        //Of what is held then. Null when nothing is, or its worth isn't known.
        @Nullable private String valuePct;
    }

    //An estimate of Belka tax for the year (BelkaTax). Worked out in PLN and shown at today's rate.
    @Getter
    @Setter
    public static class TaxResponseDTO {

        //Sales that brought more than was paid, and those that brought less. The second is negative or 0.
        @Nullable private String saleGains;
        @Nullable private String saleLosses;
        //Before tax
        @Nullable private String dividends;
        //By brokers and abroad, off the dividends
        @Nullable private String taken;
        @Nullable private String toPay;
    }
}
