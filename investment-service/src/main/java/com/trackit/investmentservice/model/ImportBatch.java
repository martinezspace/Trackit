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

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "import_batches")
public class ImportBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    //Which account this import belongs to
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false)
    private InvestmentAccount account;

    //Original filename uploaded by user - useful for display and debug
    @NotBlank
    @Size(max = 255)
    @Column(name = "filename", nullable = false, length = 255)
    private String filename;

    //S3 key where file is stored, for now nullable until I configure AWS
    @Size(max = 512)
    @Column(name = "s3_key", length = 512)
    private String s3Key;

    //Which broker format was detected, decideds which parser runs
    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "format", nullable = false, length = 50)
    private BrokerFormat brokerFormat;

    //Lifecycle status of the import
    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ImportStatus status = ImportStatus.PENDING;

    //Counts - null until the import finishes
    @Column(name = "new_count")
    private Integer newCount;

    @Column(name = "duplicate_count")
    private Integer duplicateCount;

    @Column(name = "skipped_count")
    private Integer skippedCount;

    @Column(name = "failed_count")
    private Integer failedCount;

    //Rows of a kind the parser doesn't know
    @Column(name = "unknown_count")
    private Integer unknownCount;

    //Shares held after the import that differ from what the file lists
    @Column(name = "mismatch_count")
    private Integer mismatchCount;

    //Why the whole file failed - single rows are in ImportIssue
    @Size(max = 255)
    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    //null until COMPLETED or FAILED
    @Column(name = "finished_at")
    private Instant finishedAt;

    //Updated with every saved row, see ImportRecoveryJob
    @Column(name = "last_progress_at", nullable = false)
    private Instant lastProgressAt = Instant.now();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
