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
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.UUID;

import static com.trackit.bankaccountservice.model.TransactionDirection.INBOUND;
import static com.trackit.bankaccountservice.model.TransactionDirection.OUTBOUND;
import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(Categoriser.class)
class CategoriserTest {

    @Autowired private Categoriser categoriser;
    @Autowired private TransactionRepository transactionRepository;
    @Autowired private BankAccountRepository accountRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private TransactionRuleRepository ruleRepository;
    @Autowired private TestEntityManager entityManager;

    private final UUID userId = UUID.randomUUID();
    private BankAccount main;
    private BankAccount savings;

    @BeforeEach
    void setUp() {
        main = account("PL61109010140000071219812874", "PLN");
        savings = account("PL27114020040000300201355387", "PLN");
    }

    @Test
    void categorise_guessesCommonShopsAndPayees() {
        Transaction groceries = transaction(main, OUTBOUND, "54.20", 1, "BIEDRONKA 1234 WARSZAWA", "PŁATNOŚĆ KARTĄ", null);
        Transaction food = transaction(main, OUTBOUND, "40.00", 1, "Uber Eats", null, null);
        Transaction ride = transaction(main, OUTBOUND, "25.00", 1, "UBER *TRIP", null, null);
        Transaction salary = transaction(main, INBOUND, "9000.00", 1, "Firma sp. z o.o.", "Wynagrodzenie za grudzień", null);
        Transaction broker = transaction(main, OUTBOUND, "1000.00", 1, "XTB S.A.", "Wpłata na rachunek", null);
        Transaction unknown = transaction(main, OUTBOUND, "12.00", 1, "Jan Kowalski", "Za obiad", null);
        //A shop's name alone doesn't make money coming in income of any kind
        Transaction back = transaction(main, INBOUND, "12.00", 1, "BIEDRONKA 1234", null, null);

        categoriser.categorise(userId);

        assertThat(code(groceries)).isEqualTo("GROCERIES");
        assertThat(code(food)).isEqualTo("EATING_OUT");
        assertThat(code(ride)).isEqualTo("TRANSPORT");
        assertThat(code(salary)).isEqualTo("SALARY");
        assertThat(code(broker)).isEqualTo("INVESTING");
        assertThat(code(unknown)).isNull();
        assertThat(reload(unknown).getCategorizationStatus()).isEqualTo(CategorizationStatus.UNCATEGORIZED);
        assertThat(code(back)).isNull();
        assertThat(reload(groceries).getCategorizationStatus()).isEqualTo(CategorizationStatus.AUTO);
    }

    //What a shop is called often says what it sells, so one nobody has heard of is placed too
    @Test
    void categorise_guessesFromWhatAShopIsCalled() {
        Map<Transaction, String> expected = new LinkedHashMap<>();
        BiConsumer<String, String> shop = (name, code) -> expected.put(transaction(main, OUTBOUND, "20.00", 1, null,
                "DOP. VISA 411111******1111 PŁATNOŚĆ KARTĄ 20.00 PLN " + name + " WARSZAWA", null), code);
        shop.accept("SKLEP U BASI", "GROCERIES");
        shop.accept("Piekarnia Kowalski", "GROCERIES");
        shop.accept("SKLEP ZOOLOGICZNY AZOR", "SHOPPING");
        shop.accept("ABC DONER KEBAP", "EATING_OUT");
        shop.accept("Tawerna pod Zaglem", "EATING_OUT");
        shop.accept("KSIEGARNIA ZNAK", "SHOPPING");
        shop.accept("SALON FRYZJERSKI ANNA", "HEALTH");
        shop.accept("Centrum Medyczne Zdrowie", "HEALTH");
        shop.accept("ORLEN PACZKA", "SHOPPING");
        shop.accept("ORLEN STACJA NR 12", "TRANSPORT");
        shop.accept("CLAUDE.AI SUBSCRIPTION", "SUBSCRIPTIONS");
        shop.accept("STEAMGAMES.COM", "ENTERTAINMENT");
        shop.accept("Jan Testowy", null);

        categoriser.categorise(userId);

        expected.forEach((transaction, code) -> assertThat(code(transaction)).as(transaction.getDescription()).isEqualTo(code));
    }

