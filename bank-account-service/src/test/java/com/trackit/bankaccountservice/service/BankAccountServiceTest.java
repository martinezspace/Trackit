package com.trackit.bankaccountservice.service;

import com.trackit.bankaccountservice.category.Categoriser;
import com.trackit.bankaccountservice.category.RuleBook;
import com.trackit.bankaccountservice.category.RuleLearner;
import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.repository.CategoryRepository;
import com.trackit.bankaccountservice.repository.GoalRepository;
import com.trackit.bankaccountservice.repository.ImportBatchRepository;
import com.trackit.bankaccountservice.repository.ImportIssueRepository;
import com.trackit.bankaccountservice.repository.SyncLogRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import org.mockito.Spy;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import com.trackit.bankaccountservice.dto.BankAccountCreateDTO;
import com.trackit.bankaccountservice.dto.BankAccountResponseDTO;
import com.trackit.bankaccountservice.dto.BankAccountUpdateDTO;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.mapper.BankAccountMapper;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.BankConnection;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.BankConnectionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

public class BankAccountServiceTest {

    @Mock
    private BankAccountRepository bankAccountRepository;

    @Mock
    private BankConnectionRepository bankConnectionRepository;

    @Mock
    private BankAccountMapper bankAccountMapper;

    @Mock private TransactionRepository transactionRepository;
    @Mock private ImportBatchRepository importBatchRepository;
    @Mock private ImportIssueRepository importIssueRepository;
    @Mock private SyncLogRepository syncLogRepository;
    @Mock private GoalRepository goalRepository;
    @Mock private Categoriser categoriser;
    @Mock private CategoryRepository categoryRepository;
    @Mock private RuleBook ruleBook;
    @Mock private RuleLearner ruleLearner;
    @Spy private Clock clock = Clock.fixed(Instant.parse("2026-12-19T10:00:00Z"), ZoneOffset.UTC);

    @InjectMocks
    private BankAccountService bankAccountService;

