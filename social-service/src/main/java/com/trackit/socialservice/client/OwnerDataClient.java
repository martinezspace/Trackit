package com.trackit.socialservice.client;

import com.trackit.socialservice.dto.client.AccountDTO;
import com.trackit.socialservice.dto.client.BankAccountDTO;
import com.trackit.socialservice.dto.client.BankBalancesDTO;
import com.trackit.socialservice.dto.client.BankSummaryDTO;
import com.trackit.socialservice.dto.client.BudgetSpendingDTO;
import com.trackit.socialservice.dto.client.CategoryDTO;
import com.trackit.socialservice.dto.client.PortfolioDTO;
import com.trackit.socialservice.dto.client.SpendingDaysDTO;
import com.trackit.socialservice.dto.client.TradeDTO;
import com.trackit.socialservice.dto.client.TransactionsDTO;
import org.springframework.core.ParameterizedTypeReference;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Asks the other services for someone's own data, as that person, the way analytics-service does. Only for working out
 * what they share: what comes back is never stored, logged or sent on as it is.
 */
@Component
@RequiredArgsConstructor
public class OwnerDataClient {

    private final RestClient investmentRestClient;
    private final RestClient bankAccountRestClient;

    //Every account. Without from, since the first transaction.
    public PortfolioDTO portfolio(UUID ownerId, LocalDate from, LocalDate to, String currency) {
        return portfolio(ownerId, from, to, currency, List.of());
    }

    //Only the accounts given, or every one when none are
    public PortfolioDTO portfolio(UUID ownerId, LocalDate from, LocalDate to, String currency, List<UUID> accountIds) {
        return investmentRestClient.get()
                .uri(uri -> uri.path("/api/portfolio")
                        .queryParamIfPresent("from", java.util.Optional.ofNullable(from))
                        .queryParamIfPresent("to", java.util.Optional.ofNullable(to))
                        .queryParam("currency", currency)
                        .queryParam("accountIds", accountIds.toArray())
                        .build())
                .header("X-User-Id", ownerId.toString())
                .retrieve()
                .body(PortfolioDTO.class);
    }