    //Money sent to a phone number goes to a person. Every bank words it a little differently.
    @Test
    void categorise_placesTransfersToAPhoneNumber_withFamilyAndFriends() {
        String elsewhere = "PL10105000997603123456789123";
        Transaction sent = transaction(main, OUTBOUND, "50.00", 1, "Anna Nowak", "PRZELEW NA TELEFON  600100200", elsewhere);
        Transaction received = transaction(main, INBOUND, "50.00", 2, "Anna Nowak", "Przelew na telefon od: Anna", elsewhere);
        Transaction blik = transaction(main, OUTBOUND, "50.00", 3, "Anna Nowak", "BLIK P2P-WYCHODZĄCY", elsewhere);
        //What it was for says more than how it was sent
        Transaction pizza = transaction(main, OUTBOUND, "50.00", 4, "Anna Nowak", "Przelew na telefon za pizzę", elsewhere);
        Transaction back = transaction(main, INBOUND, "50.00", 5, "Anna Nowak", "Przelew na telefon zwrot za bilet", elsewhere);
        Transaction phoneBill = transaction(main, OUTBOUND, "30.00", 6, "Anna Nowak", "Przelew za telefon", elsewhere);

        categoriser.categorise(userId);

        assertThat(code(sent)).isEqualTo("FAMILY_FRIENDS");
        assertThat(code(received)).isEqualTo("FAMILY_FRIENDS");
        assertThat(code(blik)).isEqualTo("FAMILY_FRIENDS");
        assertThat(code(pizza)).isEqualTo("EATING_OUT");
        assertThat(code(back)).isEqualTo("REFUNDS");
        assertThat(code(phoneBill)).isNull();
    }

    @Test
    void categorise_treatsATransferToTheOwnersOwnPhone_asOwnMoney() {
        main.setOwnerName("ŁUCJA TESTOWA");
        accountRepository.save(main);
        Transaction own = transaction(main, OUTBOUND, "50.00", 1, "Łucja Testowa", "PRZELEW NA TELEFON", null);

        categoriser.categorise(userId);

        assertThat(code(own)).isEqualTo("OWN_TRANSFER");
    }

    @Test
    void categorise_findsTransfersToAndFromTheOwner_atAnotherBank() {
        main.setOwnerName("ŁUCJA TESTOWA");
        accountRepository.save(main);
        String elsewhere = "PL10105000997603123456789123";
        Transaction out = transaction(main, OUTBOUND, "500.00", 1, "Lucja Testowa", "Na wakacje", elsewhere);
        Transaction in = transaction(main, INBOUND, "300.00", 2, "TESTOWA ŁUCJA MARIA UL. DŁUGA 1", "Przelew", elsewhere);
        Transaction invested = transaction(main, OUTBOUND, "900.00", 3, "Łucja Testowa", "Wpłata XTB", elsewhere);
        Transaction family = transaction(main, OUTBOUND, "50.00", 4, "Piotr Testowy", "Dla: Łucja Testowa", elsewhere);
        Transaction sameSurname = transaction(main, INBOUND, "50.00", 5, "ANNA TESTOWA", null, elsewhere);

        categoriser.categorise(userId);

        assertThat(code(out)).isEqualTo("OWN_TRANSFER");
        assertThat(code(in)).isEqualTo("OWN_TRANSFER");
        assertThat(code(invested)).isEqualTo("INVESTING");
        assertThat(code(family)).isNull();
        assertThat(code(sameSurname)).isNull();
    }

    //A statement can have the address right after the name, with nothing between them
    @Test
    void categorise_findsTheOwner_whenTheAccountAlsoHasTheirAddress() {
        main.setOwnerName("LUCJA TESTOWA PROSTA MIASTO");
        accountRepository.save(main);
        Transaction own = transaction(main, INBOUND, "50.00", 5, "Łucja Testowa", null, null);
        Transaction other = transaction(main, INBOUND, "50.00", 6, "Anna Testowa", null, null);

        categoriser.categorise(userId);

        assertThat(code(own)).isEqualTo("OWN_TRANSFER");
        assertThat(code(other)).isNull();
    }

    //One word is too little to tell people apart
    @Test
    void categorise_doesntGoByAnOwnersName_ofOneWord() {
        main.setOwnerName("Testowa");
        accountRepository.save(main);
        Transaction other = transaction(main, INBOUND, "50.00", 5, "ANNA TESTOWA", null, null);

        categoriser.categorise(userId);

        assertThat(code(other)).isNull();
    }