    private UUID userId;
    private UUID accountId;
    private UUID connectionId;
    private BankAccount testAccount;
    private BankConnection testConnection;
    private BankAccountResponseDTO testResponseDTO;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);

        userId = UUID.randomUUID();
        accountId = UUID.randomUUID();
        connectionId = UUID.randomUUID();

        testConnection = new BankConnection();
        testConnection.setUserId(userId);
        testConnection.setInstitutionId("MONZO_GB");
        testConnection.setCountry("PL");
        testConnection.setInstitutionName("Monzo");

        // Build reusable test entity
        testAccount = new BankAccount();
        testAccount.setConnection(testConnection);
        testAccount.setUserId(userId);
        testAccount.setExternalAccountId("ext-001");
        testAccount.setName("Current Account");
        testAccount.setCurrency("PLN");
        testAccount.setActive(true);

        // Build reusable test response DTO
        testResponseDTO = new BankAccountResponseDTO();
        testResponseDTO.setId(accountId.toString());
        testResponseDTO.setName("Current Account");
        testResponseDTO.setCurrency("PLN");
        testResponseDTO.setActive(true);
    }

    // getAllAccountsForUser

    @Test
    public void getAllAccountsForUser_returnsListOfDTOs() {
        when(bankAccountRepository.findByUserId(userId))
                .thenReturn(List.of(testAccount));
        when(bankAccountMapper.toResponseDTO(testAccount))
                .thenReturn(testResponseDTO);

        List<BankAccountResponseDTO> result = bankAccountService.getAllAccountsForUser(userId);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Current Account");
    }

    @Test
    public void getAllAccountsForUser_returnsEmptyList_whenUserHasNoAccounts() {
        when(bankAccountRepository.findByUserId(userId)).thenReturn(List.of());

        List<BankAccountResponseDTO> result = bankAccountService.getAllAccountsForUser(userId);

        assertThat(result).isEmpty();
    }

    // getAccountById

    @Test
    public void getAccountById_returnsDTO_whenAccountExists() {
        when(bankAccountRepository.findByIdAndUserId(accountId, userId))
                .thenReturn(Optional.of(testAccount));
        when(bankAccountMapper.toResponseDTO(testAccount)).thenReturn(testResponseDTO);

        BankAccountResponseDTO result = bankAccountService.getAccountById(accountId, userId);

        assertThat(result.getName()).isEqualTo("Current Account");
    }

    @Test
    public void getAccountById_throwsException_whenAccountNotFound() {
        when(bankAccountRepository.findByIdAndUserId(accountId, userId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> bankAccountService.getAccountById(accountId, userId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Account not found");
    }

    @Test
    public void getAccountById_throwsException_whenAccountBelongsToDifferentUser() {
        UUID differentUserId = UUID.randomUUID();
        when(bankAccountRepository.findByIdAndUserId(accountId, differentUserId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> bankAccountService.getAccountById(accountId, differentUserId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Account not found");
    }

    // createAccount

    @Test
    public void createAccount_savesAndReturnsDTO_whenConnectionBelongsToUser() {
        BankAccountCreateDTO createDTO = new BankAccountCreateDTO();
        createDTO.setConnectionId(connectionId);
        createDTO.setExternalAccountId("ext-001");
        createDTO.setName("Current Account");

        when(bankConnectionRepository.findByIdAndUserId(connectionId, userId))
                .thenReturn(Optional.of(testConnection));
        when(bankAccountRepository.findByConnectionIdAndExternalAccountId(any(), eq("ext-001")))
                .thenReturn(Optional.empty());
        when(bankAccountMapper.toEntity(createDTO, testConnection, userId)).thenReturn(testAccount);
        when(bankAccountRepository.save(testAccount)).thenReturn(testAccount);
        when(bankAccountMapper.toResponseDTO(testAccount)).thenReturn(testResponseDTO);

        BankAccountResponseDTO result = bankAccountService.createAccount(userId, createDTO);

        assertThat(result.getName()).isEqualTo("Current Account");
        verify(bankAccountRepository, times(1)).save(testAccount);
    }

    @Test
    public void createAccount_throwsException_whenConnectionDoesNotBelongToUser() {
        BankAccountCreateDTO createDTO = new BankAccountCreateDTO();
        createDTO.setConnectionId(connectionId);

        when(bankConnectionRepository.findByIdAndUserId(connectionId, userId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> bankAccountService.createAccount(userId, createDTO))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Connection not found");

        verify(bankAccountRepository, never()).save(any());
    }

    @Test
    public void createAccount_returnsExistingAccount_whenExternalIdAlreadyImported() {
        BankAccountCreateDTO createDTO = new BankAccountCreateDTO();
        createDTO.setConnectionId(connectionId);
        createDTO.setExternalAccountId("ext-001");

        when(bankConnectionRepository.findByIdAndUserId(connectionId, userId))
                .thenReturn(Optional.of(testConnection));
        when(bankAccountRepository.findByConnectionIdAndExternalAccountId(any(), eq("ext-001")))
                .thenReturn(Optional.of(testAccount));
        when(bankAccountMapper.toResponseDTO(testAccount)).thenReturn(testResponseDTO);

        BankAccountResponseDTO result = bankAccountService.createAccount(userId, createDTO);

        assertThat(result).isEqualTo(testResponseDTO);
        // Should not save a duplicate
        verify(bankAccountRepository, never()).save(any());
    }

    // updateAccount

    @Test
    public void updateAccount_appliesChangesAndReturnsDTO() {
        BankAccountUpdateDTO updateDTO = new BankAccountUpdateDTO();
        updateDTO.setDisplayName("My Monzo Account");

        BankAccountResponseDTO updatedResponse = new BankAccountResponseDTO();
        updatedResponse.setDisplayName("My Monzo Account");

        when(bankAccountRepository.findByIdAndUserId(accountId, userId))
                .thenReturn(Optional.of(testAccount));
        when(bankAccountMapper.applyUpdate(testAccount, updateDTO)).thenReturn(testAccount);
        when(bankAccountRepository.save(testAccount)).thenReturn(testAccount);
        when(bankAccountMapper.toResponseDTO(testAccount)).thenReturn(updatedResponse);

        BankAccountResponseDTO result = bankAccountService.updateAccount(accountId, userId, updateDTO);

        assertThat(result.getDisplayName()).isEqualTo("My Monzo Account");
        verify(bankAccountMapper, times(1)).applyUpdate(testAccount, updateDTO);
        verify(bankAccountRepository, times(1)).save(testAccount);
    }

    @Test
    public void updateAccount_throwsException_whenAccountNotFound() {
        when(bankAccountRepository.findByIdAndUserId(accountId, userId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> bankAccountService.updateAccount(accountId, userId, new BankAccountUpdateDTO()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Account not found");

        verify(bankAccountRepository, never()).save(any());
    }

    // updateBalance

    @Test
    public void updateBalance_updatesBalanceFieldsAndSaves() {
        when(bankAccountRepository.findByIdAndUserId(accountId, userId))
                .thenReturn(Optional.of(testAccount));
        when(bankAccountRepository.save(testAccount)).thenReturn(testAccount);
        when(bankAccountMapper.toResponseDTO(testAccount)).thenReturn(testResponseDTO);

        bankAccountService.updateBalance(accountId, userId, new BigDecimal("1500.00"), new BigDecimal("1200.00"));

        assertThat(testAccount.getCurrentBalance()).isEqualByComparingTo("1500.00");
        assertThat(testAccount.getAvailableBalance()).isEqualByComparingTo("1200.00");
        assertThat(testAccount.getBalanceUpdatedAt()).isNotNull();
        verify(bankAccountRepository, times(1)).save(testAccount);
    }

    @Test
    public void updateBalance_throwsException_whenAccountNotFound() {
        when(bankAccountRepository.findByIdAndUserId(accountId, userId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> bankAccountService.updateBalance(accountId, userId, BigDecimal.TEN, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Account not found");
    }

    // closeAccount, reopenAccount, deleteAccount

    @Test
    public void closeAccount_hidesItFromToday() {
        when(bankAccountRepository.findByIdAndUserId(accountId, userId)).thenReturn(Optional.of(testAccount));

        bankAccountService.closeAccount(accountId, userId);

        assertThat(testAccount.isActive()).isFalse();
        assertThat(testAccount.getClosedOn()).isEqualTo(LocalDate.of(2026, 12, 19));
        verify(bankAccountRepository).save(testAccount);
    }

    @Test
    public void reopenAccount_bringsItBack() {
        testAccount.setActive(false);
        testAccount.setClosedOn(LocalDate.of(2026, 1, 1));
        when(bankAccountRepository.findByIdAndUserId(accountId, userId)).thenReturn(Optional.of(testAccount));

        bankAccountService.reopenAccount(accountId, userId);

        assertThat(testAccount.isActive()).isTrue();
        assertThat(testAccount.getClosedOn()).isNull();
    }

    @Test
    public void closeAccount_throwsException_whenAccountNotFound() {
        when(bankAccountRepository.findByIdAndUserId(accountId, userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bankAccountService.closeAccount(accountId, userId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Account not found");

        verify(bankAccountRepository, never()).save(any());
    }

    @Test
    public void deleteAccount_keepsItsNumberAsTheUsers_soTransfersToItStayTheirOwn() {
        Category ownTransfer = new Category();
        testAccount.setIban("PL99109000000000000000000001");
        when(bankAccountRepository.findByIdAndUserId(accountId, userId)).thenReturn(Optional.of(testAccount));
        when(categoryRepository.findByCode("OWN_TRANSFER")).thenReturn(Optional.of(ownTransfer));

        bankAccountService.deleteAccount(accountId, userId);

        verify(ruleBook).rememberAccount(eq(userId), eq("PL99109000000000000000000001"), any(), eq(ownTransfer));
        verify(transactionRepository).deleteByAccountId(testAccount.getId());
        verify(bankAccountRepository).delete(testAccount);
        verify(categoriser).categorise(userId);
    }

    @Test
    public void deleteAccount_learnsRulesFromTheCategoriesChosen_beforeItsTransactionsGo() {
        when(bankAccountRepository.findByIdAndUserId(accountId, userId)).thenReturn(Optional.of(testAccount));

        bankAccountService.deleteAccount(accountId, userId);

        var order = inOrder(ruleLearner, transactionRepository);
        order.verify(ruleLearner).learn(userId);
        order.verify(transactionRepository).deleteByAccountId(testAccount.getId());
    }

    @Test
    public void deleteAccount_throwsException_whenAccountNotFound() {
        when(bankAccountRepository.findByIdAndUserId(accountId, userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bankAccountService.deleteAccount(accountId, userId))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(transactionRepository, never()).deleteByAccountId(any());
        verify(bankAccountRepository, never()).delete(any());
    }
}
