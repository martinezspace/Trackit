package com.trackit.bankaccountservice.connection;

import com.trackit.bankaccountservice.model.AccountType;
import com.trackit.bankaccountservice.model.TransactionDirection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.StreamSupport;

/**
 * Enable Banking's API (enablebanking.com/docs/api/reference). Only this class knows how it works.
 * Its tokens and the user's sessions are never logged.
 */
@Component
public class EnableBankingProvider implements BankDataProvider {

    private static final Logger log = LoggerFactory.getLogger(EnableBankingProvider.class);

    //Ends the loop if a bank keeps answering with another page
    private static final int MAX_PAGES = 500;

    //The ones that say the consent is over
    private static final Set<String> SESSION_ENDED = Set.of("EXPIRED_SESSION", "CLOSED_SESSION", "REVOKED_SESSION",
            "SESSION_DOES_NOT_EXIST", "ACCOUNT_DOES_NOT_EXIST", "ASPSP_ACCOUNT_NOT_ACCESSIBLE");

    //Booked balances first, because transactions are booked ones too
    private static final List<String> BALANCE_PREFERENCE = List.of("CLBD", "ITBD", "XPCD", "OPBD", "ITAV", "CLAV", "OPAV");

    //As in Enable Banking's own examples, with seconds even when they're 0
    private static final java.time.format.DateTimeFormatter VALID_UNTIL =
            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSSSSxxx");

    private final EnableBankingProperties properties;
    private final JsonMapper json;
    private final Clock clock;
    private final RestClient client;
    private EnableBankingToken token;

    public EnableBankingProvider(EnableBankingProperties properties, JsonMapper json, Clock clock) {
        this.properties = properties;
        this.json = json;
        this.clock = clock;
        this.client = RestClient.builder().baseUrl(properties.baseUrl()).build();
    }

    @Override
    public List<Bank> banks(String country) {
        JsonNode answer = get(uri -> uri.path("/aspsps").queryParam("country", country).build());
        return each(answer.path("aspsps")).stream()
                .map(bank -> new Bank(bank.path("name").asString(), bank.path("country").asString(),
                        text(bank.path("logo")),
                        Duration.ofSeconds(bank.path("maximum_consent_validity").asLong(Duration.ofDays(90).toSeconds()))))
                .toList();
    }

