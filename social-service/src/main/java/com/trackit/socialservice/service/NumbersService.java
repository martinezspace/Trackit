package com.trackit.socialservice.service;

import com.trackit.socialservice.client.OwnerDataClient;
import com.trackit.socialservice.dto.PersonNumbersResponseDTO;
import com.trackit.socialservice.dto.ReturnsResponseDTO;
import com.trackit.socialservice.dto.client.BankBalancesDTO;
import com.trackit.socialservice.dto.client.BankSummaryDTO;
import com.trackit.socialservice.dto.client.PortfolioDTO;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.model.Follow;
import com.trackit.socialservice.model.Profile;
import com.trackit.socialservice.model.Sharing;
import com.trackit.socialservice.repository.BlockRepository;
import com.trackit.socialservice.repository.FollowRepository;
import com.trackit.socialservice.repository.ProfileRepository;
import com.trackit.socialservice.repository.SharingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * What someone shares, for the owner and for the people they accepted as followers. Their own data is asked for only
 * when something that needs it is shared, and only what is shared leaves this service. Refuse when unsure: anyone
 * else is answered as if there were nothing to see.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NumbersService {

    static final String FOLLOWERS_ONLY = "Only their followers see their numbers";
    private static final Set<String> CURRENCIES = Set.of("PLN", "EUR", "USD");

    private final ProfileRepository profileRepository;
    private final SharingRepository sharingRepository;
    private final FollowRepository followRepository;
    private final BlockRepository blockRepository;
    private final OwnerDataClient owners;
    private final Clock clock;

    public PersonNumbersResponseDTO numbers(UUID viewerId, String handle, LocalDate from, LocalDate to,
                                            String currency) {
        String mainCurrency = currency == null ? "PLN" : currency.toUpperCase(Locale.ROOT);
        if (!CURRENCIES.contains(mainCurrency)) throw new IllegalArgumentException("The main currency is PLN, EUR or USD");
        Profile owner = profileRepository.findByHandle(handle.toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResourceNotFoundException(PeopleService.NOT_FOUND));
        UUID ownerId = owner.getUserId();
        if (!ownerId.equals(viewerId)) {
            if (blockRepository.existsBetween(viewerId, ownerId)) {
                throw new ResourceNotFoundException(PeopleService.NOT_FOUND);
            }
            boolean follows = followRepository.findById(new Follow.Key(viewerId, ownerId))
                    .map(Follow::isAccepted).orElse(false);
            if (!follows) throw new ResourceNotFoundException(FOLLOWERS_ONLY);
        }
        Sharing sharing = sharingRepository.findById(ownerId).orElseGet(() -> ProfileService.nothingShared(ownerId));
        boolean investments = sharing.isPerformance() || sharing.isPortfolioSplit() || sharing.isNetWorth()
                || sharing.isNetWorthGrowth();
        boolean savings = sharing.isSavingsRate() || sharing.isAmountSaved();
        boolean balances = sharing.isNetWorth() || sharing.isNetWorthGrowth();

        LocalDate today = LocalDate.now(clock);
        //The investments' days decide the period of the rest too, as on the owner's own Profile
        PortfolioDTO portfolio = investments || savings
                ? ask("Investments", () -> owners.portfolio(ownerId, from, to, mainCurrency)) : null;
        LocalDate first = ProfileNumbers.firstDay(portfolio, from, today);
        LocalDate last = ProfileNumbers.lastDay(portfolio, to, today);
        BankSummaryDTO summary = savings
                ? ask("Bank summary", () -> owners.bankSummary(ownerId, first, last, mainCurrency)) : null;
        BankBalancesDTO bankBalances = balances
                ? ask("Bank balances", () -> owners.bankBalances(ownerId, first, last, mainCurrency)) : null;

        ProfileNumbers.Savings saved = ProfileNumbers.savings(summary);
        ProfileNumbers.NetWorth netWorth = ProfileNumbers.netWorth(portfolio, bankBalances);
        return new PersonNumbersResponseDTO(mainCurrency, first.toString(), last.toString(),
                ProfileService.sharingResponse(sharing),
                sharing.isSavingsRate() ? ProfileNumbers.rounded(saved.rate(), 3) : null,
                sharing.isAmountSaved() ? ProfileNumbers.rounded(saved.saved(), 0) : null,
                sharing.isNetWorth() ? ProfileNumbers.rounded(netWorth.value(), 0) : null,
                sharing.isNetWorthGrowth() ? ProfileNumbers.rounded(netWorth.growthPct(), 2) : null,
                sharing.isPerformance() && portfolio != null ? returnsOf(portfolio.performance()) : ReturnsResponseDTO.NONE,
                sharing.isPortfolioSplit() && portfolio != null ? ProfileNumbers.holdings(portfolio) : null);
    }

    private static ReturnsResponseDTO returnsOf(PortfolioDTO.PerformanceDTO performance) {
        return new ReturnsResponseDTO(performance.returnPct(), performance.priceReturnPct(),
                performance.putInReturnPct(), performance.pricePutInReturnPct(), performance.investedDays());
    }

    //A service that can't answer makes its numbers unknown. Nothing of the owner's goes into the log.
    private static <T> T ask(String what, Supplier<T> request) {
        try {
            return request.get();
        } catch (RestClientException e) {
            log.warn("{} couldn't be read for someone's shared numbers: {}", what, e.getClass().getSimpleName());
            return null;
        }
    }
}
