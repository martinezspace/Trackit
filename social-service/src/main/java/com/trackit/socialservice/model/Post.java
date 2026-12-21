package com.trackit.socialservice.model;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

//A post about one trade, as it was when posted
@Entity
@Table(name = "posts")
@Getter
@Setter
@NoArgsConstructor
public class Post {

    @Id
    private UUID id;

    private UUID authorId;
    private UUID tradeId;
    //BUY or SELL
    private String side;
    private LocalDate tradedOn;
    private UUID instrumentId;
    private String instrumentName;
    private String ticker;
    //The account it was in, as followers saw it named. Null on posts from before accounts were shared one by one.
    private String accountType;
    private String broker;
    private String accountName;
    private BigDecimal percentBefore;
    private BigDecimal percentAfter;
    private String body;
    private LocalDateTime publishedAt;
    private LocalDateTime editedAt;

    //Empty unless the author shares their portfolio in posts
    @ElementCollection
    @CollectionTable(name = "post_split", joinColumns = @JoinColumn(name = "post_id"))
    @OrderColumn(name = "position")
    private List<Share> split = new ArrayList<>();

    //One holding, or the cash when it has no instrument, before and after the trade. Null when not held.
    @Embeddable
    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Share {
        @Column(name = "instrument_id")
        private UUID instrumentId;
        private String name;
        private String ticker;
        private BigDecimal percentBefore;
        private BigDecimal percentAfter;
    }
}
