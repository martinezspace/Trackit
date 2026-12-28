package com.trackit.investmentservice.service;

import com.trackit.investmentservice.csv.ParsedFile;
import com.trackit.investmentservice.csv.ParsedFile.ListedHolding;
import com.trackit.investmentservice.csv.ParsedTransaction;
import com.trackit.investmentservice.model.BrokerFormat;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.Lot;
import com.trackit.investmentservice.model.UserInstrument;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.repository.LotRepository;
import com.trackit.investmentservice.repository.UserInstrumentRepository;
import com.trackit.investmentservice.service.ListedHoldingsCheck.Mismatch;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

class ListedHoldingsCheckTest {

    @Mock
    private InstrumentMatcher instrumentMatcher;
    @Mock
    private LotRepository lotRepository;
    @Mock
    private InvestmentTransactionRepository transactionRepository;
    @Mock
    private UserInstrumentRepository userInstrumentRepository;
    @InjectMocks
    private ListedHoldingsCheck check;

    private final InvestmentAccount account = new InvestmentAccount();
    private final Instrument apple = instrument("Apple", "AAPL.US");
    private final Instrument meta = instrument("Meta", "FB2A.DE");
    private final List<Lot> lots = new ArrayList<>();

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        account.setId(UUID.randomUUID());
        account.setUserId(UUID.randomUUID());
        when(lotRepository.findByAccount_IdOrderByOpenedOnAsc(account.getId())).thenReturn(lots);
        when(transactionRepository.findLastDate(account.getId())).thenReturn(Optional.of(LocalDate.of(2026, 12, 19)));
        when(instrumentMatcher.findKnown(any(), any(), any())).thenReturn(Optional.empty());
        when(instrumentMatcher.findKnown(null, "AAPL.US", BrokerFormat.XTB_STANDARD)).thenReturn(Optional.of(apple));
        when(instrumentMatcher.findKnown(null, "FB2A.DE", BrokerFormat.XTB_STANDARD)).thenReturn(Optional.of(meta));
    }

    @Test
    void check_findsNothing_whenTheAccountHoldsWhatIsListed() {
        held(apple, "2");
        held(apple, "1.5");
        held(meta, "0");

        assertThat(check(listed(5, "AAPL.US", "3.5"))).contains(List.of());
    }

    @Test
    void check_namesEveryShareHeldDifferently_whenSomethingWasMisread() {
        //A sale that wasn't read leaves more held than the broker lists
        held(meta, "31.8834");
        held(apple, "1");

        Optional<List<Mismatch>> mismatches = check(listed(5, "FB2A.DE", "28.62"), listed(6, "NEW.US", "1"));

        assertThat(mismatches).hasValueSatisfying(found -> assertThat(found)
                .extracting(Mismatch::rowNumber, Mismatch::instrument, Mismatch::reason)
                .containsExactly(
                        tuple(6, null, ListedHoldingsCheck.UNKNOWN_SHARE),
                        tuple(0, apple, ListedHoldingsCheck.DIFFERENT),
                        tuple(5, meta, ListedHoldingsCheck.DIFFERENT)));
    }

    @Test
    void check_comparesWithTheShareItWasMergedInto() {
        Instrument merged = instrument("Meta Platforms", "META.US");
        UserInstrument choice = new UserInstrument();
        choice.setInstrument(meta);
        choice.setMergedInto(merged);
        when(userInstrumentRepository.findByUserIdAndMergedIntoIsNotNull(account.getUserId())).thenReturn(List.of(choice));
        held(merged, "2");

        assertThat(check(listed(5, "FB2A.DE", "2"))).contains(List.of());
    }

    @Test
    void check_comparesNothing_whenTheAccountKnowsOfNewerTransactions() {
        when(transactionRepository.findLastDate(account.getId())).thenReturn(Optional.of(LocalDate.of(2026, 12, 20)));
        held(apple, "1");

        assertThat(check(listed(5, "AAPL.US", "5"))).isEmpty();
    }

    @Test
    void check_comparesNothing_whenTheFileListsNothing() {
        ParsedFile file = file();
        file.setListedHoldings(null);

        assertThat(check.check(account, file, BrokerFormat.XTB_STANDARD)).isEmpty();
    }

    private Optional<List<Mismatch>> check(ListedHolding... listed) {
        ParsedFile file = file();
        file.setListedHoldings(List.of(listed));
        return check.check(account, file, BrokerFormat.XTB_STANDARD);
    }

    //A file whose newest transaction is on the account's newest day
    private ParsedFile file() {
        ParsedFile file = new ParsedFile();
        file.getTransactions().add(ParsedTransaction.builder().transactionDate(LocalDate.of(2026, 12, 19)).build());
        return file;
    }

    private ListedHolding listed(int row, String ticker, String quantity) {
        return new ListedHolding(row, null, ticker, new BigDecimal(quantity));
    }

    private void held(Instrument instrument, String remaining) {
        Lot lot = new Lot();
        lot.setInstrument(instrument);
        lot.setRemaining(new BigDecimal(remaining));
        lots.add(lot);
    }

    private static Instrument instrument(String name, String ticker) {
        Instrument instrument = new Instrument();
        instrument.setId(UUID.randomUUID());
        instrument.setName(name);
        instrument.addListing(ticker, null, null);
        return instrument;
    }
}
