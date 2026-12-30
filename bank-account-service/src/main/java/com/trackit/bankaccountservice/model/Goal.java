package com.trackit.bankaccountservice.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "goals")
public class Goal {

    public enum AccountSource { BANK, INVESTMENT }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private GoalKind kind;

    @Column(length = 100)
    private String name;

    private BigDecimal target;

    //Of usual spending, for an emergency fund
    private Integer months;

    //Of the target and of what's saved
    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "due_on")
    private LocalDate dueOn;

    @Column(name = "account_id")
    private UUID accountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_source", length = 10)
    private AccountSource accountSource;

    //As the user typed it in, when no account is chosen
    private BigDecimal saved;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
