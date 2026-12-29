package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.HoldingResponseDTO;
import com.trackit.investmentservice.dto.InstrumentConfirmDTO;
import com.trackit.investmentservice.dto.UserInstrumentResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.fx.FxRateService;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.mapper.HoldingMapper;
import com.trackit.investmentservice.mapper.UserInstrumentMapper;
import com.trackit.investmentservice.model.AccountType;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.StockSplit;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.prices.PriceUpdateRepository;
import com.trackit.investmentservice.repository.InstrumentRepository;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.repository.StockSplitRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import({UserInstrumentService.class, UserInstrumentMapper.class, HoldingService.class, HoldingMapper.class,
        PriceUpdateRepository.class})
class UserInstrumentServiceTest {

    private static final LocalDate DAY = LocalDate.of(2026, 1, 5);

    @Autowired
    private UserInstrumentService service;
    @Autowired
    private HoldingService holdingService;
    @Autowired
    private InstrumentRepository instrumentRepository;
    @Autowired
    private InvestmentAccountRepository accountRepository;
    @Autowired
    private InvestmentTransactionRepository transactionRepository;
    @Autowired
    private StockSplitRepository stockSplitRepository;
    @Autowired
    private PriceUpdateRepository priceUpdateRepository;
    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private FxRateService fxRateService;

    private final UUID userId = UUID.randomUUID();
    private final UUID otherUserId = UUID.randomUUID();
    private Instrument atXtb;
    private Instrument atT212;
    private InvestmentAccount xtb;
    private InvestmentAccount t212;
    private InvestmentAccount otherUsersXtb;

    @BeforeEach
    void setUp() {
        when(fxRateService.load(any())).thenReturn(new FxRates(List.of(), DAY));
        atXtb = instrument("S&P 500 ETF", "SXR8.DE", null);
        atT212 = instrument("iShares Core", "SXR8", "IE00B5BMR087");
        xtb = account(userId);
        t212 = account(userId);
        otherUsersXtb = account(otherUserId);
        buy(xtb, atXtb, "2");
        buy(t212, atT212, "3");
        buy(otherUsersXtb, atXtb, "7");
    }

    @Test
    void getAll_returnsOnlyWhatTheUserTraded() {
        instrument("Never traded", "NONE", null);

        assertThat(service.getAll(userId)).extracting(UserInstrumentResponseDTO::getName)
                .containsExactly("S&P 500 ETF", "iShares Core");
        assertThat(service.getAll(otherUserId)).extracting(UserInstrumentResponseDTO::getName)
                .containsExactly("S&P 500 ETF");
    }

    @Test
    void getAll_findsLogosByIsinOrByThePriceProvidersSymbol() {
        assertThat(find(userId, atT212).getLogoUrl()).contains("/isin/IE00B5BMR087?");
        assertThat(find(userId, atXtb).getLogoUrl()).isNull();

        priceUpdateRepository.saveSymbol(atXtb.getPrimaryListing().getId(), "EODHD", "SXR8.XETRA", "EUR", Instant.now());

        assertThat(find(userId, atXtb).getLogoUrl()).contains("/symbol/SXR8.DE?");
    }

    @Test
    void getAll_suggestsTheSameTickerAtAnotherBroker() {
        Instrument unrelated = instrument("Cedar", "CDR", "US0000000001");
        buy(t212, unrelated, "1");

        assertThat(find(userId, atXtb).getPossibleDuplicates())
                .extracting(UserInstrumentResponseDTO.RelatedDTO::getId).containsExactly(id(atT212));
        assertThat(find(userId, atT212).getPossibleDuplicates())
                .extracting(UserInstrumentResponseDTO.RelatedDTO::getId).containsExactly(id(atXtb));
        assertThat(find(userId, unrelated).getPossibleDuplicates()).isEmpty();
    }

    @Test
    void getAll_stopsSuggesting_whenBothAreConfirmedAsSeparate() {
        confirm(userId, atXtb, InstrumentType.ETF, null);
        assertThat(find(userId, atXtb).getPossibleDuplicates()).hasSize(1);

        confirm(userId, atT212, InstrumentType.ETF, null);

        assertThat(find(userId, atXtb).getPossibleDuplicates()).isEmpty();
    }

