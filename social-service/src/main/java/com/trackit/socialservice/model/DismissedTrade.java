package com.trackit.socialservice.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

//A trade the user chose not to write about
@Entity
@Table(name = "dismissed_trades")
@IdClass(DismissedTrade.Key.class)
@Getter
@NoArgsConstructor
public class DismissedTrade {

    @Id
    private UUID userId;

    @Id
    private UUID tradeId;

    private LocalDateTime dismissedAt;

    public DismissedTrade(UUID userId, UUID tradeId, LocalDateTime dismissedAt) {
        this.userId = userId;
        this.tradeId = tradeId;
        this.dismissedAt = dismissedAt;
    }

    public record Key(UUID userId, UUID tradeId) implements Serializable {
        public Key() {
            this(null, null);
        }
    }
}
