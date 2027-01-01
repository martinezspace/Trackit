package com.trackit.bankaccountservice.repository;

import com.trackit.bankaccountservice.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
public class TransactionRepositoryTest {

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private BankAccountRepository bankAccountRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private BankConnectionRepository bankConnectionRepository;

    private UUID userId;
    private UUID otherUserId;
    private BankAccount account;
    private Transaction inboundLarge;
    private Transaction outboundSmall;
    private Transaction outboundManual;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        otherUserId = UUID.randomUUID();

        BankConnection conn = new BankConnection();
        conn.setUserId(userId);
        conn.setInstitutionId("MONZO_GB");
        conn.setCountry("PL");
        conn.setInstitutionName("Monzo");
        conn.setStatus(ConnectionStatus.ACTIVE);
        bankConnectionRepository.save(conn);

        account = new BankAccount();
        account.setConnection(conn);
        account.setUserId(userId);
        account.setExternalAccountId("ext-001");
        account.setName("Current Account");
        account.setCurrency("PLN");
        account.setActive(true);
        bankAccountRepository.save(account);

        inboundLarge = new Transaction();
        inboundLarge.setAccount(account);
        inboundLarge.setUserId(userId);
        inboundLarge.setExternalId("ext-tx-001");
        inboundLarge.setAmount(new BigDecimal("5000.00"));
        inboundLarge.setDirection(TransactionDirection.INBOUND);
        inboundLarge.setCurrency("PLN");
        inboundLarge.setBookingDate(LocalDate.now());
        inboundLarge.setCategorizationStatus(CategorizationStatus.UNCATEGORIZED);
        transactionRepository.save(inboundLarge);

        outboundSmall = new Transaction();
        outboundSmall.setAccount(account);
        outboundSmall.setUserId(userId);
        outboundSmall.setExternalId("ext-tx-002");
        outboundSmall.setAmount(new BigDecimal("29.99"));
        outboundSmall.setDirection(TransactionDirection.OUTBOUND);
        outboundSmall.setCurrency("PLN");
        outboundSmall.setBookingDate(LocalDate.now().minusDays(1));
        outboundSmall.setCategorizationStatus(CategorizationStatus.AUTO);
        transactionRepository.save(outboundSmall);

        // Manual transaction - can be deleted by user
        outboundManual = new Transaction();
        outboundManual.setAccount(account);
        outboundManual.setUserId(userId);
        outboundManual.setAmount(new BigDecimal("100.00"));
        outboundManual.setDirection(TransactionDirection.OUTBOUND);
        outboundManual.setCurrency("PLN");
        outboundManual.setBookingDate(LocalDate.now().minusDays(2));
        outboundManual.setCategorizationStatus(CategorizationStatus.MANUAL);
        outboundManual.setManual(true);
        transactionRepository.save(outboundManual);

        // Transaction for otherUserId - should never appear in userId queries
        BankConnection otherConn = new BankConnection();
        otherConn.setUserId(otherUserId);
        otherConn.setInstitutionId("ING_PL");
        otherConn.setCountry("PL");
        otherConn.setInstitutionName("ING");
        otherConn.setStatus(ConnectionStatus.ACTIVE);
        bankConnectionRepository.save(otherConn);

        BankAccount otherAccount = new BankAccount();
        otherAccount.setConnection(otherConn);
        otherAccount.setUserId(otherUserId);
        otherAccount.setExternalAccountId("ext-other");
        otherAccount.setName("Other Account");
        otherAccount.setCurrency("EUR");
        otherAccount.setActive(true);
        bankAccountRepository.save(otherAccount);

