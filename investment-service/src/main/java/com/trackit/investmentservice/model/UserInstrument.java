package com.trackit.investmentservice.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

//What one user said about an instrument. Instruments are shared, so this never changes the instrument itself.
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "user_instruments")
public class UserInstrument {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @NotNull
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "instrument_id", nullable = false, updatable = false)
    private Instrument instrument;

    //Null until the user confirmed what it is
    @Enumerated(EnumType.STRING)
    @Column(name = "type", length = 20)
    private InstrumentType type;

    //Can stay null after that, when the user doesn't know either
    @Size(min = 2, max = 2)
    @Column(name = "country", length = 2)
    private String country;

    //Whether it counts towards the tax-free amount on an OKI. Null until the user said so, see InstrumentDetails.
    @Column(name = "oki_tax_free")
    private Boolean okiTaxFree;

    //The user said both are the same, so their transactions count for this one
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "merged_into_id")
    private Instrument mergedInto;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public boolean isConfirmed() {
        return type != null;
    }
}
