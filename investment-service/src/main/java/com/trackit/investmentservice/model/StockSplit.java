package com.trackit.investmentservice.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

//Every sharesBefore old shares became sharesAfter new ones
//Two numbers instead of one ratio, because 1 for 3 has no exact decimal
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "stock_splits")
public class StockSplit {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "instrument_id", nullable = false)
    private Instrument instrument;

    //The first day the share trades at its new price
    @Column(name = "split_date", nullable = false)
    private LocalDate splitDate;

    @Column(name = "shares_before", nullable = false, precision = 20, scale = 10)
    private BigDecimal sharesBefore;

    @Column(name = "shares_after", nullable = false, precision = 20, scale = 10)
    private BigDecimal sharesAfter;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public BigDecimal toNewQuantity(BigDecimal oldQuantity) {
        return oldQuantity.multiply(sharesAfter).divide(sharesBefore, 10, RoundingMode.HALF_UP);
    }

    public BigDecimal toNewPrice(BigDecimal oldPrice) {
        return oldPrice.multiply(sharesBefore).divide(sharesAfter, 8, RoundingMode.HALF_UP);
    }
}