    //Open and closed ones
    public List<AccountDTO> accounts(UUID ownerId) {
        return investmentRestClient.get()
                .uri("/api/investment-accounts")
                .header("X-User-Id", ownerId.toString())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    public BankSummaryDTO bankSummary(UUID ownerId, LocalDate from, LocalDate to, String currency) {
        return bankAccountRestClient.get()
                .uri("/api/bank-summary?from={from}&to={to}&currency={currency}", from, to, currency)
                .header("X-User-Id", ownerId.toString())
                .retrieve()
                .body(BankSummaryDTO.class);
    }

    public BankBalancesDTO bankBalances(UUID ownerId, LocalDate from, LocalDate to, String currency) {
        return bankAccountRestClient.get()
                .uri("/api/bank-balances?from={from}&to={to}&currency={currency}", from, to, currency)
                .header("X-User-Id", ownerId.toString())
                .retrieve()
                .body(BankBalancesDTO.class);
    }

    //Open and closed ones
    public List<BankAccountDTO> bankAccounts(UUID ownerId) {
        return bankAccountRestClient.get()
                .uri("/api/bank-accounts")
                .header("X-User-Id", ownerId.toString())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    //The ones everyone has and the owner's own
    public List<CategoryDTO> categories(UUID ownerId) {
        return bankAccountRestClient.get()
                .uri("/api/categories")
                .header("X-User-Id", ownerId.toString())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    //For a partner: only these accounts, and nothing the owner marked Personal
    public BankSummaryDTO sharedSummary(UUID ownerId, List<UUID> accountIds, LocalDate from, LocalDate to,
                                        String currency) {
        return bankAccountRestClient.get()
                .uri(uri -> uri.path("/api/bank-summary")
                        .queryParam("accountIds", some(accountIds))
                        .queryParam("from", from).queryParam("to", to).queryParam("currency", currency)
                        .queryParam("withoutPersonal", true).build())
                .header("X-User-Id", ownerId.toString())
                .retrieve()
                .body(BankSummaryDTO.class);
    }

    //The same period day by day, for a partner too
    public SpendingDaysDTO sharedDays(UUID ownerId, List<UUID> accountIds, LocalDate from, LocalDate to, String currency) {
        return bankAccountRestClient.get()
                .uri(uri -> uri.path("/api/bank-summary/days")
                        .queryParam("accountIds", some(accountIds))
                        .queryParam("from", from).queryParam("to", to).queryParam("currency", currency)
                        .queryParam("withoutPersonal", true).build())
                .header("X-User-Id", ownerId.toString())
                .retrieve()
                .body(SpendingDaysDTO.class);
    }

    //What was spent in each category in the period of a household's budget that day is in
    public BudgetSpendingDTO sharedSpending(UUID ownerId, List<UUID> accountIds, String period, int startDay, LocalDate on,
                                            String currency) {
        return bankAccountRestClient.get()
                .uri(uri -> uri.path("/api/budget/spending")
                        .queryParam("accountIds", some(accountIds))
                        .queryParam("period", period).queryParam("startDay", startDay).queryParam("on", on)
                        .queryParam("currency", currency).queryParam("withoutPersonal", true).build())
                .header("X-User-Id", ownerId.toString())
                .retrieve()
                .body(BudgetSpendingDTO.class);
    }

    public BankBalancesDTO sharedBalances(UUID ownerId, List<UUID> accountIds, LocalDate from, LocalDate to,
                                          String currency) {
        return bankAccountRestClient.get()
                .uri(uri -> uri.path("/api/bank-balances")
                        .queryParam("accountIds", some(accountIds))
                        .queryParam("from", from).queryParam("to", to).queryParam("currency", currency).build())
                .header("X-User-Id", ownerId.toString())
                .retrieve()
                .body(BankBalancesDTO.class);
    }

    public PortfolioDTO sharedPortfolio(UUID ownerId, List<UUID> accountIds, LocalDate from, LocalDate to,
                                        String currency) {
        some(accountIds);
        return portfolio(ownerId, from, to, currency, accountIds);
    }

    //What was paid from these accounts, the newest first, without what the owner marked Personal. Categories narrow it.
    public TransactionsDTO sharedPayments(UUID ownerId, List<UUID> accountIds, LocalDate from, LocalDate to,
                                          Paid paid, int size) {
        return bankAccountRestClient.get()
                .uri(uri -> uri.path("/api/transactions")
                        .queryParam("accountIds", some(accountIds))
                        .queryParam("from", from).queryParam("to", to).queryParam("kind", "SPENDING")
                        .queryParam("withoutPersonal", true)
                        .queryParamIfPresent("categoryId", java.util.Optional.ofNullable(paid.categoryId()))
                        .queryParam("uncategorised", paid.uncategorised())
                        .queryParam("size", size).build())
                .header("X-User-Id", ownerId.toString())
                .retrieve()
                .body(TransactionsDTO.class);
    }

    //Payments of one category, of none, or all of them
    public record Paid(UUID categoryId, boolean uncategorised) {
        public static final Paid ALL = new Paid(null, false);
    }

    //The other services take no accounts for every account, which would show a partner everything
    private static Object[] some(List<UUID> accountIds) {
        if (accountIds.isEmpty()) throw new IllegalArgumentException("No accounts to ask about");
        return accountIds.toArray();
    }

    //Buys and sales since the day, the newest first, with what they did to the portfolio in percent
    public List<TradeDTO> trades(UUID ownerId, LocalDate since) {
        return investmentRestClient.get()
                .uri("/api/portfolio/trades?since={since}", since)
                .header("X-User-Id", ownerId.toString())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }
}
