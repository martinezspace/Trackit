package com.trackit.investmentservice.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

//One purchase, and how much of it is still held
//Calculated by LotCalculator - never edit it directly, change the transactions and recalculate
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "lots")
public class Lot {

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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transaction_id", nullable = false)
    private InvestmentTransaction transaction;

    @Column(name = "opened_on", nullable = false)
    private LocalDate openedOn;

    //In today's shares, so later splits are included
    @Column(name = "quantity", nullable = false, precision = 24, scale = 10)
    private BigDecimal quantity;

    @Column(name = "remaining", nullable = false, precision = 24, scale = 10)
    private BigDecimal remaining;

    //In the account's currency. Null when the exchange rate is missing.
    @Column(name = "cost", precision = 20, scale = 4)
    private BigDecimal cost;

    //The part of cost that belongs to what is still held
    @Column(name = "remaining_cost", precision = 20, scale = 4)
    private BigDecimal remainingCost;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "cost_pln", precision = 20, scale = 4)
    private BigDecimal costPln;

    @Column(name = "remaining_cost_pln", precision = 20, scale = 4)
    private BigDecimal remainingCostPln;
}
