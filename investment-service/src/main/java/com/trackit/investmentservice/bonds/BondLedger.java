package com.trackit.investmentservice.bonds;

import com.trackit.investmentservice.dto.PriceUpdateDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.Listing;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.prices.PriceUpdateRepository;
import com.trackit.investmentservice.repository.InstrumentRepository;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.service.HoldingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The transactions of treasury bonds. The user says what was bought and what was given back early. Interest, tax and the
 * money at the end follow from that, so they're worked out here and saved as transactions like any other, and a bond's
 * daily worth as its prices. Everything that shows investments then works for bonds without knowing about them.
 */
@Component
@RequiredArgsConstructor
class BondLedger {

    private static final String SOURCE = "Ministry of Finance";
    //Transactions that are worked out have an external ID with this. Those the user added have none.
    private static final String WORKED_OUT = "bond:";
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d.MM.yyyy");

    private final BondRepository bondRepository;
    private final InvestmentAccountRepository accountRepository;
    private final InstrumentRepository instrumentRepository;
    private final InvestmentTransactionRepository transactionRepository;
    private final PriceUpdateRepository priceRepository;
    private final HoldingService holdingService;
    private final Clock clock;

    @Transactional
    void buy(UUID accountId, String series, LocalDate date, int quantity, BigDecimal price) {
        InvestmentAccount account = lock(accountId);
        Instrument instrument = bondRepository.findAndLock(series, date).map(instrumentRepository::getReferenceById)
                .orElseGet(() -> create(series, date));

        InvestmentTransaction purchase = trade(account, instrument, TransactionType.BUY, date, quantity);
        //Names the purchase on everything that follows from it, as brokers do
        purchase.setPositionId(UUID.randomUUID().toString());
        purchase.setPrice(price);
        purchase.setAmount(price.multiply(BigDecimal.valueOf(quantity)));
        transactionRepository.save(purchase);
        settle(account, false);
    }

    //Throws when there aren't that many left. Those given back later already count, so that no day ends below zero.
    @Transactional
    void redeem(InvestmentTransaction purchase, LocalDate date, int quantity) {
        InvestmentAccount account = lock(purchase.getAccount().getId());
        BigDecimal left = purchase.getQuantity().subtract(sumOf(redemptions(purchase, active(account))));
        if (left.compareTo(BigDecimal.valueOf(quantity)) < 0) {
            throw new IllegalArgumentException("There aren't that many of these bonds left");
        }
        InvestmentTransaction redemption = trade(account, purchase.getInstrument(), TransactionType.SELL, date, quantity);
        redemption.setPositionId(purchase.getPositionId());
        redemption.setAmount(BigDecimal.ZERO);
        TreasuryBond bond = bondRepository.find(List.of(purchase.getInstrument().getId())).get(purchase.getInstrument().getId());
        if (!pay(redemption, bond, purchase, bond.feeOn(date).orElse(null))) {
            throw new IllegalStateException("What these bonds were worth that day isn't known yet. Try again in a few days.");
        }
        transactionRepository.save(redemption);
        settle(account, false);
    }

    //With everything that followed from it
    @Transactional
    void remove(InvestmentTransaction purchase) {
        InvestmentAccount account = lock(purchase.getAccount().getId());
        active(account).stream().filter(each -> purchase.getPositionId().equals(each.getPositionId())).forEach(this::cancel);
        settle(account, false);
    }

    //Brings an account up to today: prices, interest and bonds that were due. Doing it again changes nothing.
    //afresh: also corrects earlier prices, after the ministry's file changed
    @Transactional
    void settle(UUID accountId, boolean afresh) {
        settle(lock(accountId), afresh);
    }

