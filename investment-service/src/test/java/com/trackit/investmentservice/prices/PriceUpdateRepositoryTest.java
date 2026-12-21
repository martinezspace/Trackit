package com.trackit.investmentservice.prices;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

//A test in a database transaction would keep reusing one connection, so this one runs without
@SpringBootTest(properties = {
        "spring.datasource.hikari.maximum-pool-size=2",
        "spring.datasource.hikari.connection-timeout=2000"
})
class PriceUpdateRepositoryTest {

    @Autowired
    private PriceUpdateRepository repository;

    @Test
    void findSymbols_givesItsConnectionBack_whenAskedMoreTimesThanThereAreConnections() {
        for (int i = 0; i < 5; i++) {
            assertThat(repository.findSymbols(List.of(UUID.randomUUID()))).isEmpty();
        }
    }
}
