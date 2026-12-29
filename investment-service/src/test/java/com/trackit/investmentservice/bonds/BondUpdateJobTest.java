package com.trackit.investmentservice.bonds;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BondUpdateJobTest {

    private static final String FILE = "https://dane.test/december.xls";

    @Mock private MinistryClient ministryClient;
    @Mock private BondRepository bondRepository;
    @Mock private BondLedger ledger;
    @InjectMocks private BondUpdateJob job;

    private final UUID first = UUID.randomUUID();
    private final UUID second = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        when(bondRepository.findAccounts()).thenReturn(List.of(first, second));
        when(ministryClient.findFile()).thenReturn(Optional.of(FILE));
    }

    @Test
    void update_loadsANewFile_andCorrectsEveryAccount() throws IOException {
        List<BondSeries> series = List.of(new BondSeries("EDO1236", null, null, null, null, List.of()));
        when(ministryClient.load(FILE)).thenReturn(series);

        job.update();

        verify(bondRepository).saveSeries(series, FILE);
        verify(ledger).settle(first, true);
        verify(ledger).settle(second, true);
    }

    @Test
    void update_leavesAKnownFileAlone() throws IOException {
        when(bondRepository.isLoaded(FILE)).thenReturn(true);

        job.update();

        verify(ministryClient, never()).load(anyString());
        verify(ledger).settle(first, false);
    }

    @Test
    void update_stillBringsAccountsUpToDate_whenTheMinistryOrOneAccountFails() throws IOException {
        when(ministryClient.load(FILE)).thenThrow(new IOException("No sheet EDO"));
        doThrow(new IllegalStateException()).when(ledger).settle(first, false);

        job.update();

        verify(bondRepository, never()).saveSeries(any(), any());
        verify(ledger).settle(second, false);
    }
}
