package com.trackit.socialservice.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

//An investment account its owner's followers see, under its public name, or its kind and broker without one
@Entity
@Table(name = "shared_accounts")
@IdClass(SharedAccount.Key.class)
@Getter
@Setter
@NoArgsConstructor
public class SharedAccount {

    @Id
    private UUID userId;

    @Id
    private UUID accountId;

    private String publicName;

    @CreationTimestamp
    private LocalDateTime sharedAt;

    public SharedAccount(UUID userId, UUID accountId) {
        this.userId = userId;
        this.accountId = accountId;
    }

    public record Key(UUID userId, UUID accountId) implements Serializable {
        public Key() {
            this(null, null);
        }
    }
}
