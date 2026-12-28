package com.trackit.bankaccountservice.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

//One statement file. It's read while the request waits, because statement files are small.
@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "import_batches")
public class ImportBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    //Empty when the file couldn't be read far enough to know its account
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id")
    private BankAccount account;

    //Null when TrackIt doesn't recognise the file
    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private StatementFormat format;

    @Column(nullable = false)
    private String filename;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ImportStatus status;

    @Column(name = "new_count")
    private Integer newCount;

    @Column(name = "duplicate_count")
    private Integer duplicateCount;

    @Column(name = "failed_count")
    private Integer failedCount;

    //Null when the file's balances couldn't be checked
    @Column(name = "mismatch_count")
    private Integer mismatchCount;

    //Payments that weren't settled yet, so they were left out
    @Column(name = "pending_count")
    private Integer pendingCount;

    //Why the whole file failed. Never contains the file's values.
    @Column(name = "failure_reason")
    private String failureReason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