    private void settle(InvestmentAccount account, boolean afresh) {
        transactionRepository.flush();
        List<InvestmentTransaction> all = active(account);
        List<InvestmentTransaction> purchases = all.stream()
                .filter(each -> each.getTransactionType() == TransactionType.BUY && isBond(each)).toList();
        Map<UUID, Instrument> instruments = purchases.stream().map(InvestmentTransaction::getInstrument)
                .collect(Collectors.toMap(Instrument::getId, Function.identity(), (one, same) -> one));
        Map<UUID, TreasuryBond> bonds = bondRepository.find(instruments.keySet());
        bonds.forEach((id, bond) -> savePrices(instruments.get(id).getPrimaryListing(), bond, afresh));

        Map<String, InvestmentTransaction> outdated = new HashMap<>();
        all.stream().filter(BondLedger::isWorkedOut).forEach(each -> outdated.put(each.getExternalId(), each));
        for (InvestmentTransaction purchase : purchases) {
            TreasuryBond bond = bonds.get(purchase.getInstrument().getId());
            List<InvestmentTransaction> redemptions = redemptions(purchase, all);
            redemptions.forEach(each -> pay(each, bond, purchase, bond.feeOn(each.getTransactionDate()).orElse(null)));
            for (InvestmentTransaction expected : following(account, purchase, bond, redemptions)) {
                InvestmentTransaction saved = outdated.remove(expected.getExternalId());
                if (saved == null) transactionRepository.save(expected);
                else correct(saved, expected);
            }
        }
        outdated.values().forEach(this::cancel);
        transactionRepository.flush();
        holdingService.recalculateHoldings(account.getId());
    }

    //What a purchase brought until today by itself: interest that's paid out, and the money when it was due
    private List<InvestmentTransaction> following(InvestmentAccount account, InvestmentTransaction purchase,
                                                  TreasuryBond bond, List<InvestmentTransaction> redemptions) {
        LocalDate today = LocalDate.now(clock);
        List<InvestmentTransaction> following = new ArrayList<>();
        for (int period = 0; bond.kind().paysOut() && period < bond.kind().periods(); period++) {
            LocalDate paidOn = bond.startOf(period + 1);
            BigDecimal interest = bond.interestOf(period);
            if (paidOn.isAfter(today) || interest == null) break;
            BigDecimal held = heldBefore(paidOn, purchase, redemptions);
            if (held.signum() == 0) break;

            BigDecimal gross = interest.multiply(held);
            BigDecimal tax = taxOn(gross, account);
            InvestmentTransaction payment = transaction(account, purchase.getInstrument(), TransactionType.INTEREST, paidOn);
            payment.setExternalId(WORKED_OUT + purchase.getPositionId() + ":" + (period + 1));
            payment.setPositionId(purchase.getPositionId());
            payment.setAmount(gross.subtract(tax));
            setTax(payment, tax);
            following.add(payment);
        }

        BigDecimal left = heldBefore(bond.maturesOn(), purchase, redemptions);
        if (!bond.maturesOn().isAfter(today) && left.signum() > 0) {
            InvestmentTransaction end = trade(account, purchase.getInstrument(), TransactionType.SELL, bond.maturesOn(), left.intValueExact());
            end.setExternalId(WORKED_OUT + purchase.getPositionId() + ":end");
            end.setPositionId(purchase.getPositionId());
            if (pay(end, bond, purchase, BigDecimal.ZERO)) following.add(end);
        }
        return following;
    }

    //Works out what bonds given back or paid back brought. False when that isn't known, and then nothing changes.
    //The fee comes off before the tax, and an exchange's lower price is income too.
    private static boolean pay(InvestmentTransaction sale, TreasuryBond bond, InvestmentTransaction purchase, BigDecimal feeOfOne) {
        BigDecimal worth = bond.worthOn(sale.getTransactionDate()).orElse(null);
        if (worth == null || feeOfOne == null) return false;
        BigDecimal fee = feeOfOne.multiply(sale.getQuantity());
        BigDecimal gross = worth.multiply(sale.getQuantity()).subtract(fee);
        BigDecimal tax = taxOn(gross.subtract(purchase.getPrice().multiply(sale.getQuantity())), sale.getAccount());
        sale.setPrice(worth);
        sale.setAmount(gross.subtract(tax));
        sale.setFee(fee.signum() == 0 ? null : fee);
        setTax(sale, tax);
        return true;
    }

    private static BigDecimal taxOn(BigDecimal income, InvestmentAccount account) {
        return account.getAccountType().taxedEachYear() ? TreasuryBond.taxOn(income) : BigDecimal.ZERO;
    }

    private static void setTax(InvestmentTransaction transaction, BigDecimal tax) {
        transaction.setTax(tax.signum() == 0 ? null : tax);
        transaction.setTaxCurrency(tax.signum() == 0 ? null : FxRates.PLN);
    }

    //Interest goes to who holds the bond when the period ends, so what was given back that day still got it
    private static BigDecimal heldBefore(LocalDate date, InvestmentTransaction purchase, List<InvestmentTransaction> redemptions) {
        return purchase.getQuantity().subtract(sumOf(redemptions.stream()
                .filter(each -> each.getTransactionDate().isBefore(date)).toList()));
    }

