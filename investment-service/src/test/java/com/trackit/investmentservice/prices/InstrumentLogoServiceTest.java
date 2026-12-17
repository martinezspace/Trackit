package com.trackit.investmentservice.prices;

import com.trackit.investmentservice.dto.LogoRequestDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.repository.InstrumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Import({InstrumentLogoRepository.class, PriceUpdateRepository.class})
class InstrumentLogoServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-10T06:00:00Z");
    private static final byte[] LOGO = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n', 1};

    @Autowired
    private InstrumentLogoRepository repository;
    @Autowired
    private PriceUpdateRepository priceUpdateRepository;
    @Autowired
    private InstrumentRepository instrumentRepository;

    private UUID known;

    @BeforeEach
    void setUp() {
        known = instrument("SHR.US", "SHR.US");
        instrument("UNK.US", null);
    }

    @Test
    void getDue_asksOnlyForKnownSymbols_andNotTwice() {
        assertThat(service(NOW).getDue("EODHD")).containsExactly(new LogoRequestDTO(known.toString(), "SHR.US"));

        service(NOW).save(known, null);

        assertThat(service(NOW).getDue("EODHD")).isEmpty();
        assertThat(service(NOW.plus(Duration.ofDays(31))).getDue("EODHD")).hasSize(1);
    }

    @Test
    void save_keepsTheEarlierLogo_whenTheProviderNoLongerHasIt() {
        service(NOW).save(known, LOGO);
        service(NOW).save(known, new byte[0]);

        assertThat(service(NOW).get(known)).isEqualTo(LOGO);
        assertThat(repository.findInstrumentsWithLogo(List.of(known, UUID.randomUUID()))).containsExactly(known);
    }

    @Test
    void save_throwsException_whenItIsNoPng() {
        assertThatThrownBy(() -> service(NOW).save(known, "<svg onload='x'/>".getBytes()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service(NOW).save(UUID.randomUUID(), LOGO)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void get_throwsException_whenThereIsNone() {
        service(NOW).save(known, null);

        assertThatThrownBy(() -> service(NOW).get(known)).isInstanceOf(ResourceNotFoundException.class);
        assertThat(repository.findInstrumentsWithLogo(List.of(known))).isEmpty();
    }

    private InstrumentLogoService service(Instant when) {
        return new InstrumentLogoService(repository, instrumentRepository, Clock.fixed(when, ZoneOffset.UTC));
    }

    private UUID instrument(String ticker, String symbol) {
        Instrument instrument = new Instrument();
        instrument.setName(ticker);
        instrument.setInstrumentType(InstrumentType.STOCK);
        instrument.addListing(ticker, null, "USD");
        instrumentRepository.saveAndFlush(instrument);
        priceUpdateRepository.saveSymbol(instrument.getPrimaryListing().getId(), "EODHD", symbol, null, NOW);
        return instrument.getId();
    }
}
