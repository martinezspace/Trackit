package com.trackit.investmentservice.bonds;

import com.trackit.investmentservice.dto.BondOfferResponseDTO;
import com.trackit.investmentservice.dto.BondPurchaseCreateDTO;
import com.trackit.investmentservice.dto.BondPurchaseResponseDTO;
import com.trackit.investmentservice.dto.BondRedemptionCreateDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.service.ImportRates;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

//Treasury bonds the user adds by hand. What follows from them is in BondLedger.
@Service
@RequiredArgsConstructor
public class BondService {

    private final BondLedger ledger;
    private final BondRepository bondRepository;
    private final InvestmentAccountRepository accountRepository;
    private final InvestmentTransactionRepository transactionRepository;
    private final ImportRates importRates;
    private final Clock clock;

    //Queries

    //Every series sold in the month of a day, the shortest first. Before the ministry's file has the month, each kind
    //is offered without its rates.
    public List<BondOfferResponseDTO> getOffer(LocalDate boughtOn) {
        requirePast(boughtOn);
        Map<String, BondSeries> published = publishedIn(boughtOn);
        return Arrays.stream(BondKind.values())
                .filter(kind -> published.isEmpty() || published.containsKey(kind.seriesSoldIn(YearMonth.from(boughtOn))))
                .map(kind -> {
                    String code = kind.seriesSoldIn(YearMonth.from(boughtOn));
                    TreasuryBond bond = new TreasuryBond(kind, boughtOn, published.get(code));
                    BondOfferResponseDTO response = new BondOfferResponseDTO();
                    response.setSeries(code);
                    response.setKind(kind.name());
                    response.setMonths(kind.months());
                    response.setMaturesOn(bond.maturesOn().toString());
                    response.setBasedOn(kind.basedOn().name());
                    response.setPaysOut(kind.paysOut());
                    response.setRatePct(percent(bond.rate(0)));
                    if (bond.terms() != null) {
                        response.setMarginPct(percent(bond.terms().margin()));
                        response.setExchangePrice(plain(bond.terms().exchangePrice()));
                    }
                    return response;
                }).toList();
    }

    //The newest first
    @Transactional(readOnly = true)
    public List<BondPurchaseResponseDTO> getPurchases(UUID userId, UUID accountId) {
        findAccount(userId, accountId);
        List<InvestmentTransaction> bonds = transactionRepository.findByAccount_IdAndCancelledAtIsNull(accountId).stream()
                .filter(each -> each.getPositionId() != null && isBond(each)).toList();
        Map<UUID, TreasuryBond> terms = bondRepository.find(bonds.stream()
                .map(each -> each.getInstrument().getId()).collect(Collectors.toSet()));
        Map<String, Integer> sold = bonds.stream().filter(each -> each.getTransactionType() == TransactionType.SELL)
                .collect(Collectors.groupingBy(InvestmentTransaction::getPositionId,
                        Collectors.summingInt(each -> each.getQuantity().intValue())));
        LocalDate today = LocalDate.now(clock);
        return bonds.stream().filter(each -> each.getTransactionType() == TransactionType.BUY)
                .sorted(Comparator.comparing(InvestmentTransaction::getTransactionDate)
                        .thenComparing(InvestmentTransaction::getCreatedAt).reversed())
                .map(each -> toDTO(each, terms.get(each.getInstrument().getId()),
                        sold.getOrDefault(each.getPositionId(), 0), today))
                .toList();
    }

    //Commands

    //Not one database transaction: exchange rates, for showing amounts in another currency, can wait for NBP
    public void buy(UUID userId, BondPurchaseCreateDTO request) {
        InvestmentAccount account = findAccount(userId, request.getAccountId());
        if (!account.holdsBonds() || !FxRates.PLN.equals(account.getCurrency())) {
            throw new IllegalArgumentException("Bonds can only be added to an account for treasury bonds");
        }
        if (!account.isActive()) throw new IllegalStateException("This account is closed. Reopen it first.");

        LocalDate boughtOn = request.getBoughtOn();
        requirePast(boughtOn);
        BondKind kind = BondKind.of(request.getSeries())
                .orElseThrow(() -> new IllegalArgumentException("TrackIt doesn't know this kind of bond"));
        Map<String, BondSeries> published = publishedIn(boughtOn);
        BondSeries series = published.get(request.getSeries());
        if (!kind.seriesSoldIn(YearMonth.from(boughtOn)).equals(request.getSeries())
                || series == null && !published.isEmpty()) {
            throw new IllegalArgumentException("This series wasn't sold on that day");
        }
        BigDecimal price = TreasuryBond.NOMINAL;
        if (request.isExchanged()) {
            if (series == null || series.exchangePrice() == null) {
                throw new IllegalArgumentException("The price of an exchange isn't known for this series");
            }
            price = series.exchangePrice();
        }

        ledger.buy(account.getId(), request.getSeries(), boughtOn, request.getQuantity(), price);
        importRates.loadFor(account.getId());
    }