    @Test
    void merge_worksAfterBothWereConfirmedAsSeparate() {
        confirm(userId, atXtb, InstrumentType.ETF, null);
        assertThat(find(userId, atXtb).getKeptSeparate()).isEmpty();
        confirm(userId, atT212, InstrumentType.ETF, null);
        assertThat(find(userId, atXtb).getKeptSeparate())
                .extracting(UserInstrumentResponseDTO.RelatedDTO::getId).containsExactly(id(atT212));

        UserInstrumentResponseDTO kept = service.merge(userId, atXtb.getId(), atT212.getId());

        assertThat(kept.getKeptSeparate()).isEmpty();
        assertThat(service.getAll(userId)).hasSize(1);
    }

    @Test
    void getAll_suggestsNothing_whenBothHaveAnIsin() {
        Instrument sameTicker = instrument("Another company", "SXR8", "US0000000002");
        buy(t212, sameTicker, "1");

        assertThat(find(userId, sameTicker).getPossibleDuplicates())
                .extracting(UserInstrumentResponseDTO.RelatedDTO::getId).containsExactly(id(atXtb));
    }

    @Test
    void confirm_changesHoldingsOfThisUserOnly() {
        assertThat(find(userId, atXtb).isConfirmed()).isFalse();

        UserInstrumentResponseDTO confirmed = confirm(userId, atXtb, InstrumentType.ETF, "US");

        assertThat(confirmed.isConfirmed()).isTrue();
        assertThat(holding(xtb, atXtb).getInstrumentType()).isEqualTo("ETF");
        assertThat(holding(xtb, atXtb).getCountry()).isEqualTo("US");
        assertThat(holding(otherUsersXtb, atXtb).getInstrumentType()).isEqualTo("STOCK");
        assertThat(find(otherUserId, atXtb).isConfirmed()).isFalse();
    }

    @Test
    void confirm_canBeCorrectedLater() {
        confirm(userId, atXtb, InstrumentType.STOCK, "US");

        UserInstrumentResponseDTO corrected = confirm(userId, atXtb, InstrumentType.ETF, null);

        assertThat(corrected.getType()).isEqualTo("ETF");
        assertThat(corrected.getCountry()).isNull();
    }

    @Test
    void confirm_keepsTheAnswerAboutAnOki_untilTheTypeChanges() {
        InstrumentConfirmDTO request = new InstrumentConfirmDTO();
        request.setType(InstrumentType.ETF);
        request.setOkiTaxFree(true);
        assertThat(find(userId, atT212).getOkiTaxFree()).isFalse();

        assertThat(service.confirm(userId, atT212.getId(), request).getOkiTaxFree()).isTrue();

        assertThat(confirm(userId, atT212, InstrumentType.ETF, "IE").getOkiTaxFree()).isTrue();
        assertThat(confirm(userId, atT212, InstrumentType.FUND, "IE").getOkiTaxFree()).isNull();
    }

    @Test
    void getAll_saysWhatWasTradedOnAnOki() {
        InvestmentAccount oki = account(userId);
        oki.setAccountType(AccountType.OKI);
        buy(oki, atT212, "1");

        assertThat(find(userId, atT212).isOnOki()).isTrue();
        assertThat(find(userId, atXtb).isOnOki()).isFalse();
    }

