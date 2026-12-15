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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "instruments")
public class Instrument {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    //Nullable - ppk funds and some internal instruments dont have an ISIN
    //ISIN is always exactly 12 characters
    @Size(min = 12, max = 12, message = "ISIN must be exactly 12 characters")
    @Column(name = "isin", unique = true, length = 12)
    private String isin;

    @NotBlank
    @Size(max = 255)
    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private InstrumentType instrumentType;

    //Nullable e.g. PL, US, DE
    @Size(min = 2, max = 2)
    @Column(name = "country", length = 2)
    private String country;

    //False when it was created from a broker's name alone, without an ISIN.
    //What the user says about it is in UserInstrument.
    @Column(name = "is_confirmed", nullable = false)
    private boolean confirmed;

    @OneToMany(mappedBy = "instrument", cascade = CascadeType.ALL)
    private List<Listing> listings = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    //The first listing becomes the primary one
    public Listing addListing(String ticker, String exchange, String currency) {
        Listing listing = new Listing();
        listing.setInstrument(this);
        listing.setTicker(ticker);
        listing.setExchange(exchange);
        listing.setCurrency(currency);
        listing.setPrimary(listings.isEmpty());
        listings.add(listing);
        return listing;
    }

    public Listing getPrimaryListing() {
        return listings.stream()
                .filter(Listing::isPrimary)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Instrument has no listing: " + id));
    }

    //Shown to users and sent to price-worker, always from the primary listing
    public String getTicker() {
        return getPrimaryListing().getTicker();
    }

    public String getExchange() {
        return getPrimaryListing().getExchange();
    }

    public String getCurrency() {
        return getPrimaryListing().getCurrency();
    }
}
