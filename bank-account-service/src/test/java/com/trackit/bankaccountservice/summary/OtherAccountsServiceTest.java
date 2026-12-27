package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.category.Categoriser;
import com.trackit.bankaccountservice.category.RuleBook;
import com.trackit.bankaccountservice.dto.OtherAccountResponseDTO;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.CategorizationStatus;
import com.trackit.bankaccountservice.model.OtherAccountAnswer;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.CategoryRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.trackit.bankaccountservice.model.TransactionDirection.INBOUND;
import static com.trackit.bankaccountservice.model.TransactionDirection.OUTBOUND;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Import({OtherAccountsService.class, Categoriser.class, RuleBook.class, OtherAccountsServiceTest.Time.class})
class OtherAccountsServiceTest {

    static class Time {
        @Bean
        Clock clock() {
            return Clock.systemUTC();
        }
    }

    private static final String AT_PKO = "PL10 1020 1026 0000 0422 7020 1111";
    private static final String AT_PEKAO = "83124010230000261395100000";

    @Autowired private OtherAccountsService service;
    @Autowired private Categoriser categoriser;
    @Autowired private RuleBook ruleBook;
    @Autowired private TransactionRepository transactionRepository;
    @Autowired private BankAccountRepository accountRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private TestEntityManager entityManager;

    private final UUID userId = UUID.randomUUID();
    private BankAccount main;

    @BeforeEach
    void setUp() {
        main = new BankAccount();
        main.setUserId(userId);
        main.setName("Main");
        main.setOwnerName("JAN TESTOWY");
        main.setIban("PL61109010140000071219812874");
        main.setCurrency("PLN");
        main.setActive(true);
        accountRepository.save(main);
    }

    @Test
    void find_showsAnAccountInTheUsersName_withItsBankAndWhatMoved() {
        add(OUTBOUND, "2000", "2026-11-02", "Jan Testowy", "Oszczędności", AT_PKO);
        add(OUTBOUND, "1500", "2026-12-02", "Jan Testowy", "Oszczędności", AT_PKO.replace(" ", ""));
        add(INBOUND, "400.50", "2026-12-10", "Jan Testowy", "Przelew", AT_PKO);

        List<OtherAccountResponseDTO> found = found();

        assertThat(found).containsExactly(new OtherAccountResponseDTO("10102010260000042270201111", "MINE", "Jan Testowy",
                "Przelew", "PKO BP", 3, "2026-11-02", "2026-12-10",
                List.of(new OtherAccountResponseDTO.MovedResponseDTO("PLN", "3500.00", "400.50"))));
    }

    @Test
    void find_showsABrokerToo_theLargestFirst() {
        add(OUTBOUND, "700", "2026-12-01", "Jan Testowy", "przelew", AT_PKO);
        add(INBOUND, "600", "2026-12-05", "Jan Testowy", "przelew", AT_PKO);
        add(OUTBOUND, "9000", "2026-12-02", "XTB S.A.", "Wpłata", AT_PEKAO);

        assertThat(found()).extracting(OtherAccountResponseDTO::kind).containsExactly("INVESTING", "MINE");
    }

    //In one's own name, but the title says it's a retirement account
    @Test
    void find_knowsIkeAndIkzeAsInvesting() {
        add(OUTBOUND, "5000", "2026-12-01", "Jan Testowy", "IKE", AT_PKO);
        add(OUTBOUND, "4000", "2026-12-02", "Jan Testowy", "wpłata IKZE 2026", AT_PEKAO);

        assertThat(found()).extracting(OtherAccountResponseDTO::kind).containsExactly("INVESTING", "INVESTING");
    }

    @Test
    void find_leavesOutWhatIsntWorthAQuestion() {
        //Paid out only: a shop, rent
        add(OUTBOUND, "5000", "2026-12-01", "Najem Kowalski", "czynsz", "50102055581111133333444441");
        //Friends paying each other back, also for a holiday
        add(OUTBOUND, "80", "2026-12-01", "Anna", "obiad", "50102055581111133333444442");
        add(INBOUND, "1700", "2026-12-02", "Anna", "obiad", "50102055581111133333444442");
        //Known as income
        add(INBOUND, "9000", "2026-12-01", "Firma", "Wynagrodzenie", "50102055581111133333444443");
        //Not used for over a year
        add(OUTBOUND, "8000", "2025-11-30", "Jan Testowy", "stare", "50102055581111133333444444");
        //A deposit: one that's open, one that came back, and one opened before the first transaction
        add(OUTBOUND, "30000", "2026-12-01", "Jan Testowy", "Otwarcie lokaty", "50102055581111133333444445");
        add(OUTBOUND, "20000", "2026-10-01", "Jan Testowy", "przelew", "50102055581111133333444446");
        add(INBOUND, "20100", "2026-12-01", "Jan Testowy", "przelew", "50102055581111133333444446");
        add(INBOUND, "20100", "2026-12-01", "Jan Testowy", "przelew", "50102055581111133333444447");
        //One of the user's accounts here, and a phone number
        add(OUTBOUND, "4000", "2026-12-01", "Jan Testowy", "przelew", main.getIban());
        add(OUTBOUND, "4000", "2026-12-01", "Jan Testowy", "przelew", "600100200");

        assertThat(found()).isEmpty();
    }