    //date: when the money came, which is five working days after asking for it. Interest is counted until then.
    @Transactional
    public void redeem(UUID userId, UUID purchaseId, BondRedemptionCreateDTO request) {
        InvestmentTransaction purchase = findPurchase(userId, purchaseId);
        requirePast(request.getDate());
        UUID instrumentId = purchase.getInstrument().getId();
        TreasuryBond bond = bondRepository.find(List.of(instrumentId)).get(instrumentId);
        if (!request.getDate().isAfter(bond.boughtOn()) || !request.getDate().isBefore(bond.maturesOn())) {
            throw new IllegalArgumentException("The day has to be after the bonds were bought and before they're due");
        }
        ledger.redeem(purchase, request.getDate(), request.getQuantity());
    }

    @Transactional
    public void remove(UUID userId, UUID purchaseId) {
        ledger.remove(findPurchase(userId, purchaseId));
    }

    //Helpers

    private Map<String, BondSeries> publishedIn(LocalDate boughtOn) {
        Collection<String> codes = Arrays.stream(BondKind.values())
                .map(kind -> kind.seriesSoldIn(YearMonth.from(boughtOn))).toList();
        Map<String, BondSeries> published = bondRepository.findSeries(codes);
        YearMonth thisMonth = YearMonth.now(clock);
        //Only this month's or last month's can still be on their way. Any older month without bonds had none.
        if (published.isEmpty() && YearMonth.from(boughtOn).isBefore(thisMonth.minusMonths(1))) {
            throw new IllegalArgumentException("TrackIt doesn't know which bonds were sold in that month");
        }
        return published;
    }

    private void requirePast(LocalDate date) {
        if (date.isAfter(LocalDate.now(clock))) throw new IllegalArgumentException("The day can't be in the future");
    }

    private InvestmentAccount findAccount(UUID userId, UUID accountId) {
        return accountRepository.findByIdAndUserId(accountId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account Not Found: " + accountId));
    }

    private InvestmentTransaction findPurchase(UUID userId, UUID id) {
        return transactionRepository.findById(id)
                .filter(each -> each.getAccount().getUserId().equals(userId) && !each.isCancelled())
                .filter(each -> each.getTransactionType() == TransactionType.BUY && isBond(each))
                .orElseThrow(() -> new ResourceNotFoundException("Bonds Not Found: " + id));
    }

    private static boolean isBond(InvestmentTransaction transaction) {
        return transaction.getInstrument() != null
                && transaction.getInstrument().getInstrumentType() == InstrumentType.TREASURY_BOND;
    }

    private static BondPurchaseResponseDTO toDTO(InvestmentTransaction purchase, TreasuryBond bond, int sold, LocalDate today) {
        int held = purchase.getQuantity().intValue() - sold;
        BondPurchaseResponseDTO response = new BondPurchaseResponseDTO();
        response.setId(purchase.getId().toString());
        response.setInstrumentId(purchase.getInstrument().getId().toString());
        response.setSeries(purchase.getInstrument().getTicker());
        response.setBoughtOn(bond.boughtOn().toString());
        response.setMaturesOn(bond.maturesOn().toString());
        response.setQuantity(purchase.getQuantity().intValue());
        response.setHeld(held);
        response.setRatePct(percent(bond.rate(bond.periodOn(today))));
        response.setValue(held == 0 ? "0.00" : bond.lastWorth(today)
                .map(worth -> plain(worth.multiply(BigDecimal.valueOf(held)))).orElse(null));
        return response;
    }

    //0.0535 is 5.35
    public static String percent(BigDecimal rate) {
        return rate == null ? null : rate.movePointRight(2).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String plain(BigDecimal amount) {
        return amount == null ? null : amount.toPlainString();
    }
}