    @Test
    void confirm_throwsException_whenTheUserNeverTradedIt() {
        assertThatThrownBy(() -> confirm(otherUserId, atT212, InstrumentType.ETF, null))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void merge_movesHoldingsOfThisUserOnly() {
        UserInstrumentResponseDTO kept = service.merge(userId, atXtb.getId(), atT212.getId());

        assertThat(kept.getId()).isEqualTo(id(atT212));
        assertThat(kept.getMerged()).extracting(UserInstrumentResponseDTO.RelatedDTO::getId).containsExactly(id(atXtb));
        assertThat(kept.getPossibleDuplicates()).isEmpty();
        assertThat(service.getAll(userId)).hasSize(1);
        assertThat(holding(xtb, atT212).getQuantity()).isEqualTo("2");
        assertThat(holding(t212, atT212).getQuantity()).isEqualTo("3");
        assertThat(holding(otherUsersXtb, atXtb).getQuantity()).isEqualTo("7");
    }

    @Test
    void merge_appliesToLaterImportsToo() {
        service.merge(userId, atXtb.getId(), atT212.getId());

        buy(xtb, atXtb, "5");

        assertThat(holdingService.getAllHoldingsForAccount(xtb.getId(), userId)).hasSize(1);
        assertThat(holding(xtb, atT212).getQuantity()).isEqualTo("7");
    }

    @Test
    void merge_keepsWhatTheUserAlreadyConfirmed() {
        confirm(userId, atXtb, InstrumentType.ETF, "US");

        UserInstrumentResponseDTO kept = service.merge(userId, atXtb.getId(), atT212.getId());

        assertThat(kept.isConfirmed()).isTrue();
        assertThat(kept.getType()).isEqualTo("ETF");
        assertThat(kept.getCountry()).isEqualTo("US");
    }

    @Test
    void merge_takesEarlierMergesAlong() {
        Instrument atThird = instrument("SP500", "SXR8.PL", null);
        buy(xtb, atThird, "1");
        service.merge(userId, atThird.getId(), atXtb.getId());

        UserInstrumentResponseDTO kept = service.merge(userId, atXtb.getId(), atT212.getId());

        assertThat(kept.getMerged()).hasSize(2);
        assertThat(holding(xtb, atT212).getQuantity()).isEqualTo("3");

        service.undoMerge(userId, atThird.getId());
        assertThat(holding(xtb, atThird).getQuantity()).isEqualTo("1");
        assertThat(holding(xtb, atT212).getQuantity()).isEqualTo("2");
    }

    @Test
    void merge_throwsException_whenItCantBeTheSameInstrument() {
        Instrument otherIsin = instrument("Other", "OTH", "US0000000003");
        buy(t212, otherIsin, "1");

        assertThatThrownBy(() -> service.merge(userId, otherIsin.getId(), atT212.getId()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("different ISINs");
        assertThatThrownBy(() -> service.merge(userId, atT212.getId(), atXtb.getId()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("other way round");
        assertThatThrownBy(() -> service.merge(userId, atXtb.getId(), atXtb.getId()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("itself");
        assertThatThrownBy(() -> service.merge(otherUserId, atXtb.getId(), atT212.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void treasuryBonds_canNotBeChangedOrMerged_andSuggestNothing() {
        Instrument bond = bond("EDO1236 (10.12.2026)");
        Instrument sameSeries = bond("EDO1236 (20.12.2026)");

        assertThat(find(userId, bond).getPossibleDuplicates()).isEmpty();
        assertThatThrownBy(() -> service.merge(userId, bond.getId(), sameSeries.getId()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Treasury bonds");
        assertThatThrownBy(() -> service.merge(userId, atXtb.getId(), bond.getId()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Treasury bonds");
        assertThatThrownBy(() -> confirm(userId, bond, InstrumentType.BOND, "PL"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Treasury bonds");
        assertThatThrownBy(() -> confirm(userId, atXtb, InstrumentType.TREASURY_BOND, "PL"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Treasury bonds");
    }

    @Test
    void merge_throwsException_whenTheOtherOneIsAlreadyMerged() {
        Instrument atThird = instrument("SP500", "SXR8.PL", null);
        buy(xtb, atThird, "1");
        service.merge(userId, atThird.getId(), atXtb.getId());
        //A running import has saved this row, but hasn't recalculated yet
        saveTrade(xtb, atThird, "1");

        assertThatThrownBy(() -> service.merge(userId, atXtb.getId(), atThird.getId()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("already merged");
    }

    @Test
    void merge_throwsException_whenASplitWouldGetLost() {
        split(atXtb, "1", "10");
        assertThatThrownBy(() -> service.merge(userId, atXtb.getId(), atT212.getId()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("split");

        split(atT212, "2", "20");
        service.merge(userId, atXtb.getId(), atT212.getId());

        assertThat(holding(xtb, atT212).getQuantity()).isEqualTo("20");
    }

    @Test
    void undoMerge_putsEverythingBack() {
        service.merge(userId, atXtb.getId(), atT212.getId());
        buy(xtb, atXtb, "5");

        service.undoMerge(userId, atXtb.getId());
        entityManager.flush();
        entityManager.clear();

        assertThat(holding(xtb, atXtb).getQuantity()).isEqualTo("7");
        assertThat(holding(t212, atT212).getQuantity()).isEqualTo("3");
        assertThat(find(userId, atT212).getMerged()).isEmpty();
        assertThat(holdingService.getAllHoldingsForAccount(xtb.getId(), userId)).hasSize(1);
    }

    @Test
    void undoMerge_movesCancelledTransactionsToo() {
        service.merge(userId, atXtb.getId(), atT212.getId());
        List<InvestmentTransaction> merged = transactionRepository.findByAccount_IdAndCancelledAtIsNull(xtb.getId());
        merged.forEach(transaction -> transaction.setCancelledAt(Instant.now()));

        service.undoMerge(userId, atXtb.getId());

        assertThat(merged).extracting(InvestmentTransaction::getInstrument).containsExactly(atXtb);
        assertThat(merged).extracting(InvestmentTransaction::getOriginalInstrument).containsOnlyNulls();
    }

    @Test
    void undoMerge_throwsException_whenNothingWasMerged() {
        assertThatThrownBy(() -> service.undoMerge(userId, atXtb.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
        service.merge(userId, atXtb.getId(), atT212.getId());
        assertThatThrownBy(() -> service.undoMerge(otherUserId, atXtb.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private static String id(Instrument instrument) {
        return instrument.getId().toString();
    }

    private UserInstrumentResponseDTO find(UUID user, Instrument instrument) {
        return service.getAll(user).stream().filter(found -> found.getId().equals(id(instrument)))
                .findFirst().orElseThrow();
    }

    private UserInstrumentResponseDTO confirm(UUID user, Instrument instrument, InstrumentType type, String country) {
        InstrumentConfirmDTO request = new InstrumentConfirmDTO();
        request.setType(type);
        request.setCountry(country);
        return service.confirm(user, instrument.getId(), request);
    }

    private HoldingResponseDTO holding(InvestmentAccount account, Instrument instrument) {
        return holdingService.getHoldingByInstrument(account.getId(), instrument.getId(), account.getUserId());
    }

    private Instrument instrument(String name, String ticker, String isin) {
        Instrument instrument = new Instrument();
        instrument.setName(name);
        instrument.setIsin(isin);
        instrument.setInstrumentType(InstrumentType.STOCK);
        instrument.addListing(ticker, null, "EUR");
        return instrumentRepository.save(instrument);
    }

    private Instrument bond(String name) {
        Instrument bond = instrument(name, "EDO1236", null);
        bond.setInstrumentType(InstrumentType.TREASURY_BOND);
        buy(xtb, bond, "1");
        return bond;
    }

    private InvestmentAccount account(UUID owner) {
        InvestmentAccount account = new InvestmentAccount();
        account.setUserId(owner);
        account.setAccountType(AccountType.BROKERAGE);
        account.setBrokerName("Broker");
        account.setCurrency("EUR");
        return accountRepository.save(account);
    }

    //The same two steps as an import
    private void buy(InvestmentAccount account, Instrument instrument, String quantity) {
        saveTrade(account, instrument, quantity);
        holdingService.recalculateHoldings(account.getId());
    }

    private void saveTrade(InvestmentAccount account, Instrument instrument, String quantity) {
        InvestmentTransaction trade = new InvestmentTransaction();
        trade.setAccount(account);
        trade.setInstrument(instrument);
        trade.setTransactionType(TransactionType.BUY);
        trade.setTransactionDate(DAY);
        trade.setQuantity(new BigDecimal(quantity));
        trade.setAmount(new BigDecimal("100"));
        trade.setCurrency("EUR");
        transactionRepository.save(trade);
    }

    private void split(Instrument instrument, String before, String after) {
        StockSplit split = new StockSplit();
        split.setInstrument(instrument);
        split.setSplitDate(DAY.plusDays(10));
        split.setSharesBefore(new BigDecimal(before));
        split.setSharesAfter(new BigDecimal(after));
        stockSplitRepository.save(split);
    }
}
