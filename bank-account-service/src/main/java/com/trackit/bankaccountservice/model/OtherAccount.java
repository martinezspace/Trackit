package com.trackit.bankaccountservice.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

//Whether an account number seen in transactions is the user's, as they said it. It isn't one of their accounts here.
@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "other_accounts")
public class OtherAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    //As Categoriser.compact writes it
    @Column(nullable = false, updatable = false, length = 50)
    private String number;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private OtherAccountAnswer answer;

    @Column(name = "answered_at", nullable = false)
    private Instant answeredAt;
}