    @Test
    void categorise_treatsFixedTermDepositsAsOwnMoney_butTheirInterestAsInterest() {
        Transaction opened = transaction(main, OUTBOUND, "30000.00", 1, null, "Otwarcie lokaty - LOK#ABC1", null);
        Transaction returned = transaction(main, INBOUND, "30245.00", 9, null, "PRZELEW KAPITAŁU Z LOKATY", null);
        Transaction interest = transaction(main, INBOUND, "120.00", 9, null, "Odsetki od lokaty", null);
        Transaction fee = transaction(main, OUTBOUND, "50.00", 9, null, "Opłata za zerwanie lokaty", null);

        categoriser.categorise(userId);

        assertThat(code(opened)).isEqualTo("OWN_TRANSFER");
        assertThat(code(returned)).isEqualTo("OWN_TRANSFER");
        assertThat(code(interest)).isEqualTo("INTEREST");
        assertThat(code(fee)).isEqualTo("FEES");
    }

    @Test
    void categorise_usesTheUsersOwnRulesFirst() {
        Category mine = category("Weekly shop");
        TransactionRule rule = new TransactionRule();
        rule.setUserId(userId);
        rule.setName("Biedronka");
        rule.setMatchField(RuleMatchField.MERCHANT);
        rule.setMatchPattern("biedronka");
        rule.setCategory(mine);
        rule.setPriority(1);
        rule.setActive(true);
        ruleRepository.save(rule);
        Transaction groceries = transaction(main, OUTBOUND, "54.20", 1, "BIEDRONKA 1234", null, null);

        categoriser.categorise(userId);

        assertThat(reload(groceries).getCategory().getId()).isEqualTo(mine.getId());
    }

    @Test
    void categorise_neverChangesWhatTheUserChose() {
        Category mine = category("Gifts");
        Transaction chosen = transaction(main, OUTBOUND, "54.20", 1, "BIEDRONKA 1234", null, null);
        chosen.setCategory(mine);
        chosen.setCategorizationStatus(CategorizationStatus.MANUAL);
        transactionRepository.save(chosen);

        assertThat(categoriser.categorise(userId)).isZero();
        assertThat(reload(chosen).getCategory().getId()).isEqualTo(mine.getId());
    }

    @Test
    void categorise_findsMoneySentToTheNumberOfAnotherOwnAccount_writtenWithSpaces() {
        Transaction out = transaction(main, OUTBOUND, "500.00", 1, "Jan Testowy", null,
                "27 1140 2004 0000 3002 0135 5387");

        categoriser.categorise(userId);

        assertThat(code(out)).isEqualTo("OWN_TRANSFER");
    }

    @Test
    void categorise_pairsMoneyLeavingOneOwnAccountAndArrivingInAnother_withinAFewDays() {
        Transaction out = transaction(main, OUTBOUND, "300.00", 1, "Na oszczędności", null, null);
        Transaction in = transaction(savings, INBOUND, "300.00", 3, "Z konta głównego", null, null);
        Transaction late = transaction(savings, INBOUND, "120.00", 10, "Zwrot", null, null);
        Transaction early = transaction(main, OUTBOUND, "120.00", 1, "Sklep", null, null);

        categoriser.categorise(userId);

        assertThat(code(out)).isEqualTo("OWN_TRANSFER");
        assertThat(code(in)).isEqualTo("OWN_TRANSFER");
        assertThat(code(late)).isEqualTo("REFUNDS");
        assertThat(code(early)).isEqualTo("GROCERIES");
    }

    @Test
    void categorise_neverPairsATransactionNamingSomeoneElsesNumber() {
        Transaction out = transaction(main, OUTBOUND, "300.00", 1, "Anna Nowak", null, "PL10105000997603123456789123");
        Transaction in = transaction(savings, INBOUND, "300.00", 1, "Jan Nowak", null, null);

        categoriser.categorise(userId);

        assertThat(code(out)).isNull();
        assertThat(code(in)).isNull();
    }

    @Test
    void categorise_findsMoneyMovedToTheUsersAccountsElsewhere_byTheBanksOwnWords() {
        Transaction out = transaction(main, OUTBOUND, "800.00", 1, "Jan Testowy", "PRZELEW MIĘDZY TWOIMI KONTAMI",
                "'99 1090 0000 0000 0000 0000 0001");
        Transaction exchange = transaction(main, INBOUND, "300.00", 2, null, "TRANSAKCJA EFX 123", null);

        categoriser.categorise(userId);

        assertThat(code(out)).isEqualTo("OWN_TRANSFER");
        assertThat(code(exchange)).isEqualTo("OWN_TRANSFER");
    }

