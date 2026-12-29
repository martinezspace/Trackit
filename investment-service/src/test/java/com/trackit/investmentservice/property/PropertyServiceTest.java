package com.trackit.investmentservice.property;

import com.trackit.investmentservice.dto.AssetDaysResponseDTO;
import com.trackit.investmentservice.dto.HouseNumberSearchDTO;
import com.trackit.investmentservice.dto.PlaceDTO;
import com.trackit.investmentservice.dto.PropertyCreateDTO;
import com.trackit.investmentservice.dto.PropertyResponseDTO;
import com.trackit.investmentservice.dto.PropertyUpdateDTO;
import com.trackit.investmentservice.dto.PropertyValueCreateDTO;
import com.trackit.investmentservice.dto.TownResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.fx.FxRate;
import com.trackit.investmentservice.fx.FxRateService;
import com.trackit.investmentservice.fx.FxRates;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

//Against a real database, with made-up registers. Today is 29 December 2026.
@DataJpaTest
@Import({PropertyService.class, PropertyRepository.class, PropertyEstimateJob.class, Towns.class})
class PropertyServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 29);
    private static final PlaceDTO PLACE = new PlaceDTO("Zmyślona 1, 00-001 Miasto", "486993.22", "637005.05");

    @TestConfiguration
    static class OnThatDay {
        @Bean
        Clock clock() {
            return Clock.fixed(TODAY.atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        }
    }

    @Autowired private PropertyService service;
    @Autowired private PropertyRepository repository;
    @Autowired private PropertyEstimateJob job;
    @MockitoBean private AddressLookup addressLookup;
    @MockitoBean private PriceRegister register;
    @MockitoBean private FxRateService fxRateService;

    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        when(fxRateService.load(any())).thenReturn(new FxRates(List.of(
                new FxRate("EUR", LocalDate.of(2020, 1, 1), new BigDecimal("4.00")),
                new FxRate("EUR", LocalDate.of(2026, 12, 28), new BigDecimal("5.00"))), TODAY));
        when(register.findSales(any(), anyInt(), any())).thenReturn(sales(10));
    }

    //Adding

    @Test
    void add_waitsForAnEstimate_whenItsAFlatWithAnAddress() {
        UUID id = service.add(userId, flat());

        PropertyResponseDTO before = get(id);
        assertThat(before.isEstimated()).isTrue();
        assertThat(before.getValue()).isNull();
        assertThat(before.getCheckedOn()).isNull();

        service.estimate(userId, id);

        PropertyResponseDTO after = get(id);
        assertThat(after.getValue()).isEqualTo("500000.00");
        assertThat(after.getCheckedOn()).isEqualTo("2026-12-29");
        assertThat(after.getEstimate().getLow()).isEqualTo("500000.00");
        assertThat(after.getEstimate().getSales()).isEqualTo(10);
        assertThat(after.getEstimate().getNewestSale()).isEqualTo("2026-12-29");
        assertThat(after.getPlace().getAddress()).isEqualTo("Zmyślona 1, 00-001 Miasto");
    }

    @Test
    void add_keepsWhatWasPaid_andTheUsersOwnValue() {
        PropertyCreateDTO request = request(PropertyType.HOUSE);
        request.setBoughtOn(LocalDate.of(2020, 6, 1));
        request.setBoughtFor(new BigDecimal("400000"));
        request.setValue(new BigDecimal("700000"));
        request.setSharePct(new BigDecimal("50"));

        PropertyResponseDTO house = get(service.add(userId, request));

        assertThat(house.isEstimated()).isFalse();
        assertThat(house.isCanBeEstimated()).isFalse();
        assertThat(house.getValue()).isEqualTo("350000.00");
        assertThat(house.getValues()).extracting(PropertyResponseDTO.PropertyValueResponseDTO::getDate, PropertyResponseDTO.PropertyValueResponseDTO::getValue,
                        PropertyResponseDTO.PropertyValueResponseDTO::getSource)
                .containsExactly(tuple("2026-12-29", "700000.00", "OWN"), tuple("2020-06-01", "400000.00", "PAID"));
    }

    @Test
    void add_isRefused_whenNothingSaysWhatItsWorth() {
        PropertyCreateDTO house = request(PropertyType.HOUSE);
        house.setPlace(PLACE);
        house.setArea(new BigDecimal("120"));
        assertThatThrownBy(() -> service.add(userId, house)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Say what it's worth");

        PropertyCreateDTO noPrice = flat();
        noPrice.setBoughtOn(LocalDate.of(2020, 6, 1));
        assertThatThrownBy(() -> service.add(userId, noPrice)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("both");

        PropertyCreateDTO future = flat();
        future.setBoughtOn(TODAY.plusDays(1));
        future.setBoughtFor(BigDecimal.TEN);
        assertThatThrownBy(() -> service.add(userId, future)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("future");
    }

    //Estimates

    @Test
    void estimate_looksFurther_whenTooFewWereSoldNearby() {
        when(register.findSales(any(), eq(500), any())).thenReturn(sales(3));
        when(register.findSales(any(), eq(1000), any())).thenReturn(sales(9));
        UUID id = service.add(userId, flat());

        service.estimate(userId, id);

        assertThat(get(id).getEstimate().getSales()).isEqualTo(9);
        verify(register, never()).findSales(any(), eq(3000), any());
    }

    @Test
    void estimate_saysOnlyThatItLooked_whenTooFewWereSoldAnywhere() {
        when(register.findSales(any(), anyInt(), any())).thenReturn(sales(3));
        PropertyCreateDTO request = flat();
        request.setBoughtOn(LocalDate.of(2020, 6, 1));
        request.setBoughtFor(new BigDecimal("400000"));
        UUID id = service.add(userId, request);

        service.estimate(userId, id);

        PropertyResponseDTO flat = get(id);
        assertThat(flat.getCheckedOn()).isEqualTo("2026-12-29");
        assertThat(flat.getEstimate()).isNull();
        assertThat(flat.getValue()).isEqualTo("400000.00");
    }

    @Test
    void estimate_asksTheRegisterOnceADay() {
        UUID id = service.add(userId, flat());
        service.estimate(userId, id);
        service.estimate(userId, id);

        verify(register, times(1)).findSales(any(), anyInt(), any());
    }

    @Test
    void estimate_answers502_whenTheRegisterIsDown_andTheNextTryWorks() {
        UUID id = service.add(userId, flat());
        when(register.findSales(any(), anyInt(), any())).thenThrow(new ResourceAccessException("down")).thenReturn(sales(10));

        assertThatThrownBy(() -> service.estimate(userId, id)).isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("502").hasMessageContaining("isn't answering");
        assertThat(get(id).getCheckedOn()).isNull();

        service.estimate(userId, id);
        assertThat(get(id).getValue()).isEqualTo("500000.00");
    }

    @Test
    void estimate_isRefused_forWhatCantBeEstimated() {
        PropertyCreateDTO house = request(PropertyType.HOUSE);
        house.setPlace(PLACE);
        house.setArea(new BigDecimal("120"));
        house.setValue(BigDecimal.TEN);
        UUID id = service.add(userId, house);

        assertThatThrownBy(() -> service.estimate(userId, id)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void job_valuesWhatWaitsLongerThanAMonth_andSkipsWhatCannotWork() {
        UUID waiting = service.add(userId, flat());
        UUID fresh = service.add(userId, flat());
        UUID sold = service.add(userId, flat());
        UUID own = service.add(userId, flat());
        repository.save(find(fresh).withCheckedOn(TODAY.minusDays(20)));
        PropertyUpdateDTO sale = update();
        sale.setSoldOn(TODAY.minusDays(1));
        service.change(userId, sold, sale);
        service.addValue(userId, own, value(TODAY, "450000"));

        job.update();

        assertThat(get(waiting).getEstimate()).isNotNull();
        assertThat(List.of(get(fresh), get(sold), get(own))).allSatisfy(each -> assertThat(each.getEstimate()).isNull());
    }

    //Own values

    @Test
    void addValue_countsInsteadOfEstimates_untilOneIsAskedForAgain() {
        UUID id = service.add(userId, flat());
        service.estimate(userId, id);

        service.addValue(userId, id, value(TODAY, "450000"));
        assertThat(get(id).isEstimated()).isFalse();
        assertThat(get(id).getValue()).isEqualTo("450000.00");

        service.estimate(userId, id);
        assertThat(get(id).isEstimated()).isTrue();
        assertThat(get(id).getValue()).isEqualTo("500000.00");
    }

    @Test
    void addValue_keepsTheEstimates_whenItsAboutThePast() {
        UUID id = service.add(userId, flat());
        service.estimate(userId, id);

        service.addValue(userId, id, value(LocalDate.of(2024, 1, 1), "420000"));

        assertThat(get(id).isEstimated()).isTrue();
        assertThat(get(id).getValue()).isEqualTo("500000.00");
        assertThat(get(id).getValues()).hasSize(2);
    }

    @Test
    void removeValue_keepsTheLastOne_unlessItsEstimated() {
        PropertyCreateDTO house = request(PropertyType.HOUSE);
        house.setValue(new BigDecimal("700000"));
        UUID id = service.add(userId, house);
        service.addValue(userId, id, value(LocalDate.of(2024, 1, 1), "600000"));

        service.removeValue(userId, id, TODAY);

        assertThat(get(id).getValue()).isEqualTo("600000.00");
        assertThatThrownBy(() -> service.removeValue(userId, id, LocalDate.of(2024, 1, 1)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("at least one");
        assertThatThrownBy(() -> service.removeValue(userId, id, TODAY)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void removeValue_isRefusedForAnEstimate_whileItsEstimated() {
        UUID id = service.add(userId, flat());
        service.estimate(userId, id);
        assertThatThrownBy(() -> service.removeValue(userId, id, TODAY)).isInstanceOf(IllegalArgumentException.class);

        service.addValue(userId, id, value(TODAY, "450000"));
        service.addValue(userId, id, value(TODAY.minusDays(1), "440000"));
        service.removeValue(userId, id, TODAY);
        assertThat(get(id).getValue()).isEqualTo("440000.00");
    }

    //Changing and removing

    @Test
    void change_forgetsEstimates_whenItsAnotherFlat() {
        UUID id = service.add(userId, flat());
        service.estimate(userId, id);

        PropertyUpdateDTO renamed = update();
        renamed.setName("Renamed");
        renamed.setSharePct(new BigDecimal("50"));
        service.change(userId, id, renamed);
        assertThat(get(id).getName()).isEqualTo("Renamed");
        assertThat(get(id).getValue()).isEqualTo("250000.00");

        PropertyUpdateDTO bigger = update();
        bigger.setArea(new BigDecimal("60"));
        service.change(userId, id, bigger);
        assertThat(get(id).getEstimate()).isNull();
        assertThat(get(id).getCheckedOn()).isNull();
        assertThat(get(id).isEstimated()).isTrue();

        PropertyUpdateDTO nowhere = update();
        nowhere.setPlace(null);
        assertThatThrownBy(() -> service.change(userId, id, nowhere)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void property_isNotFound_bySomeoneElse() {
        UUID id = service.add(userId, flat());
        UUID other = UUID.randomUUID();

        assertThat(service.getAll(other, "PLN")).isEmpty();
        assertThatThrownBy(() -> service.change(other, id, update())).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.remove(other, id)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.estimate(other, id)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.addValue(other, id, value(TODAY, "1"))).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.removeValue(other, id, TODAY)).isInstanceOf(ResourceNotFoundException.class);

        service.remove(userId, id);
        assertThat(service.getAll(userId, "PLN")).isEmpty();
    }

    //Every day

    @Test
    void getDays_addsUpWhatWasOwned_andWhatItCostWhenItFirstCounted() {
        PropertyCreateDTO house = request(PropertyType.HOUSE);
        house.setBoughtOn(TODAY.minusDays(2));
        house.setBoughtFor(new BigDecimal("400000"));
        house.setValue(new BigDecimal("420000"));
        service.add(userId, house);
        PropertyCreateDTO land = request(PropertyType.LAND);
        land.setValue(new BigDecimal("100000"));
        service.add(userId, land);

        AssetDaysResponseDTO days = service.getDays(userId, TODAY.minusDays(3), TODAY, "PLN");

        assertThat(days.getDays()).extracting(AssetDaysResponseDTO.AssetDayResponseDTO::getDate, AssetDaysResponseDTO.AssetDayResponseDTO::getValue,
                        AssetDaysResponseDTO.AssetDayResponseDTO::getPutIn)
                .containsExactly(tuple("2026-12-26", "0.00", "0.00"), tuple("2026-12-27", "400000.00", "400000.00"),
                        tuple("2026-12-28", "410000.00", "400000.00"), tuple("2026-12-29", "520000.00", "500000.00"));
    }

    @Test
    void getDays_convertsEachDayWithItsOwnRate() {
        PropertyCreateDTO house = request(PropertyType.HOUSE);
        house.setBoughtOn(LocalDate.of(2020, 6, 1));
        house.setBoughtFor(new BigDecimal("400000"));
        house.setValue(new BigDecimal("700000"));
        service.add(userId, house);

        AssetDaysResponseDTO.AssetDayResponseDTO today = service.getDays(userId, TODAY, TODAY, "EUR").getDays().getFirst();

        assertThat(today.getValue()).isEqualTo("140000.00");
        assertThat(today.getPutIn()).isEqualTo("100000.00");
        verify(fxRateService).ensureSince(LocalDate.of(2020, 6, 1));
    }

    @Test
    void getDays_isUnknown_withoutARate() {
        when(fxRateService.load(any())).thenReturn(new FxRates(List.of(), TODAY));
        PropertyCreateDTO house = request(PropertyType.HOUSE);
        house.setValue(new BigDecimal("700000"));
        service.add(userId, house);

        assertThat(service.getDays(userId, TODAY, TODAY, "EUR").getDays().getFirst().getValue()).isNull();
    }

    @Test
    void getDays_isRefused_forAnEndlessPeriod() {
        assertThatThrownBy(() -> service.getDays(userId, LocalDate.of(1, 1, 1), TODAY, "PLN")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.getDays(userId, TODAY, TODAY.minusDays(1), "PLN")).isInstanceOf(IllegalArgumentException.class);
    }

    //Addresses

    @Test
    void findTowns_saysWhereEachIs() {
        assertThat(service.findTowns("Gdynia")).extracting(TownResponseDTO::getName, TownResponseDTO::getWhere)
                .contains(tuple("Gdynia", "pomorskie"), tuple("Gdynia", "Brodnica, kujawsko-pomorskie"));
    }

    @Test
    void findNumbers_answers502_withoutSayingWhichStreet() {
        HouseNumberSearchDTO search = new HouseNumberSearchDTO();
        search.setTownId("0934100");
        search.setStreetId("06285");
        when(addressLookup.findNumbers("0934100", "06285")).thenThrow(new ResourceAccessException("ulic=06285"));

        assertThatThrownBy(() -> service.findNumbers(search)).isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("502").hasMessageNotContaining("06285");
    }

    //Helpers

    private PropertyResponseDTO get(UUID id) {
        return service.getAll(userId, "PLN").stream().filter(each -> each.getId().equals(id.toString())).findFirst().orElseThrow();
    }

    private Property find(UUID id) {
        return repository.find(id, userId).orElseThrow();
    }

    private static PropertyCreateDTO request(PropertyType type) {
        PropertyCreateDTO request = new PropertyCreateDTO();
        request.setType(type);
        request.setName("Mine");
        return request;
    }

    private static PropertyCreateDTO flat() {
        PropertyCreateDTO request = request(PropertyType.FLAT);
        request.setPlace(PLACE);
        request.setArea(new BigDecimal("50"));
        return request;
    }

    private static PropertyUpdateDTO update() {
        PropertyUpdateDTO request = new PropertyUpdateDTO();
        request.setName("Mine");
        request.setPlace(PLACE);
        request.setArea(new BigDecimal("50"));
        request.setSharePct(new BigDecimal("100"));
        return request;
    }

    private static PropertyValueCreateDTO value(LocalDate date, String value) {
        PropertyValueCreateDTO request = new PropertyValueCreateDTO();
        request.setDate(date);
        request.setValue(new BigDecimal(value));
        return request;
    }

    private static List<Sale> sales(int count) {
        return Collections.nCopies(count, new Sale(486993, 637005, 50, 500_000, TODAY));
    }
}
