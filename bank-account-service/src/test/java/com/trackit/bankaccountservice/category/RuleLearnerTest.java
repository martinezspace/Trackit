package com.trackit.bankaccountservice.category;

import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.CategorizationStatus;
import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.model.CategoryType;
import com.trackit.bankaccountservice.model.RuleMatchField;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.model.TransactionRule;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.CategoryRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import com.trackit.bankaccountservice.repository.TransactionRuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.trackit.bankaccountservice.model.TransactionDirection.INBOUND;
import static com.trackit.bankaccountservice.model.TransactionDirection.OUTBOUND;
import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({RuleLearner.class, RuleBook.class, Categoriser.class})
class RuleLearnerTest {

    private static final String MERKUS = "DOP. VISA 411111******1111 PŁATNOŚĆ KARTĄ %s PLN SKLEP MERKUS Gdynia";

    @Autowired private RuleLearner learner;
    @Autowired private Categoriser categoriser;
    @Autowired private TransactionRepository transactionRepository;
    @Autowired private BankAccountRepository accountRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private TransactionRuleRepository ruleRepository;

    private final UUID userId = UUID.randomUUID();
    private BankAccount main;
    private Category snacks;
    private Category gifts;

    @BeforeEach
    void setUp() {
        main = new BankAccount();
        main.setUserId(userId);
        main.setIban("PL61109010140000071219812874");
        main.setName("Main");
        main.setCurrency("PLN");
        main = accountRepository.save(main);
        snacks = category("Snacks");
        gifts = category("Gifts");
    }

    @Test
    void learn_addsARule_whereTheChoicesAgree_soThatNewTransactionsThereAreSortedTheSameWay() {
        chosen(snacks, OUTBOUND, null, MERKUS.formatted("9.99"), null);
        chosen(snacks, OUTBOUND, null, MERKUS.formatted("12.50"), null);
        Transaction later = transaction(OUTBOUND, null, MERKUS.formatted("4.20"), null);

        assertThat(learner.learn(userId)).isEqualTo(1);
        categoriser.categorise(userId);

        TransactionRule rule = rules().getFirst();
        assertThat(rule.getMatchField()).isEqualTo(RuleMatchField.PAYEE);
        assertThat(rule.getMatchPattern()).isEqualTo("SKLEP MERKUS");
        assertThat(rule.getDirection()).isEqualTo(OUTBOUND);
        assertThat(reload(later).getCategory().getId()).isEqualTo(snacks.getId());
    }

    @Test
    void learn_takesWhatMostWereGiven_butNothingWhereTheChoicesDiffer() {
        for (int i = 0; i < 4; i++) chosen(snacks, OUTBOUND, null, MERKUS.formatted("9.99"), null);
        chosen(gifts, OUTBOUND, null, MERKUS.formatted("99.00"), null);
        chosen(snacks, OUTBOUND, "Jan Testowy", null, "PL99109000000000000000000001");
        chosen(gifts, OUTBOUND, "Jan Testowy", null, "PL99109000000000000000000001");

        assertThat(learner.learn(userId)).isEqualTo(1);
        assertThat(rules()).extracting(TransactionRule::getMatchPattern).containsExactly("SKLEP MERKUS");
    }

    @Test
    void learn_keepsTheWaysApart_andGoesAfterTheUsersOwnRules() {
        TransactionRule own = new TransactionRule();
        own.setUserId(userId);
        own.setName("Bakery");
        own.setMatchField(RuleMatchField.DESCRIPTION);
        own.setMatchPattern("piekarnia");
        own.setCategory(snacks);
        own.setPriority(5);
        ruleRepository.save(own);
        chosen(snacks, OUTBOUND, "Tata", null, "PL99109000000000000000000001");
        chosen(gifts, INBOUND, "Tata", null, "PL99109000000000000000000001");

        assertThat(learner.learn(userId)).isEqualTo(2);

        List<TransactionRule> learned = rules().stream().filter(rule -> !rule.getName().equals("Bakery")).toList();
        assertThat(learned).extracting(TransactionRule::getDirection).containsExactlyInAnyOrder(OUTBOUND, INBOUND);
        assertThat(learned).allMatch(rule -> rule.getPriority() < 5);
    }

    @Test
    void learn_addsNothing_whereARuleAlreadyDecides_orTheUserDeletedOne_orTheGuessIsTheSame() {
        Category groceries = categoryRepository.findByCode(SystemCategory.GROCERIES.name()).orElseThrow();
        chosen(groceries, OUTBOUND, null, "DOP. VISA 411111******1111 PŁATNOŚĆ KARTĄ 54.20 PLN BIEDRONKA 1234 GDYNIA", null);
        TransactionRule deleted = new TransactionRule();
        deleted.setUserId(userId);
        deleted.setName("SKLEP MERKUS");
        deleted.setMatchField(RuleMatchField.PAYEE);
        deleted.setMatchPattern("SKLEP MERKUS");
        deleted.setDirection(OUTBOUND);
        deleted.setCategory(gifts);
        deleted.setActive(false);
        ruleRepository.save(deleted);
        chosen(snacks, OUTBOUND, null, MERKUS.formatted("9.99"), null);
        TransactionRule kebab = new TransactionRule();
        kebab.setUserId(userId);
        kebab.setName("Kebab");
        kebab.setMatchField(RuleMatchField.DESCRIPTION);
        kebab.setMatchPattern("kebab");
        kebab.setCategory(gifts);
        kebab.setPriority(1);
        ruleRepository.save(kebab);
        chosen(snacks, OUTBOUND, null, "DOP. VISA 411111******1111 PŁATNOŚĆ KARTĄ 30.00 PLN KEBAB EHAN GDYNIA", null);

        assertThat(learner.learn(userId)).isZero();
    }

    private List<TransactionRule> rules() {
        return ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId);
    }

    private Transaction reload(Transaction transaction) {
        return transactionRepository.findById(transaction.getId()).orElseThrow();
    }

    private Category category(String name) {
        Category category = new Category();
        category.setUserId(userId);
        category.setName(name);
        category.setType(CategoryType.DEBIT);
        return categoryRepository.save(category);
    }

    private void chosen(Category category, TransactionDirection direction, String merchant, String description,
                        String counterparty) {
        Transaction transaction = transaction(direction, merchant, description, counterparty);
        transaction.setCategory(category);
        transaction.setCategorizationStatus(CategorizationStatus.MANUAL);
        transactionRepository.save(transaction);
    }

    private Transaction transaction(TransactionDirection direction, String merchant, String description,
                                    String counterparty) {
        Transaction transaction = new Transaction();
        transaction.setAccount(main);
        transaction.setUserId(userId);
        transaction.setAmount(new BigDecimal("10.00"));
        transaction.setDirection(direction);
        transaction.setCurrency("PLN");
        transaction.setBookingDate(LocalDate.of(2026, 12, 1));
        transaction.setMerchantName(merchant);
        transaction.setDescription(description);
        transaction.setCounterpartyAccount(counterparty);
        transaction.setCategorizationStatus(CategorizationStatus.UNCATEGORIZED);
        return transactionRepository.save(transaction);
    }
}
