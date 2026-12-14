package com.trackit.investmentservice.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

//What one broker calls an instrument, for files without an ISIN
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "instrument_aliases")
public class InstrumentAlias {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 50)
    private BrokerFormat source;

    //Nullable - PPK funds are only known by name
    @Size(max = 50)
    @Column(name = "raw_ticker", length = 50)
    private String rawTicker;

    @NotBlank
    @Size(max = 255)
    @Column(name = "raw_name", nullable = false, length = 255)
    private String rawName;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "instrument_id", nullable = false)
    private Instrument instrument;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
