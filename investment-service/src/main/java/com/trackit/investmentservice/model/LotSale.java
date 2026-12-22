package com.trackit.investmentservice.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

//The part of a sale that came out of one lot
//Calculated by LotCalculator, like Lot
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "lot_sales")
public class LotSale {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false)
    private InvestmentAccount account;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "instrument_id", nullable = false)
    private Instrument instrument;

    //Null when more was sold than was ever bought, e.g. the import doesn't reach back far enough
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lot_id")
    private Lot lot;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_transaction_id", nullable = false)
    private InvestmentTransaction saleTransaction;

    @Column(name = "sold_on", nullable = false)
    private LocalDate soldOn;

    //In the shares of that day, before any later split
    @Column(name = "quantity", nullable = false, precision = 24, scale = 10)
    private BigDecimal quantity;

    //In the account's currency. Null when unknown.
    @Column(name = "proceeds", precision = 20, scale = 4)
    private BigDecimal proceeds;

    @Column(name = "cost", precision = 20, scale = 4)
    private BigDecimal cost;

    @Column(name = "profit", precision = 20, scale = 4)
    private BigDecimal profit;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "proceeds_pln", precision = 20, scale = 4)
    private BigDecimal proceedsPln;

    @Column(name = "cost_pln", precision = 20, scale = 4)
    private BigDecimal costPln;

    @Column(name = "profit_pln", precision = 20, scale = 4)
    private BigDecimal profitPln;

    //Not sold but moved to another broker, so nothing was earned on it here
    public boolean isMovedOut() {
        return saleTransaction != null && saleTransaction.isMovedOut();
    }
}
