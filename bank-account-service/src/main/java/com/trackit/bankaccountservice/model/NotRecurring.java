package com.trackit.bankaccountservice.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

//Payments to someone that look recurring, but the user said they aren't
@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "not_recurring")
public class NotRecurring {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    //In lower case, because banks write the same name in different ways
    @Column(nullable = false)
    private String payee;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "answered_at", nullable = false)
    private Instant answeredAt;
}
