package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.TransactionType;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

//Raw data parsed from a CSV row
//Not JPA entity just a data carrier between parser and ImportProcessingService
@Getter
@Builder(toBuilder = true)
public class ParsedTransaction {
    private final int rowNumber;
    private final String externalId;
    private final TransactionType transactionType;
    //In Polish time, because tax and exchange rates go by the Polish date
    private final LocalDate transactionDate;
    //Nullable - not every file has a time
    private final LocalTime transactionTime;

    //All nullable - deposits and similar have no instrument
    private final String isin;
    private final String ticker;
    private final String instrumentName;
    //Null when the file doesn't say
    private final InstrumentType instrumentType;

    //The broker's ID of the purchase, also on sales from it. Null when the file doesn't say.
    private final String positionId;

    private final BigDecimal quantity;
    private final BigDecimal price;
    //Nullable - null means the file doesn't say
    private final String priceCurrency;

    private final BigDecimal amount;
    //Nullable - null means the account's own currency
    private final String currency;

    private final BigDecimal fee;
    private final BigDecimal tax;
    private final String taxCurrency;
}
