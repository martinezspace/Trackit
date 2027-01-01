package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.category.CategoryKind;
import com.trackit.bankaccountservice.connection.ConnectionConfig;
import com.trackit.bankaccountservice.dto.RepaymentsResponseDTO;
import com.trackit.bankaccountservice.dto.RepaymentsResponseDTO.RepaymentResponseDTO;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.fx.Rates;
import com.trackit.bankaccountservice.fx.RatesClient;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.CategorizationStatus;
import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.model.CategoryType;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.CategoryRepository;
import com.trackit.bankaccountservice.repository.TransactionFilter;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.trackit.bankaccountservice.model.TransactionDirection.INBOUND;
import static com.trackit.bankaccountservice.model.TransactionDirection.OUTBOUND;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import({RepaymentService.class, SharedExpenses.class, ConnectionConfig.class})
class RepaymentServiceTest {

    @Autowired private RepaymentService service;
    @Autowired private TransactionRepository repository;
    @Autowired private BankAccountRepository accountRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private TestEntityManager entityManager;
    @MockitoBean private RatesClient ratesClient;

    private final UUID userId = UUID.randomUUID();
    private BankAccount main;
    private Transaction house;

    @BeforeEach
    void setUp() {
        main = account(userId);
        house = add(main, OUTBOUND, "4000", "EUR", "2026-06-12", "Booking", "TRAVEL");
        when(ratesClient.since(any())).thenReturn(new Rates(List.of(
                new Rates.Rate("EUR", LocalDate.of(2026, 4, 1), new BigDecimal("4.00")))));
    }

    @Test
    void find_offersMoneyFromPeopleAroundThatTime_theChosenFirst_thenTheLargest() {
        Transaction small = add(main, INBOUND, "40", "PLN", "2026-06-20", "Ola", "FAMILY_FRIENDS");
        Transaction early = add(main, INBOUND, "1000", "PLN", "2026-04-13", "Jan", null);
        Transaction late = add(main, INBOUND, "1750", "PLN", "2026-09-10", "Ewa", "OTHER_INCOME");
        Transaction chosen = add(main, INBOUND, "100", "EUR", "2026-06-13", "Max", null);
        service.save(userId, house.getId(), List.of(chosen.getId()));
        //Not from friends, too early, too late, and more than the house cost
        add(main, INBOUND, "9000", "PLN", "2026-06-10", "Firma", "SALARY");
        add(main, INBOUND, "500", "PLN", "2026-06-10", "Jan Testowy", "OWN_TRANSFER");
        add(main, INBOUND, "1000", "PLN", "2026-04-12", "Jan", null);
        add(main, INBOUND, "1000", "PLN", "2026-09-11", "Jan", null);
        add(main, INBOUND, "16001", "PLN", "2026-06-13", "Dealer", null);
        add(main, OUTBOUND, "1000", "PLN", "2026-06-13", "Sklep", null);

        RepaymentsResponseDTO found = service.find(userId, house.getId(), "PLN");

        assertThat(found.cost()).isEqualTo("16000.00");
        assertThat(found.payments()).extracting(RepaymentResponseDTO::id).containsExactly(
                chosen.getId().toString(), late.getId().toString(), early.getId().toString(), small.getId().toString());
        assertThat(found.payments()).extracting(RepaymentResponseDTO::worth)
                .containsExactly("400.00", "1750.00", "1000.00", "40.00");
        assertThat(found.payments()).extracting(RepaymentResponseDTO::chosen).containsExactly(true, false, false, false);
    }

    @Test
    void find_saysTheWorthIsUnknown_withoutRates() {
        add(main, INBOUND, "1000", "PLN", "2026-06-13", "Jan", null);
        when(ratesClient.since(any())).thenReturn(Rates.none());

        RepaymentsResponseDTO found = service.find(userId, house.getId(), "PLN");

        assertThat(found.cost()).isNull();
        assertThat(found.payments()).extracting(RepaymentResponseDTO::worth).containsExactly("1000.00");
    }

    @Test
    void save_replacesWhatWasChosen_andMovesAPaymentFromAnotherExpense() {
        Transaction car = add(main, OUTBOUND, "500", "PLN", "2026-06-14", "Car", null);
        Transaction one = add(main, INBOUND, "100", "PLN", "2026-06-15", "Jan", null);
        Transaction two = add(main, INBOUND, "200", "PLN", "2026-06-15", "Ewa", null);
        service.save(userId, house.getId(), List.of(one.getId(), two.getId()));

        service.save(userId, house.getId(), List.of(two.getId()));
        service.save(userId, car.getId(), List.of(two.getId()));

        assertThat(repository.findByRepays_Id(house.getId())).isEmpty();
        assertThat(repository.findByRepays_Id(car.getId())).containsExactly(two);
        assertThat(one.getRepays()).isNull();
    }