    @Override
    public String start(Bank bank, String state, Instant consentUntil) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("access", Map.of("valid_until", VALID_UNTIL.format(consentUntil.atOffset(ZoneOffset.UTC).truncatedTo(ChronoUnit.SECONDS))));
        body.put("aspsp", Map.of("name", bank.name(), "country", bank.country()));
        body.put("state", state);
        body.put("redirect_url", properties.redirectUrl());
        body.put("psu_type", "personal");
        return post("/auth", body).path("url").asString();
    }

    @Override
    public Session finish(String code) {
        JsonNode answer = post("/sessions", Map.of("code", code));
        List<Account> accounts = each(answer.path("accounts")).stream()
                //An account without an ID can't be read later
                .filter(account -> text(account.path("uid")) != null)
                .map(account -> new Account(account.path("uid").asString(), text(account.path("account_id").path("iban")),
                        firstText(account, "details", "product"), text(account.path("name")), account.path("currency").asString(),
                        typeOf(text(account.path("cash_account_type")))))
                .toList();
        return new Session(answer.path("session_id").asString(),
                OffsetDateTime.parse(answer.path("access").path("valid_until").asString()).toInstant(), accounts);
    }

    @Override
    public List<BankTransactionData> transactions(String accountRef, LocalDate from) {
        List<JsonNode> booked = new ArrayList<>();
        String continuation = null;
        for (int page = 0; page < MAX_PAGES; page++) {
            String key = continuation;
            JsonNode answer = get(uri -> {
                uri.path("/accounts/{uid}/transactions");
                //Without a day, the longest history the bank gives. That's only possible right after consent.
                if (from == null) uri.queryParam("strategy", "longest");
                else uri.queryParam("date_from", from);
                if (key != null) uri.queryParam("continuation_key", key);
                return uri.build(accountRef);
            });
            each(answer.path("transactions")).stream().filter(each -> "BOOK".equals(text(each.path("status")))).forEach(booked::add);
            continuation = text(answer.path("continuation_key"));
            if (continuation == null) break;
        }
        //Two transactions alike in everything are still two
        Map<String, Integer> seen = new HashMap<>();
        return booked.stream().map(each -> toTransaction(each, seen)).toList();
    }

    @Override
    public Optional<Balance> balance(String accountRef) {
        List<JsonNode> balances = each(get(uri -> uri.path("/accounts/{uid}/balances").build(accountRef)).path("balances"));
        return BALANCE_PREFERENCE.stream()
                .flatMap(type -> balances.stream().filter(each -> type.equals(text(each.path("balance_type")))))
                .findFirst()
                .map(each -> new Balance(new BigDecimal(each.path("balance_amount").path("amount").asString()),
                        dayOf(each)));
    }

    @Override
    public void end(String session) {
        call(() -> client.delete().uri("/sessions/{id}", session).headers(headers -> headers.setBearerAuth(token().get()))
                .retrieve().onStatus(HttpStatusCode::isError, (request, response) -> {
                    throw refusal(response.getStatusCode().value(), response.getBody().readAllBytes());
                }).toBodilessEntity());
    }

    private BankTransactionData toTransaction(JsonNode each, Map<String, Integer> seen) {
        boolean out = "DBIT".equals(text(each.path("credit_debit_indicator")));
        BigDecimal amount = new BigDecimal(each.path("transaction_amount").path("amount").asString()).abs();
        JsonNode other = each.path(out ? "creditor" : "debtor");
        JsonNode otherAccount = each.path(out ? "creditor_account" : "debtor_account");
        LocalDate booked = day(each.path("booking_date"));
        LocalDate valueDate = day(each.path("transaction_date")) != null ? day(each.path("transaction_date")) : day(each.path("value_date"));
        String description = String.join(" ", each(each.path("remittance_information")).stream().map(JsonNode::asString).toList()).strip();
        JsonNode after = each.path("balance_after_transaction").path("amount");
        BankTransactionData data = new BankTransactionData(null, booked != null ? booked : valueDate, valueDate, amount,
                out ? TransactionDirection.OUTBOUND : TransactionDirection.INBOUND,
                each.path("transaction_amount").path("currency").asString(),
                description.isEmpty() ? text(each.path("note")) : description, text(other.path("name")),
                text(otherAccount.path("iban")), text(after) == null ? null : new BigDecimal(after.asString()));

        //transaction_id can change between fetches, so the bank's entry reference is the key, or else what it says
        String reference = text(each.path("entry_reference"));
        String key = reference != null ? "eb:" + reference : "eb#" + hash(data);
        int occurrence = seen.merge(key, 1, Integer::sum);
        return new BankTransactionData(occurrence == 1 ? key : key + "-" + occurrence, data.bookedOn(), data.valueDate(),
                data.amount(), data.direction(), data.currency(), data.description(), data.counterparty(),
                data.counterpartyAccount(), data.balanceAfter());
    }

    private static String hash(BankTransactionData data) {
        String text = String.join("|", String.valueOf(data.bookedOn()), data.amount().stripTrailingZeros().toPlainString(),
                data.direction().name(), String.valueOf(data.description()), String.valueOf(data.counterparty()),
                String.valueOf(data.counterpartyAccount()),
                data.balanceAfter() == null ? "" : data.balanceAfter().stripTrailingZeros().toPlainString());
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 16);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private LocalDate dayOf(JsonNode balance) {
        LocalDate reference = day(balance.path("reference_date"));
        if (reference != null) return reference;
        String changed = text(balance.path("last_change_date_time"));
        return changed != null ? OffsetDateTime.parse(changed).toLocalDate() : LocalDate.now(clock);
    }

    private static AccountType typeOf(String cashAccountType) {
        if (cashAccountType == null) return AccountType.OTHER;
        return switch (cashAccountType) {
            case "CACC" -> AccountType.CURRENT;
            case "SVGS" -> AccountType.SAVINGS;
            case "CARD" -> AccountType.CREDIT;
            default -> AccountType.OTHER;
        };
    }

    private JsonNode get(Function<UriBuilder, URI> uri) {
        return call(() -> read(client.get().uri(uri).headers(headers -> headers.setBearerAuth(token().get()))
                .retrieve().onStatus(HttpStatusCode::isError, (request, response) -> {
                    throw refusal(response.getStatusCode().value(), response.getBody().readAllBytes());
                }).body(String.class)));
    }

    private JsonNode post(String path, Object body) {
        return call(() -> read(client.post().uri(path).headers(headers -> headers.setBearerAuth(token().get()))
                .contentType(MediaType.APPLICATION_JSON).body(json.writeValueAsString(body))
                .retrieve().onStatus(HttpStatusCode::isError, (request, response) -> {
                    throw refusal(response.getStatusCode().value(), response.getBody().readAllBytes());
                }).body(String.class)));
    }

    //A failure to reach Enable Banking at all is a ProviderException too, so the caller handles one kind
    private static <T> T call(java.util.function.Supplier<T> request) {
        try {
            return request.get();
        } catch (ProviderException | BankingUnavailableException e) {
            throw e;
        } catch (org.springframework.web.client.RestClientException e) {
            log.warn("Enable Banking can't be reached: {}", e.getClass().getSimpleName());
            throw new ProviderException("Enable Banking can't be reached. Try again later.", false);
        }
    }

    private JsonNode read(String body) {
        return json.readTree(body == null || body.isBlank() ? "{}" : body);
    }

    //Only the status and Enable Banking's error code are logged, never what was sent or the token
    private ProviderException refusal(int status, byte[] body) {
        String code;
        try {
            code = text(json.readTree(body).path("error"));
        } catch (RuntimeException e) {
            code = null;
        }
        log.warn("Enable Banking refused - status: {}, error: {}", status, code);
        if (code != null && SESSION_ENDED.contains(code)) {
            return new ProviderException("The bank's consent has ended. Connect the bank again.", true);
        }
        if ("ASPSP_RATE_LIMIT_EXCEEDED".equals(code) || status == 429) {
            return new ProviderException("The bank allows only a few updates a day. Try again later.", false);
        }
        if ("EXPIRED_AUTHORIZATION_CODE".equals(code) || "WRONG_AUTHORIZATION_CODE".equals(code)) {
            return new ProviderException("The bank's answer can't be used anymore. Connect the bank again.", false);
        }
        if (code != null && code.startsWith("ASPSP_")) {
            return new ProviderException("The bank didn't answer properly. Try again later.", false);
        }
        return new ProviderException("Enable Banking refused the request. Try again later.", false);
    }

    private synchronized EnableBankingToken token() {
        if (!properties.isSetUp()) throw new BankingUnavailableException();
        if (token == null) token = new EnableBankingToken(properties.appId(), Path.of(properties.keyPath()), clock);
        return token;
    }

    private static List<JsonNode> each(JsonNode array) {
        return array.isArray() ? StreamSupport.stream(array.spliterator(), false).toList() : List.of();
    }

    private static String firstText(JsonNode node, String... names) {
        for (String name : names) {
            String value = text(node.path(name));
            if (value != null) return value;
        }
        return null;
    }

    private static String text(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) return null;
        String value = node.asString().strip();
        return value.isEmpty() ? null : value;
    }

    private static LocalDate day(JsonNode node) {
        String value = text(node);
        return value == null ? null : LocalDate.parse(value);
    }
}