    @Test
    void find_doesntAskAboutAnAccountTheUserDeleted() {
        add(OUTBOUND, "2000", "2026-12-02", "Jan Testowy", "Oszczędności", AT_PKO);
        ruleBook.rememberAccount(userId, AT_PKO, "Old one", categoryRepository.findByCode("OWN_TRANSFER").orElseThrow());

        assertThat(found()).isEmpty();
    }

    @Test
    void answeringMine_makesItsPaymentsTransfers_earlierAndLaterOnes_andStopsAsking() {
        Transaction sent = add(OUTBOUND, "700", "2026-12-01", "Jan Testowy", "przelew", AT_PKO);
        //Without the name, only the answer can tell
        Transaction received = add(INBOUND, "600", "2026-12-05", "Moje oszczędności", "przelew", AT_PKO);
        found();

        service.answer(userId, found().getFirst().number(), OtherAccountAnswer.MINE);

        Transaction later = add(OUTBOUND, "300", "2026-12-20", "Moje oszczędności", "przelew", AT_PKO);
        assertThat(found()).isEmpty();
        assertThat(List.of(sent, received, later)).extracting(this::code).containsOnly("OWN_TRANSFER");
    }

    @Test
    void answeringMine_keepsInvestingAsInvesting() {
        Transaction paidIn = add(OUTBOUND, "9000", "2026-12-02", "XTB S.A.", "Wpłata", AT_PEKAO);
        found();

        service.answer(userId, AT_PEKAO, OtherAccountAnswer.MINE);

        assertThat(found()).isEmpty();
        assertThat(code(paidIn)).isEqualTo("INVESTING");
    }

    //A father and son with one name, for example
    @Test
    void answeringNotMine_stopsTakingItForTheUsersOwn_alsoWhenARuleSaidSo() {
        Transaction byName = add(OUTBOUND, "2000", "2026-12-02", "Jan Testowy", "Dla taty", AT_PKO);
        found();
        assertThat(code(byName)).isEqualTo("OWN_TRANSFER");

        service.answer(userId, AT_PKO, OtherAccountAnswer.NOT_MINE);
        assertThat(found()).isEmpty();
        assertThat(code(byName)).isNull();

        //And changing one's mind
        service.answer(userId, AT_PKO, OtherAccountAnswer.MINE);
        assertThat(code(byName)).isEqualTo("OWN_TRANSFER");
        service.answer(userId, AT_PKO, OtherAccountAnswer.NOT_MINE);
        assertThat(code(byName)).isNull();
    }

    @Test
    void answering_isRefusedForANumberTheUserHasNothingWith() {
        assertThatThrownBy(() -> service.answer(userId, AT_PKO, OtherAccountAnswer.MINE))
                .isInstanceOf(IllegalArgumentException.class).hasMessage(OtherAccountsService.UNKNOWN_NUMBER);
    }

    //As after an import: categorised first, then asked
    private List<OtherAccountResponseDTO> found() {
        categoriser.categorise(userId);
        entityManager.flush();
        entityManager.clear();
        return service.find(userId);
    }

    private String code(Transaction transaction) {
        entityManager.flush();
        entityManager.clear();
        var category = transactionRepository.findById(transaction.getId()).orElseThrow().getCategory();
        return category == null ? null : category.getCode();
    }

    private Transaction add(TransactionDirection direction, String amount, String day, String party, String title, String number) {
        Transaction transaction = new Transaction();
        transaction.setAccount(main);
        transaction.setUserId(userId);
        transaction.setAmount(new BigDecimal(amount));
        transaction.setDirection(direction);
        transaction.setCurrency("PLN");
        transaction.setBookingDate(LocalDate.parse(day));
        transaction.setMerchantName(party);
        transaction.setDescription(title);
        transaction.setCounterpartyAccount(number);
        transaction.setCategorizationStatus(CategorizationStatus.UNCATEGORIZED);
        return transactionRepository.save(transaction);
    }
}