    @Test
    void save_isRefused_forWhatIsntSpentOrReceived_andForAnotherUsersMoney() {
        Transaction received = add(main, INBOUND, "100", "PLN", "2026-06-15", "Jan", null);
        Transaction moved = add(main, OUTBOUND, "100", "PLN", "2026-06-15", "Jan", "OWN_TRANSFER");
        UUID stranger = UUID.randomUUID();
        Transaction theirs = add(account(stranger), INBOUND, "100", "PLN", "2026-06-15", "Jan", null);

        assertThatThrownBy(() -> service.save(userId, received.getId(), List.of())).hasMessage(RepaymentService.NOT_AN_EXPENSE);
        assertThatThrownBy(() -> service.save(userId, moved.getId(), List.of())).hasMessage(RepaymentService.NOT_AN_EXPENSE);
        assertThatThrownBy(() -> service.save(userId, house.getId(), List.of(moved.getId())))
                .hasMessage(RepaymentService.NOT_RECEIVED);
        assertThatThrownBy(() -> service.save(userId, house.getId(), List.of(theirs.getId())))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.find(stranger, house.getId(), "PLN")).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deletingTheExpense_leavesTheMoneyToCountByItself() {
        Transaction payment = add(main, INBOUND, "100", "PLN", "2026-06-15", "Jan", null);
        service.save(userId, house.getId(), List.of(payment.getId()));
        entityManager.flush();
        entityManager.clear();

        repository.delete(repository.findById(house.getId()).orElseThrow());
        entityManager.flush();
        entityManager.clear();

        assertThat(repository.findById(payment.getId()).orElseThrow().getRepays()).isNull();
    }

    //The list behind a total has to hold the same transactions as the total
    @Test
    void theListOfAKind_holdsWhatCountsAsIt() {
        Category dog = own(CategoryType.DEBIT);
        Category flat = own(CategoryType.CREDIT);
        Transaction toDog = add(main, INBOUND, "1", "PLN", "2026-06-01", "a", null);
        toDog.setCategory(dog);
        Transaction toFlat = add(main, INBOUND, "2", "PLN", "2026-06-01", "b", null);
        toFlat.setCategory(flat);
        Transaction friend = add(main, INBOUND, "3", "PLN", "2026-06-01", "c", "FAMILY_FRIENDS");
        Transaction unknown = add(main, INBOUND, "4", "PLN", "2026-06-01", "d", null);
        Transaction salary = add(main, INBOUND, "5", "PLN", "2026-06-01", "e", "SALARY");
        Transaction paidBack = add(main, INBOUND, "6", "PLN", "2026-06-01", "f", null);
        Transaction shop = add(main, OUTBOUND, "7", "PLN", "2026-06-01", "g", null);
        add(main, OUTBOUND, "8", "PLN", "2026-06-01", "h", "OWN_TRANSFER");
        add(main, INBOUND, "9", "PLN", "2026-06-01", "i", "INVESTING");
        service.save(userId, house.getId(), List.of(paidBack.getId()));

        assertThat(ofKind(CategoryKind.SPENDING)).containsExactlyInAnyOrder(house, toDog, friend, shop);
        assertThat(ofKind(CategoryKind.INCOME)).containsExactlyInAnyOrder(toFlat, unknown, salary);
        assertThat(repository.findByUserIdAndCategoryIsNullAndRepaysIsNull(userId)).containsExactlyInAnyOrder(unknown, shop);
    }

    private List<Transaction> ofKind(CategoryKind kind) {
        entityManager.flush();
        return repository.findFiltered(userId, new TransactionFilter(null, null, false, List.of(kind), null, null, null, null,
                null, null, false), PageRequest.of(0, 50)).getContent();
    }

    private Category own(CategoryType type) {
        Category category = new Category();
        category.setUserId(userId);
        category.setName(type.name());
        category.setType(type);
        return categoryRepository.save(category);
    }

    private BankAccount account(UUID owner) {
        BankAccount account = new BankAccount();
        account.setUserId(owner);
        account.setName("Main");
        account.setCurrency("PLN");
        account.setActive(true);
        return accountRepository.save(account);
    }

    private Transaction add(BankAccount account, TransactionDirection direction, String amount, String currency, String day,
                            String party, String category) {
        Transaction transaction = new Transaction();
        transaction.setAccount(account);
        transaction.setUserId(account.getUserId());
        transaction.setAmount(new BigDecimal(amount));
        transaction.setDirection(direction);
        transaction.setCurrency(currency);
        transaction.setBookingDate(LocalDate.parse(day));
        transaction.setMerchantName(party);
        transaction.setCategory(category == null ? null : categoryRepository.findByCode(category).orElseThrow());
        transaction.setCategorizationStatus(category == null ? CategorizationStatus.UNCATEGORIZED : CategorizationStatus.AUTO);
        return repository.save(transaction);
    }
}