    @Test
    void categorise_usesARuleForTheOtherAccountsNumber_howeverItIsWritten() {
        Category mine = category("Flat");
        TransactionRule rule = new TransactionRule();
        rule.setUserId(userId);
        rule.setName("Landlord");
        rule.setMatchField(RuleMatchField.ACCOUNT);
        rule.setMatchPattern("99109000000000000000000001");
        rule.setCategory(mine);
        rule.setPriority(1);
        rule.setActive(true);
        ruleRepository.save(rule);
        Transaction rent = transaction(main, OUTBOUND, "2000.00", 1, "Anna Nowak", "Czynsz",
                "PL99109000000000000000000001");
        Transaction other = transaction(main, OUTBOUND, "20.00", 1, "Anna Nowak", null,
                "'99 1090 0000 0000 0000 0000 0002");

        categoriser.categorise(userId);

        assertThat(reload(rent).getCategory().getId()).isEqualTo(mine.getId());
        assertThat(reload(other).getCategory()).isNull();
    }

    @Test
    void categorise_usesARuleForThePayee_onEveryCardPaymentThere_onlyForMoneyGoingThatWay() {
        Category mine = category("Corner shop");
        TransactionRule rule = new TransactionRule();
        rule.setUserId(userId);
        rule.setName("SKLEP MERKUS");
        rule.setMatchField(RuleMatchField.PAYEE);
        rule.setMatchPattern("SKLEP MERKUS");
        rule.setDirection(OUTBOUND);
        rule.setCategory(mine);
        rule.setPriority(1);
        rule.setActive(true);
        ruleRepository.save(rule);
        Transaction one = transaction(main, OUTBOUND, "9.99", 1, null,
                "DOP. VISA 411111******1111 PŁATNOŚĆ KARTĄ 9.99 PLN SKLEP MERKUS Gdynia", null);
        Transaction another = transaction(main, OUTBOUND, "23.50", 2, null,
                "DOP. VISA 411111******1111 PŁATNOŚĆ KARTĄ 23.50 PLN Sklep Merkus GDYNIA", null);
        Transaction back = transaction(main, INBOUND, "9.99", 3, null,
                "DOP. VISA 411111******1111 PŁATNOŚĆ KARTĄ 9.99 PLN SKLEP MERKUS Gdynia", null);

        categoriser.categorise(userId);

        assertThat(reload(one).getCategory().getId()).isEqualTo(mine.getId());
        assertThat(reload(another).getCategory().getId()).isEqualTo(mine.getId());
        assertThat(reload(back).getCategory()).isNull();
    }

    @Test
    void categorise_writesDownThePayee_ofTransactionsSavedBeforeThereWasOne() {
        Transaction older = transaction(main, OUTBOUND, "12.00", 1, null,
                "DOP. VISA 411111******1111 PŁATNOŚĆ KARTĄ 12.00 PLN KEBAB EHAN GDYNIA", null);
        //As the migration leaves it, without the entity filling it in
        entityManager.getEntityManager().createQuery("UPDATE Transaction t SET t.payee = null").executeUpdate();
        entityManager.clear();

        categoriser.categorise(userId);

        assertThat(reload(older).getPayee()).isEqualTo("KEBAB EHAN");
    }

    private String code(Transaction transaction) {
        Category category = reload(transaction).getCategory();
        return category == null ? null : category.getCode();
    }

    private Transaction reload(Transaction transaction) {
        return transactionRepository.findById(transaction.getId()).orElseThrow();
    }

    private BankAccount account(String iban, String currency) {
        BankAccount account = new BankAccount();
        account.setUserId(userId);
        account.setIban(iban);
        account.setName("Account " + iban.substring(iban.length() - 4));
        account.setCurrency(currency);
        return accountRepository.save(account);
    }

    private Category category(String name) {
        Category category = new Category();
        category.setUserId(userId);
        category.setName(name);
        category.setType(CategoryType.DEBIT);
        return categoryRepository.save(category);
    }

    private Transaction transaction(BankAccount account, TransactionDirection direction, String amount, int day,
                                    String merchant, String description, String counterparty) {
        Transaction transaction = new Transaction();
        transaction.setAccount(account);
        transaction.setUserId(userId);
        transaction.setAmount(new BigDecimal(amount));
        transaction.setDirection(direction);
        transaction.setCurrency(account.getCurrency());
        transaction.setBookingDate(LocalDate.of(2026, 12, day));
        transaction.setMerchantName(merchant);
        transaction.setDescription(description);
        transaction.setCounterpartyAccount(counterparty);
        transaction.setCategorizationStatus(CategorizationStatus.UNCATEGORIZED);
        return transactionRepository.save(transaction);
    }
}
