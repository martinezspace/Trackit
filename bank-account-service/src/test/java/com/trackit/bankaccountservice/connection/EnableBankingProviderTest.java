package com.trackit.bankaccountservice.connection;

import com.trackit.bankaccountservice.connection.BankDataProvider.BankTransactionData;
import com.trackit.bankaccountservice.model.AccountType;
import com.trackit.bankaccountservice.model.TransactionDirection;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.Signature;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EnableBankingProviderTest {

    private static final Instant NOW = Instant.parse("2026-12-19T12:00:00Z");
    private final JsonMapper json = JsonMapper.builder().build();
    private FakeEnableBanking fake;
    private EnableBankingProvider provider;

    @BeforeEach
    void setUp() throws Exception {
        fake = new FakeEnableBanking();
        EnableBankingProperties properties = new EnableBankingProperties(fake.url(), "app-1", fake.keyFile.toString(),
                "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=", "http://localhost/banking/connected", 6, true);
        provider = new EnableBankingProvider(properties, json, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @AfterEach
    void tearDown() throws Exception {
        fake.close();
    }

    @Test
    void banks_readsNameLogoAndHowLongConsentLasts() {
        fake.answer("GET /aspsps", """
                {"aspsps": [{"name": "Mock ASPSP", "country": "PL", "logo": "https://example.com/logo/",
                  "psu_types": ["personal"], "maximum_consent_validity": 15552000, "beta": false}]}""");

        assertThat(provider.banks("PL")).containsExactly(
                new BankDataProvider.Bank("Mock ASPSP", "PL", "https://example.com/logo/", Duration.ofDays(180)));
        assertThat(fake.requests.getFirst().query()).isEqualTo("country=PL");
    }

    @Test
    void everyRequest_carriesATokenSignedWithTheApplicationsKey() throws Exception {
        fake.answer("GET /aspsps", "{\"aspsps\": []}");
        provider.banks("PL");

        String[] parts = fake.requests.getFirst().authorization().replace("Bearer ", "").split("\\.");
        JsonNode header = json.readTree(Base64.getUrlDecoder().decode(parts[0]));
        JsonNode payload = json.readTree(Base64.getUrlDecoder().decode(parts[1]));
        assertThat(header.path("alg").asString()).isEqualTo("RS256");
        assertThat(header.path("kid").asString()).isEqualTo("app-1");
        assertThat(payload.path("iss").asString()).isEqualTo("enablebanking.com");
        assertThat(payload.path("aud").asString()).isEqualTo("api.enablebanking.com");
        assertThat(payload.path("exp").asLong() - payload.path("iat").asLong()).isEqualTo(3600);

        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initVerify(fake.keys.getPublic());
        signature.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
        assertThat(signature.verify(Base64.getUrlDecoder().decode(parts[2]))).isTrue();
    }

    @Test
    void start_sendsTheBankTheStateAndWhereToComeBack_andGivesTheBanksAddress() {
        fake.answer("POST /auth", "{\"url\": \"https://bank.example/login\", \"authorization_id\": \"a1\", \"psu_id_hash\": \"h\"}");

        String url = provider.start(new BankDataProvider.Bank("Mock ASPSP", "PL", null, Duration.ofDays(180)), "state-1",
                Instant.parse("2027-06-17T11:50:00Z"));

        assertThat(url).isEqualTo("https://bank.example/login");
        JsonNode sent = json.readTree(fake.requests.getFirst().body());
        assertThat(sent.path("state").asString()).isEqualTo("state-1");
        assertThat(sent.path("redirect_url").asString()).isEqualTo("http://localhost/banking/connected");
        assertThat(sent.path("aspsp").path("name").asString()).isEqualTo("Mock ASPSP");
        assertThat(sent.path("access").path("valid_until").asString()).isEqualTo("2027-06-17T11:50:00.000000+00:00");
        assertThat(sent.path("psu_type").asString()).isEqualTo("personal");
    }

    @Test
    void finish_readsTheSessionAndItsAccounts() {
        fake.answer("POST /sessions", """
                {"session_id": "s-1", "access": {"valid_until": "2027-06-17T11:50:00.000000+00:00"},
                 "aspsp": {"name": "Mock ASPSP", "country": "PL"}, "psu_type": "personal",
                 "accounts": [
                   {"uid": "u-1", "account_id": {"iban": "PL11109010140000071219812874"}, "name": "JAN TESTOWY", "product": "Konto osobiste",
                    "currency": "PLN", "cash_account_type": "CACC", "identification_hash": "x", "identification_hashes": []},
                   {"uid": "u-2", "account_id": {}, "details": "Karta", "currency": "PLN", "cash_account_type": "CARD",
                    "identification_hash": "y", "identification_hashes": []},
                   {"account_id": {}, "currency": "EUR", "cash_account_type": "SVGS", "identification_hash": "z",
                    "identification_hashes": []}
                 ]}""");

        BankDataProvider.Session session = provider.finish("code-1");

        assertThat(session.id()).isEqualTo("s-1");
        assertThat(session.consentUntil()).isEqualTo(Instant.parse("2027-06-17T11:50:00Z"));
        assertThat(session.accounts()).containsExactly(
                new BankDataProvider.Account("u-1", "PL11109010140000071219812874", "Konto osobiste", "JAN TESTOWY", "PLN", AccountType.CURRENT),
                new BankDataProvider.Account("u-2", null, "Karta", null, "PLN", AccountType.CREDIT));
        assertThat(json.readTree(fake.requests.getFirst().body()).path("code").asString()).isEqualTo("code-1");
    }

    @Test
    void transactions_followsEveryPage_andKeepsOnlyBookedOnes() {
        fake.answer("GET /accounts/u-1/transactions?date_from=2026-12-01", """
                {"transactions": [
                  {"entry_reference": "r-1", "transaction_amount": {"currency": "PLN", "amount": "12.50"},
                   "credit_debit_indicator": "DBIT", "status": "BOOK", "booking_date": "2026-12-02",
                   "transaction_date": "2026-12-01", "creditor": {"name": "Sklep Testowy"},
                   "remittance_information": ["Zakup", "kartą"], "balance_after_transaction": {"currency": "PLN", "amount": "987.50"}},
                  {"entry_reference": "r-2", "transaction_amount": {"currency": "PLN", "amount": "5.00"},
                   "credit_debit_indicator": "DBIT", "status": "PDNG", "booking_date": "2026-12-03"}
                 ], "continuation_key": "k-2"}""");
        fake.answer("GET /accounts/u-1/transactions?date_from=2026-12-01&continuation_key=k-2", """
                {"transactions": [
                  {"transaction_amount": {"currency": "PLN", "amount": "1000.00"}, "credit_debit_indicator": "CRDT",
                   "status": "BOOK", "booking_date": "2026-12-04", "debtor": {"name": "Firma Testowa"},
                   "debtor_account": {"iban": "PL22114020040000300201355387"}, "remittance_information": ["Wynagrodzenie"]}
                 ]}""");

        List<BankTransactionData> transactions = provider.transactions("u-1", LocalDate.of(2026, 12, 1));

        assertThat(transactions).hasSize(2);
        BankTransactionData card = transactions.getFirst();
        assertThat(card.externalId()).isEqualTo("eb:r-1");
        assertThat(card.amount()).isEqualByComparingTo("12.50");
        assertThat(card.direction()).isEqualTo(TransactionDirection.OUTBOUND);
        assertThat(card.bookedOn()).isEqualTo(LocalDate.of(2026, 12, 2));
        assertThat(card.valueDate()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(card.description()).isEqualTo("Zakup kartą");
        assertThat(card.counterparty()).isEqualTo("Sklep Testowy");
        assertThat(card.balanceAfter()).isEqualByComparingTo("987.50");

        BankTransactionData salary = transactions.get(1);
        assertThat(salary.direction()).isEqualTo(TransactionDirection.INBOUND);
        assertThat(salary.counterparty()).isEqualTo("Firma Testowa");
        assertThat(salary.counterpartyAccount()).isEqualTo("PL22114020040000300201355387");
        assertThat(salary.externalId()).startsWith("eb#");
    }

    @Test
    void transactions_withoutADay_askForTheLongestHistory_andKeepTwoAlikeTransactionsApart() {
        String same = """
                {"transaction_amount": {"currency": "PLN", "amount": "3.00"}, "credit_debit_indicator": "DBIT",
                 "status": "BOOK", "booking_date": "2026-12-02", "remittance_information": ["Kawa"]}""";
        fake.answer("GET /accounts/u-1/transactions", "{\"transactions\": [" + same + "," + same + "]}");

        List<BankTransactionData> transactions = provider.transactions("u-1", null);

        assertThat(fake.requests.getFirst().query()).isEqualTo("strategy=longest");
        assertThat(transactions.get(1).externalId()).isEqualTo(transactions.get(0).externalId() + "-2");
        assertThat(provider.transactions("u-1", null)).extracting(BankTransactionData::externalId)
                .isEqualTo(transactions.stream().map(BankTransactionData::externalId).toList());
    }

    @Test
    void balance_prefersTheBookedOne() {
        fake.answer("GET /accounts/u-1/balances", """
                {"balances": [
                  {"name": "Available", "balance_amount": {"currency": "PLN", "amount": "900.00"}, "balance_type": "ITAV"},
                  {"name": "Booked", "balance_amount": {"currency": "PLN", "amount": "-12.34"}, "balance_type": "CLBD",
                   "reference_date": "2026-12-18"}
                ]}""");

        assertThat(provider.balance("u-1")).contains(new BankDataProvider.Balance(new BigDecimal("-12.34"), LocalDate.of(2026, 12, 18)));
    }

    @Test
    void anEndedSession_isReportedAsSuch_withAMessageForTheUser() {
        fake.refuse("GET /accounts/u-1/balances", 401, "{\"message\": \"Session is expired\", \"error\": \"EXPIRED_SESSION\"}");

        assertThatThrownBy(() -> provider.balance("u-1"))
                .isInstanceOfSatisfying(ProviderException.class, e -> assertThat(e.sessionEnded()).isTrue())
                .hasMessage("The bank's consent has ended. Connect the bank again.");
    }

    @Test
    void theBanksLimit_isExplained() {
        fake.refuse("GET /accounts/u-1/balances", 429, "{\"message\": \"ASPSP Rate limit exceeded\", \"error\": \"ASPSP_RATE_LIMIT_EXCEEDED\"}");

        assertThatThrownBy(() -> provider.balance("u-1"))
                .isInstanceOfSatisfying(ProviderException.class, e -> assertThat(e.sessionEnded()).isFalse())
                .hasMessage("The bank allows only a few updates a day. Try again later.");
    }

    @Test
    void withoutAKey_connectingIsRefused() {
        EnableBankingProperties empty = new EnableBankingProperties(fake.url(), "", "", "", "http://localhost", 6, true);
        EnableBankingProvider unconfigured = new EnableBankingProvider(empty, json, Clock.systemUTC());

        assertThatThrownBy(() -> unconfigured.banks("PL")).isInstanceOf(BankingUnavailableException.class);
        assertThat(fake.requests).isEmpty();
    }
}
