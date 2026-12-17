package com.trackit.investmentservice.prices;

import com.trackit.investmentservice.dto.LogoRequestDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.repository.InstrumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

//Company logos, the same for everyone. The browser gets them from here, so the provider never learns who looks at what.
@Service
@RequiredArgsConstructor
public class InstrumentLogoService {

    private static final Duration CHECK_AGAIN = Duration.ofDays(30);
    private static final int MAX_BYTES = 200_000;
    //How every PNG starts
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};

    private final InstrumentLogoRepository repository;
    private final InstrumentRepository instrumentRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<LogoRequestDTO> getDue(String provider) {
        return repository.findDue(provider, clock.instant().minus(CHECK_AGAIN));
    }

    //Null or empty when the provider has none
    @Transactional
    public void save(UUID instrumentId, byte[] image) {
        if (!instrumentRepository.existsById(instrumentId)) {
            throw new ResourceNotFoundException("Instrument Not Found: " + instrumentId);
        }
        boolean none = image == null || image.length == 0;
        if (!none && (image.length > MAX_BYTES || !isPng(image))) {
            throw new IllegalArgumentException("A logo has to be a PNG of at most " + MAX_BYTES / 1000 + " KB");
        }
        repository.save(instrumentId, none ? null : image, clock.instant());
    }

    @Transactional(readOnly = true)
    public byte[] get(UUID instrumentId) {
        return repository.find(instrumentId)
                .orElseThrow(() -> new ResourceNotFoundException("Logo Not Found: " + instrumentId));
    }

    private static boolean isPng(byte[] image) {
        return image.length > PNG.length && Arrays.equals(image, 0, PNG.length, PNG, 0, PNG.length);
    }
}
