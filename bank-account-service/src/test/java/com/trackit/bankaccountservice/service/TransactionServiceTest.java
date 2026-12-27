package com.trackit.bankaccountservice.service;

import com.trackit.bankaccountservice.category.Categoriser;
import com.trackit.bankaccountservice.category.RuleBook;
import org.mockito.ArgumentCaptor;

import com.trackit.bankaccountservice.dto.TransactionCreateDTO;
import com.trackit.bankaccountservice.dto.TransactionResponseDTO;
import com.trackit.bankaccountservice.dto.TransactionUpdateDTO;
import com.trackit.bankaccountservice.dto.UncategorisedGroupResponseDTO;
import com.trackit.bankaccountservice.dto.UncategorisedGroupsResponseDTO;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.mapper.TransactionMapper;
import com.trackit.bankaccountservice.model.*;
import com.trackit.bankaccountservice.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

public class TransactionServiceTest {

    @Mock private TransactionRepository transactionRepository;
    @Mock private BankAccountRepository accountRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private RuleBook ruleBook;
    @Mock private TransactionMapper transactionMapper;
    @Mock private Categoriser categoriser;

    @InjectMocks
    private TransactionService transactionService;

    private UUID userId;
    private UUID accountId;
    private UUID transactionId;
    private BankAccount testAccount;
    private Transaction testTransaction;
    private TransactionResponseDTO testResponseDTO;
    private Category foodCategory;
    private TransactionRule lidlRule;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);

        userId = UUID.randomUUID();
        accountId = UUID.randomUUID();
        transactionId = UUID.randomUUID();

        // Build reusable test account
        testAccount = new BankAccount();
        testAccount.setUserId(userId);
        testAccount.setExternalAccountId("ext-001");
        testAccount.setCurrency("PLN");
        testAccount.setActive(true);

        // Build reusable test transaction
        testTransaction = new Transaction();
        testTransaction.setAccount(testAccount);
        testTransaction.setUserId(userId);
        testTransaction.setAmount(new BigDecimal("99.99"));
        testTransaction.setDirection(TransactionDirection.OUTBOUND);
        testTransaction.setCurrency("PLN");
        testTransaction.setBookingDate(LocalDate.now());
        testTransaction.setCategorizationStatus(CategorizationStatus.UNCATEGORIZED);
        testTransaction.setManual(false);

        // Build reusable test response DTO
        testResponseDTO = new TransactionResponseDTO();
        testResponseDTO.setId(transactionId.toString());
        testResponseDTO.setAmount("99.99");
        testResponseDTO.setDirection("OUTBOUND");

        // Build reusable food category
        foodCategory = new Category();
        foodCategory.setName("Food & Dining");
        foodCategory.setType(CategoryType.DEBIT);

        // Build reusable Lidl merchant rule
        lidlRule = new TransactionRule();
        lidlRule.setUserId(userId);
        lidlRule.setMatchField(RuleMatchField.MERCHANT);
        lidlRule.setMatchPattern("lidl");
        lidlRule.setCategory(foodCategory);
        lidlRule.setPriority(100);
        lidlRule.setActive(true);
    }

    // getTransactionById

    @Test
    public void getTransactionById_returnsDTO_whenTransactionExists() {
        when(transactionRepository.findByIdAndUserId(transactionId, userId))
                .thenReturn(Optional.of(testTransaction));
        when(transactionMapper.toResponseDTO(testTransaction)).thenReturn(testResponseDTO);

        TransactionResponseDTO result = transactionService.getTransactionById(transactionId, userId);

        assertThat(result.getAmount()).isEqualTo("99.99");
        assertThat(result.getDirection()).isEqualTo("OUTBOUND");
    }

    @Test
    public void getTransactionById_throwsException_whenTransactionNotFound() {
        when(transactionRepository.findByIdAndUserId(transactionId, userId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionService.getTransactionById(transactionId, userId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Transaction not found");
    }

    @Test
    public void getTransactionById_throwsException_whenTransactionBelongsToDifferentUser() {
        UUID differentUserId = UUID.randomUUID();
        when(transactionRepository.findByIdAndUserId(transactionId, differentUserId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionService.getTransactionById(transactionId, differentUserId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Transaction not found");
    }

    // createTransaction

    @Test
    public void createTransaction_throwsException_whenAccountDoesNotBelongToUser() {
        TransactionCreateDTO createDTO = buildCreateDTO(accountId, null);
        when(accountRepository.findByIdAndUserId(accountId, userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionService.createTransaction(userId, createDTO))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Account not found");

        verify(transactionRepository, never()).save(any());
    }

    @Test
    public void createTransaction_returnsDuplicate_whenExternalIdAlreadyExists() {
        TransactionCreateDTO createDTO = buildCreateDTO(accountId, "ext-tx-001");

        when(accountRepository.findByIdAndUserId(accountId, userId)).thenReturn(Optional.of(testAccount));
        when(transactionRepository.findByAccountIdAndExternalId(any(), eq("ext-tx-001")))
                .thenReturn(Optional.of(testTransaction));
        when(transactionMapper.toResponseDTO(testTransaction)).thenReturn(testResponseDTO);

        TransactionResponseDTO result = transactionService.createTransaction(userId, createDTO);

        assertThat(result).isEqualTo(testResponseDTO);
        // Should not save a duplicate
        verify(transactionRepository, never()).save(any());
    }

    @Test
    public void createTransaction_categorisesTheUsersTransactions_whenNoCategoryIsGiven() {
        TransactionCreateDTO createDTO = buildCreateDTO(accountId, null);
        createDTO.setMerchantName("Lidl Polska sp. z o.o.");

        when(accountRepository.findByIdAndUserId(accountId, userId)).thenReturn(Optional.of(testAccount));
        when(transactionRepository.findByAccountIdAndExternalId(any(), any())).thenReturn(Optional.empty());
        when(transactionMapper.toEntity(createDTO, testAccount, userId)).thenReturn(testTransaction);
        when(transactionRepository.save(any())).thenReturn(testTransaction);
        when(transactionMapper.toResponseDTO(testTransaction)).thenReturn(testResponseDTO);

        transactionService.createTransaction(userId, createDTO);

        verify(categoriser).categorise(userId);
    }

    @Test
    public void createTransaction_setsManualCategory_whenExplicitCategoryIdProvided() {
        UUID categoryId = UUID.randomUUID();
        TransactionCreateDTO createDTO = buildCreateDTO(accountId, null);
        createDTO.setCategoryId(categoryId);

        when(accountRepository.findByIdAndUserId(accountId, userId)).thenReturn(Optional.of(testAccount));
        when(transactionRepository.findByAccountIdAndExternalId(any(), any())).thenReturn(Optional.empty());
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(foodCategory));
        when(transactionMapper.toEntity(createDTO, testAccount, userId)).thenReturn(testTransaction);
        when(transactionRepository.save(any())).thenReturn(testTransaction);
        when(transactionMapper.toResponseDTO(testTransaction)).thenReturn(testResponseDTO);

        transactionService.createTransaction(userId, createDTO);

        assertThat(testTransaction.getCategory()).isEqualTo(foodCategory);
        assertThat(testTransaction.getCategorizationStatus()).isEqualTo(CategorizationStatus.MANUAL);
    }

    // updateTransaction

    @Test
    public void updateTransaction_appliesChangesAndReturnsDTO() {
        UUID categoryId = UUID.randomUUID();
        TransactionUpdateDTO updateDTO = new TransactionUpdateDTO();
        updateDTO.setCategoryId(categoryId);
        updateDTO.setNotes("Grocery run");

        when(transactionRepository.findByIdAndUserId(transactionId, userId))
                .thenReturn(Optional.of(testTransaction));
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(foodCategory));
        when(transactionMapper.applyUpdate(testTransaction, updateDTO, foodCategory))
                .thenReturn(testTransaction);
        when(transactionRepository.save(testTransaction)).thenReturn(testTransaction);
        when(transactionMapper.toResponseDTO(testTransaction)).thenReturn(testResponseDTO);

        transactionService.updateTransaction(transactionId, userId, updateDTO);

        verify(transactionMapper, times(1)).applyUpdate(testTransaction, updateDTO, foodCategory);
        verify(transactionRepository, times(1)).save(testTransaction);
    }

    @Test
    public void updateTransaction_throwsException_whenTransactionNotFound() {
        when(transactionRepository.findByIdAndUserId(transactionId, userId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionService.updateTransaction(transactionId, userId, new TransactionUpdateDTO()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Transaction not found");

        verify(transactionRepository, never()).save(any());
    }

    @Test
    public void updateTransaction_throwsException_whenCategoryNotFound() {
        UUID categoryId = UUID.randomUUID();
        TransactionUpdateDTO updateDTO = new TransactionUpdateDTO();
        updateDTO.setCategoryId(categoryId);

        when(transactionRepository.findByIdAndUserId(transactionId, userId))
                .thenReturn(Optional.of(testTransaction));
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionService.updateTransaction(transactionId, userId, updateDTO))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Category not found");
    }

    @Test
    public void updateTransaction_addsARuleForThePayee_whenAskedToRememberIt() {
        when(transactionMapper.toResponseDTO(any())).thenReturn(new TransactionResponseDTO());
        UUID categoryId = UUID.randomUUID();
        TransactionUpdateDTO updateDTO = new TransactionUpdateDTO();
        updateDTO.setCategoryId(categoryId);
        updateDTO.setRememberForMerchant(true);
        testTransaction.setDescription("DOP. VISA 411111******1111 PŁATNOŚĆ KARTĄ 54.20 PLN LIDL GRYFA Z1234 GDYNIA");

        when(transactionRepository.findByIdAndUserId(transactionId, userId)).thenReturn(Optional.of(testTransaction));
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(foodCategory));
        when(transactionMapper.applyUpdate(testTransaction, updateDTO, foodCategory)).thenReturn(testTransaction);
        when(transactionRepository.save(testTransaction)).thenReturn(testTransaction);
        when(ruleBook.remember(userId, testTransaction, foodCategory)).thenReturn(true);

        transactionService.updateTransaction(transactionId, userId, updateDTO);

        verify(ruleBook).remember(userId, testTransaction, foodCategory);
        verify(categoriser).categorise(userId);
    }

    @Test
    public void updateTransaction_leavesCategoriesAsTheyAre_whenThereIsNothingToRemember() {
        when(transactionMapper.toResponseDTO(any())).thenReturn(new TransactionResponseDTO());
        UUID categoryId = UUID.randomUUID();
        TransactionUpdateDTO updateDTO = new TransactionUpdateDTO();
        updateDTO.setCategoryId(categoryId);
        updateDTO.setRememberForMerchant(true);

        when(transactionRepository.findByIdAndUserId(transactionId, userId)).thenReturn(Optional.of(testTransaction));
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(foodCategory));
        when(transactionMapper.applyUpdate(testTransaction, updateDTO, foodCategory)).thenReturn(testTransaction);
        when(transactionRepository.save(testTransaction)).thenReturn(testTransaction);
        when(ruleBook.remember(userId, testTransaction, foodCategory)).thenReturn(false);

        transactionService.updateTransaction(transactionId, userId, updateDTO);

        verify(categoriser, never()).categorise(any());
    }

    @Test
    public void updateTransaction_throwsException_whenTheCategoryIsAnotherUsers() {
        UUID categoryId = UUID.randomUUID();
        TransactionUpdateDTO updateDTO = new TransactionUpdateDTO();
        updateDTO.setCategoryId(categoryId);
        foodCategory.setUserId(UUID.randomUUID());

        when(transactionRepository.findByIdAndUserId(transactionId, userId)).thenReturn(Optional.of(testTransaction));
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(foodCategory));

        assertThatThrownBy(() -> transactionService.updateTransaction(transactionId, userId, updateDTO))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(transactionRepository, never()).save(any());
    }

    // deleteTransaction

    @Test
    public void deleteTransaction_deletesWhenManual() {
        testTransaction.setManual(true);
        when(transactionRepository.findByIdAndUserId(transactionId, userId))
                .thenReturn(Optional.of(testTransaction));

        transactionService.deleteTransaction(transactionId, userId);

        verify(transactionRepository, times(1)).delete(testTransaction);
    }

    @Test
    public void deleteTransaction_throwsException_whenTransactionIsNotManual() {
        testTransaction.setManual(false);
        when(transactionRepository.findByIdAndUserId(transactionId, userId))
                .thenReturn(Optional.of(testTransaction));

        assertThatThrownBy(() -> transactionService.deleteTransaction(transactionId, userId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("manual");

        verify(transactionRepository, never()).delete(any(Transaction.class));
    }

    @Test
    public void deleteTransaction_throwsException_whenTransactionNotFound() {
        when(transactionRepository.findByIdAndUserId(transactionId, userId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionService.deleteTransaction(transactionId, userId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Transaction not found");
    }

    // getUncategorisedGroups

    @Test
    public void getUncategorisedGroups_groupsAsRememberingWouldSortThem_largestFirst() {
        Transaction shop1 = open(1, TransactionDirection.OUTBOUND, "SKLEP MERKUS", null);
        Transaction shop2 = open(3, TransactionDirection.OUTBOUND, "Sklep Merkus", null);
        Transaction shop3 = open(2, TransactionDirection.OUTBOUND, "SKLEP MERKUS", null);
        //The same account however it's written, and money coming back is a group of its own
        Transaction friend1 = open(4, TransactionDirection.OUTBOUND, "Jan", "PL99109000000000000000000001");
        Transaction friend2 = open(5, TransactionDirection.OUTBOUND, "JAN KOWALSKI", "99 1090 0000 0000 0000 0000 0001");
        Transaction back = open(6, TransactionDirection.INBOUND, "Jan", "PL99109000000000000000000001");
        Transaction nothing = open(7, TransactionDirection.OUTBOUND, null, null);
        when(transactionRepository.findByUserIdAndCategoryIsNullAndRepaysIsNull(userId))
                .thenReturn(List.of(shop1, shop2, shop3, friend1, friend2, back, nothing));
        when(transactionMapper.toResponseDTO(any())).thenAnswer(call -> {
            TransactionResponseDTO dto = new TransactionResponseDTO();
            dto.setId(((Transaction) call.getArgument(0)).getId().toString());
            return dto;
        });

        UncategorisedGroupsResponseDTO groups = transactionService.getUncategorisedGroups(userId, List.of());

        assertThat(groups.transactionCount()).isEqualTo(7);
        assertThat(groups.groups()).extracting(UncategorisedGroupResponseDTO::count).containsExactly(3, 2, 1, 1);
        UncategorisedGroupResponseDTO shop = groups.groups().getFirst();
        assertThat(shop.payee()).isEqualTo("Sklep Merkus");
        assertThat(shop.latest()).extracting(TransactionResponseDTO::getId)
                .containsExactly(shop2.getId().toString(), shop3.getId().toString(), shop1.getId().toString());
        assertThat(groups.groups().get(1).payee()).isEqualTo("JAN KOWALSKI");
        //Of the groups of one, the newest first
        assertThat(groups.groups().get(2).latest().getFirst().getId()).isEqualTo(nothing.getId().toString());
    }

    @Test
    public void getUncategorisedGroups_leavesOutOtherAccounts_whenSomeAreChosen() {
        testAccount.setId(accountId);
        Transaction mine = open(1, TransactionDirection.OUTBOUND, "SKLEP MERKUS", null);
        BankAccount other = new BankAccount();
        other.setId(UUID.randomUUID());
        Transaction elsewhere = open(2, TransactionDirection.OUTBOUND, "SKLEP MERKUS", null);
        elsewhere.setAccount(other);
        when(transactionRepository.findByUserIdAndCategoryIsNullAndRepaysIsNull(userId)).thenReturn(List.of(mine, elsewhere));
        when(transactionMapper.toResponseDTO(any())).thenReturn(testResponseDTO);

        UncategorisedGroupsResponseDTO groups = transactionService.getUncategorisedGroups(userId, List.of(accountId));

        assertThat(groups.transactionCount()).isEqualTo(1);
    }

    private Transaction open(int day, TransactionDirection direction, String merchant, String counterparty) {
        Transaction transaction = new Transaction();
        transaction.setId(UUID.randomUUID());
        transaction.setAccount(testAccount);
        transaction.setUserId(userId);
        transaction.setAmount(new BigDecimal("10.00"));
        transaction.setDirection(direction);
        transaction.setCurrency("PLN");
        transaction.setBookingDate(LocalDate.of(2026, 12, day));
        transaction.setMerchantName(merchant);
        transaction.setPayee(merchant);
        transaction.setCounterpartyAccount(counterparty);
        return transaction;
    }

    // reapplyRules

    @Test
    public void reapplyRules_categorisesAgain_andCountsWhatChanged() {
        when(categoriser.categorise(userId)).thenReturn(3);

        assertThat(transactionService.reapplyRules(userId)).isEqualTo(3);
    }

    private TransactionCreateDTO buildCreateDTO(UUID accountId, String externalId) {
        TransactionCreateDTO dto = new TransactionCreateDTO();
        dto.setAccountId(accountId);
        dto.setExternalId(externalId);
        dto.setAmount(new BigDecimal("99.99"));
        dto.setDirection(TransactionDirection.OUTBOUND);
        dto.setCurrency("PLN");
        dto.setBookingDate(LocalDate.now());
        return dto;
    }
}