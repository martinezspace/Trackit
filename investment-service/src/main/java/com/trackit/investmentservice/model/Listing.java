package com.trackit.investmentservice.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

//One place and currency an instrument trades in
//e.g. the same ETF is SXR8 in EUR and CSPX in USD
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "listings")
public class Listing {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "instrument_id", nullable = false)
    private Instrument instrument;

    //Nullable - PPK funds have no ticker
    @Size(max = 20)
    @Column(name = "ticker", length = 20)
    private String ticker;

    @Size(max = 50)
    @Column(name = "exchange", length = 50)
    private String exchange;

    //Nullable - unknown until a file or price provider says so
    @Size(min = 3, max = 3)
    @Column(name = "currency", length = 3)
    private String currency;

    //The listing used for prices - exactly one per instrument
    @Column(name = "is_primary", nullable = false)
    private boolean primary;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