        Transaction otherUserTx = new Transaction();
        otherUserTx.setAccount(otherAccount);
        otherUserTx.setUserId(otherUserId);
        otherUserTx.setAmount(new BigDecimal("50.00"));
        otherUserTx.setDirection(TransactionDirection.OUTBOUND);
        otherUserTx.setCurrency("EUR");
        otherUserTx.setBookingDate(LocalDate.now());
        otherUserTx.setCategorizationStatus(CategorizationStatus.UNCATEGORIZED);
        transactionRepository.save(otherUserTx);
    }

    // findByIdAndUserId

    @Test
    void findFiltered_findsAnAmount_wholeOnesWithAnyGrosze() {
        assertThat(AmountSearch.of("114,80")).contains(new AmountSearch(new BigDecimal("114.80"), new BigDecimal("114.80")));
        assertThat(AmountSearch.of("-1 400.5")).contains(new AmountSearch(new BigDecimal("1400.5"), new BigDecimal("1400.59")));
        assertThat(AmountSearch.of("250")).contains(new AmountSearch(new BigDecimal("250.0"), new BigDecimal("250.99")));
        assertThat(AmountSearch.of("Lidl 5")).isEmpty();
    }

    @Test
    public void findByIdAndUserId_returnsTransaction_whenOwnershipMatches() {
        Optional<Transaction> result = transactionRepository
                .findByIdAndUserId(inboundLarge.getId(), userId);

        assertThat(result).isPresent();
        assertThat(result.get().getAmount()).isEqualByComparingTo("5000.00");
    }

    @Test
    public void findByIdAndUserId_returnsEmpty_whenWrongUserId() {
        Optional<Transaction> result = transactionRepository
                .findByIdAndUserId(inboundLarge.getId(), otherUserId);

        assertThat(result).isEmpty();
    }

    @Test
    public void findByIdAndUserId_returnsEmpty_whenTransactionDoesNotExist() {
        Optional<Transaction> result = transactionRepository
                .findByIdAndUserId(UUID.randomUUID(), userId);

        assertThat(result).isEmpty();
    }

    // findByAccountIdAndExternalId

    @Test
    public void findByAccountIdAndExternalId_returnsTransaction_forDeduplication() {
        Optional<Transaction> result = transactionRepository
                .findByAccountIdAndExternalId(account.getId(), "ext-tx-001");

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(inboundLarge.getId());
    }

    @Test
    public void findByAccountIdAndExternalId_returnsEmpty_whenNotFound() {
        Optional<Transaction> result = transactionRepository
                .findByAccountIdAndExternalId(account.getId(), "ext-nonexistent");

        assertThat(result).isEmpty();
    }

    // findFiltered

    @Test
    public void findFiltered_noFilters_returnsAllTransactionsForUser() {
        Page<Transaction> result = transactionRepository.findFiltered(userId, filter(null, null, null, null, null, null, null),
                PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getContent()).allMatch(t -> t.getUserId().equals(userId));
    }

    @Test
    public void findFiltered_doesNotReturnOtherUsersTransactions() {
        Page<Transaction> result = transactionRepository.findFiltered(userId, filter(null, null, null, null, null, null, null),
                PageRequest.of(0, 10));

        assertThat(result.getContent()).noneMatch(t -> t.getUserId().equals(otherUserId));
    }

    @Test
    public void findFiltered_byDirection_returnsOnlyInbound() {
        Page<Transaction> result = transactionRepository.findFiltered(userId, filter(null, null, TransactionDirection.INBOUND, null, null, null, null),
                PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).allMatch(t -> t.getDirection() == TransactionDirection.INBOUND);
    }

    @Test
    public void findFiltered_byDirection_returnsOnlyOutbound() {
        Page<Transaction> result = transactionRepository.findFiltered(userId, filter(null, null, TransactionDirection.OUTBOUND, null, null, null, null),
                PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getContent()).allMatch(t -> t.getDirection() == TransactionDirection.OUTBOUND);
    }

    @Test
    public void findFiltered_byMinAmount_returnsOnlyAboveThreshold() {
        Page<Transaction> result = transactionRepository.findFiltered(userId, filter(null, null, null, null, null, new BigDecimal("100.00"), null), PageRequest.of(0, 10));

        assertThat(result.getContent()).allMatch(t -> t.getAmount().compareTo(new BigDecimal("100.00")) >= 0);
        assertThat(result.getTotalElements()).isEqualTo(2);
    }

    @Test
    public void findFiltered_byMaxAmount_returnsOnlyBelowThreshold() {
        Page<Transaction> result = transactionRepository.findFiltered(userId, filter(null, null, null, null, null, null, new BigDecimal("100.00")), PageRequest.of(0, 10));

        assertThat(result.getContent()).allMatch(t -> t.getAmount().compareTo(new BigDecimal("100.00")) <= 0);
        assertThat(result.getTotalElements()).isEqualTo(2);
    }

    @Test
    public void findFiltered_byDateRange_returnsOnlyInRange() {
        Page<Transaction> result = transactionRepository.findFiltered(userId, filter(null, null, null, LocalDate.now().minusDays(1), LocalDate.now(), null, null), PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(2);
    }

    @Test
    public void findFiltered_orderedByBookingDateDesc() {
        Page<Transaction> result = transactionRepository.findFiltered(userId, filter(null, null, null, null, null, null, null),
                PageRequest.of(0, 10));

        List<LocalDate> dates = result.getContent().stream()
                .map(Transaction::getBookingDate).toList();
        for (int i = 0; i < dates.size() - 1; i++) {
            assertThat(dates.get(i)).isAfterOrEqualTo(dates.get(i + 1));
        }
    }

    @Test
    public void findFiltered_allFiltersTogether_returnsOnlyFullMatch() {
        Category groceries = new Category();
        groceries.setUserId(userId);
        groceries.setName("Groceries");
        groceries.setType(CategoryType.DEBIT);
        categoryRepository.save(groceries);
        outboundSmall.setCategory(groceries);
        transactionRepository.save(outboundSmall);

        Page<Transaction> result = transactionRepository.findFiltered(userId, filter(account.getId(), groceries.getId(), TransactionDirection.OUTBOUND, LocalDate.now().minusDays(7), LocalDate.now(), new BigDecimal("10.00"), new BigDecimal("50.00")), PageRequest.of(0, 10));

        assertThat(result.getContent()).extracting(Transaction::getId)
                .containsExactly(outboundSmall.getId());
    }

    @Test
    public void findFiltered_byAccount_returnsEmpty_whenAccountBelongsToOtherUser() {
        Page<Transaction> result = transactionRepository.findFiltered(otherUserId, filter(account.getId(), null, null, null, null, null, null), PageRequest.of(0, 10));

        assertThat(result.getContent()).isEmpty();
    }

    @Test
    public void findFiltered_keepsStableOrderAcrossPages_whenBookedOnSameDay() {
        LocalDate sameDay = LocalDate.now().minusDays(30);
        for (int i = 0; i < 7; i++) {
            Transaction transaction = new Transaction();
            transaction.setAccount(account);
            transaction.setUserId(userId);
            transaction.setAmount(new BigDecimal("10.00"));
            transaction.setDirection(TransactionDirection.OUTBOUND);
            transaction.setCurrency("PLN");
            transaction.setBookingDate(sameDay);
            transactionRepository.save(transaction);
        }

        List<String> ids = new ArrayList<>();
        for (int page = 0; page < 4; page++) {
            transactionRepository.findFiltered(userId, filter(null, null, null, sameDay, sameDay, null, null),
                PageRequest.of(page, 2))
                    .forEach(t -> ids.add(t.getId().toString()));
        }

        assertThat(ids).hasSize(7).doesNotHaveDuplicates()
                .isSortedAccordingTo(Comparator.reverseOrder());
    }

    // findByUserIdAndCategorizationStatus

    @Test
    public void findByUserIdAndCategorizationStatus_returnsUncategorized() {
        Page<Transaction> result = transactionRepository.findByUserIdAndCategorizationStatus(
                userId, CategorizationStatus.UNCATEGORIZED, PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(inboundLarge.getId());
    }

    @Test
    public void findByUserIdAndCategorizationStatus_returnsManual() {
        Page<Transaction> result = transactionRepository.findByUserIdAndCategorizationStatus(
                userId, CategorizationStatus.MANUAL, PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).isManual()).isTrue();
    }

    @Test
    void findFiltered_leavesOutPersonalOnes_onlyWhenAsked() {
        outboundSmall.setHousehold(false);
        inboundLarge.setHousehold(true);
        transactionRepository.saveAllAndFlush(List.of(outboundSmall, inboundLarge));
        Pageable firstPage = PageRequest.of(0, 20);

        TransactionFilter forPartner = new TransactionFilter(null, null, false, null, null, null, null, null, null, null,
                true);
        assertThat(transactionRepository.findFiltered(userId, forPartner, firstPage))
                .contains(inboundLarge, outboundManual).doesNotContain(outboundSmall);
        assertThat(transactionRepository.findFiltered(userId, filter(null, null, null, null, null, null, null), firstPage))
                .contains(outboundSmall);
    }

    private static TransactionFilter filter(UUID accountId, UUID categoryId, TransactionDirection direction,
                                            LocalDate from, LocalDate to, BigDecimal minAmount, BigDecimal maxAmount) {
        return new TransactionFilter(accountId == null ? null : List.of(accountId), categoryId, false, null, direction,
                null, from, to, minAmount, maxAmount, false);
    }
}
