package com.trackit.investmentservice.property;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class FlatEstimatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 29);
    private static final Place HERE = new Place("Zmyślona 1, 00-001 Miasto", new BigDecimal("486993"), new BigDecimal("637005"));
    private static final BigDecimal AREA = new BigDecimal("50");

    @Test
    void estimate_isTheUsualPrice_whenSimilarFlatsWereSoldToday() {
        Estimate estimate = estimate(sales(10, 100, 50, 10_000, TODAY));

        assertThat(estimate.value()).isEqualByComparingTo("500000");
        assertThat(estimate.low()).isEqualByComparingTo("500000");
        assertThat(estimate.sales()).isEqualTo(10);
        assertThat(estimate.distance()).isEqualTo(100);
        assertThat(estimate.newestSale()).isEqualTo(TODAY);
    }

    @Test
    void estimate_raisesOlderPrices() {
        //4% a year, continuously
        assertThat(estimate(sales(10, 100, 50, 10_000, TODAY.minusDays(365))).value()).isEqualByComparingTo("520000");
    }

    @Test
    void estimate_countsCloserOnesMore() {
        List<Sale> sales = new ArrayList<>(sales(10, 50, 50, 10_000, TODAY));
        sales.addAll(sales(10, 480, 50, 20_000, TODAY));

        Estimate estimate = estimate(sales);

        assertThat(estimate.value()).isEqualByComparingTo("500000");
        assertThat(estimate.distance()).isEqualTo(500);
    }

    @Test
    void estimate_isntMovedByOneStrangePrice() {
        List<Sale> sales = new ArrayList<>(sales(20, 100, 50, 10_000, TODAY));
        sales.addAll(sales(1, 100, 50, 59_000, TODAY));

        assertThat(estimate(sales).value()).isEqualByComparingTo("500000");
    }

    @Test
    void estimate_saysHowMuchPricesDiffer() {
        List<Sale> sales = IntStream.range(0, 21).boxed()
                .flatMap(i -> sales(1, 100, 50, 8_000 + i * 200, TODAY).stream()).toList();

        Estimate estimate = estimate(sales);

        assertThat(estimate.value()).isEqualByComparingTo("500000");
        assertThat(estimate.low()).isBetween(new BigDecimal("410000"), new BigDecimal("430000"));
        assertThat(estimate.high()).isBetween(new BigDecimal("570000"), new BigDecimal("590000"));
    }

    @Test
    void estimate_isEmpty_withTooFewLikeIt() {
        List<Sale> sales = new ArrayList<>(sales(7, 100, 50, 10_000, TODAY));
        //Much bigger, too old, and dated in the future by mistake
        sales.addAll(sales(10, 100, 90, 10_000, TODAY));
        sales.addAll(sales(10, 100, 50, 10_000, TODAY.minusYears(4)));
        sales.addAll(sales(10, 100, 50, 10_000, LocalDate.of(2103, 1, 1)));

        assertThat(FlatEstimator.estimate(HERE, AREA, sales, TODAY)).isEmpty();
    }

    private static Estimate estimate(List<Sale> sales) {
        return FlatEstimator.estimate(HERE, AREA, sales, TODAY).orElseThrow();
    }

    private static List<Sale> sales(int count, double metresAway, double area, double pricePerMetre, LocalDate date) {
        return Collections.nCopies(count, new Sale(HERE.north().doubleValue() + metresAway, HERE.east().doubleValue(),
                area, area * pricePerMetre, date));
    }
}