    private static BigDecimal sumOf(List<InvestmentTransaction> trades) {
        return trades.stream().map(InvestmentTransaction::getQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static List<InvestmentTransaction> redemptions(InvestmentTransaction purchase, List<InvestmentTransaction> all) {
        return all.stream().filter(each -> each.getTransactionType() == TransactionType.SELL && !isWorkedOut(each))
                .filter(each -> purchase.getPositionId().equals(each.getPositionId()))
                .sorted(Comparator.comparing(InvestmentTransaction::getTransactionDate)).toList();
    }

    private static boolean isBond(InvestmentTransaction transaction) {
        return transaction.getInstrument() != null
                && transaction.getInstrument().getInstrumentType() == InstrumentType.TREASURY_BOND;
    }

    private static boolean isWorkedOut(InvestmentTransaction transaction) {
        return transaction.getExternalId() != null && transaction.getExternalId().startsWith(WORKED_OUT);
    }

    private static void correct(InvestmentTransaction saved, InvestmentTransaction expected) {
        saved.setQuantity(expected.getQuantity());
        saved.setPrice(expected.getPrice());
        saved.setAmount(expected.getAmount());
        saved.setFee(expected.getFee());
        saved.setTax(expected.getTax());
        saved.setTaxCurrency(expected.getTaxCurrency());
    }

    private void cancel(InvestmentTransaction transaction) {
        transaction.setCancelledAt(clock.instant());
    }

    //A price for every day it's held, until today. While a rate isn't known there's none after the first day of its
    //period, so that one counts until it is.
    private void savePrices(Listing listing, TreasuryBond bond, boolean afresh) {
        LocalDate today = LocalDate.now(clock);
        LocalDate last = bond.maturesOn().isBefore(today) ? bond.maturesOn() : today;
        LocalDate first = afresh ? bond.boughtOn()
                : bondRepository.lastPriceDate(listing.getId()).map(date -> date.plusDays(1)).orElse(bond.boughtOn());
        if (first.isAfter(last)) return;
        List<PriceUpdateDTO.Price> prices = first.datesUntil(last.plusDays(1))
                .flatMap(date -> bond.worthOn(date).map(worth -> price(date, worth)).stream()).toList();
        if (!prices.isEmpty()) priceRepository.savePrices(listing.getId(), SOURCE, FxRates.PLN, prices);
    }

    private static PriceUpdateDTO.Price price(LocalDate date, BigDecimal worth) {
        PriceUpdateDTO.Price price = new PriceUpdateDTO.Price();
        price.setDate(date);
        price.setClose(worth);
        return price;
    }

    private Instrument create(String series, LocalDate boughtOn) {
        Instrument instrument = new Instrument();
        //The day tells apart bonds of one series, which are worth different amounts. The ISIN is the series', so it's not here.
        instrument.setName(series + " (" + boughtOn.format(DAY) + ")");
        instrument.setInstrumentType(InstrumentType.TREASURY_BOND);
        instrument.setCountry("PL");
        instrument.setConfirmed(true);
        instrument.addListing(series, null, FxRates.PLN);
        instrumentRepository.saveAndFlush(instrument);
        bondRepository.save(instrument.getId(), series, boughtOn);
        return instrument;
    }

    private static InvestmentTransaction trade(InvestmentAccount account, Instrument instrument, TransactionType type,
                                               LocalDate date, int quantity) {
        InvestmentTransaction trade = transaction(account, instrument, type, date);
        trade.setQuantity(BigDecimal.valueOf(quantity));
        trade.setPriceCurrency(FxRates.PLN);
        return trade;
    }

    private static InvestmentTransaction transaction(InvestmentAccount account, Instrument instrument,
                                                     TransactionType type, LocalDate date) {
        InvestmentTransaction transaction = new InvestmentTransaction();
        transaction.setAccount(account);
        transaction.setInstrument(instrument);
        transaction.setTransactionType(type);
        transaction.setTransactionDate(date);
        transaction.setCurrency(FxRates.PLN);
        return transaction;
    }

    private List<InvestmentTransaction> active(InvestmentAccount account) {
        return transactionRepository.findByAccount_IdAndCancelledAtIsNull(account.getId());
    }

    private InvestmentAccount lock(UUID accountId) {
        return accountRepository.findAndLockById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account Not Found: " + accountId));
    }
}
