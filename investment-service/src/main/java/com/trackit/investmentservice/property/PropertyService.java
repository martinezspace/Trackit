package com.trackit.investmentservice.property;

import com.trackit.investmentservice.dto.AssetDaysResponseDTO;
import com.trackit.investmentservice.dto.HouseNumberResponseDTO;
import com.trackit.investmentservice.dto.HouseNumberSearchDTO;
import com.trackit.investmentservice.dto.PlaceDTO;
import com.trackit.investmentservice.dto.PropertyCreateDTO;
import com.trackit.investmentservice.dto.PropertyResponseDTO;
import com.trackit.investmentservice.dto.PropertyUpdateDTO;
import com.trackit.investmentservice.dto.PropertyValueCreateDTO;
import com.trackit.investmentservice.dto.StreetResponseDTO;
import com.trackit.investmentservice.dto.TownResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.fx.FxRateService;
import com.trackit.investmentservice.fx.FxRates;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

//Flats, houses and land the user adds by hand. TrackIt values flats itself, from what similar ones nearby were sold for.
@Service
@RequiredArgsConstructor
public class PropertyService {

    private static final Logger log = LoggerFactory.getLogger(PropertyService.class);

    private static final LocalDate EARLIEST = LocalDate.of(1950, 1, 1);
    private static final int MOST_DAYS = 20_000;
    private static final BigDecimal ALL_OF_IT = BigDecimal.valueOf(100);
    //In metres. Wider only when too few flats were sold closer.
    private static final int[] DISTANCES = {500, 1_000, 3_000};

    private final PropertyRepository repository;
    private final Towns towns;
    private final AddressLookup addressLookup;
    private final PriceRegister priceRegister;
    private final FxRateService fxRateService;
    private final Clock clock;

    //Queries

    public List<PropertyResponseDTO> getAll(UUID userId, String currency) {
        List<Property> properties = repository.findAll(userId);
        Map<UUID, List<PropertyValue>> values = repository.findValues(properties.stream().map(Property::id).toList());
        FxRates rates = ratesSince(properties.isEmpty() ? Optional.empty() : Optional.of(today()), currency);
        return properties.stream()
                .map(property -> toResponse(property, values.getOrDefault(property.id(), List.of()), currency, rates)).toList();
    }

    //All of the user's property together on every day of a period, for the net worth
    public AssetDaysResponseDTO getDays(UUID userId, LocalDate from, LocalDate to, String currency) {
        if (from.isAfter(to)) throw new IllegalArgumentException("The period must start before it ends");
        if (from.plusDays(MOST_DAYS).isBefore(to)) throw new IllegalArgumentException("The period is too long");
        List<Property> properties = repository.findAll(userId);
        Map<UUID, List<PropertyValue>> values = repository.findValues(properties.stream().map(Property::id).toList());
        List<PropertyWorth> worths = properties.stream()
                .map(property -> new PropertyWorth(property, values.getOrDefault(property.id(), List.of())))
                .filter(worth -> worth.firstDay().isPresent()).toList();
        FxRates rates = ratesSince(worths.stream().map(worth -> worth.firstDay().orElseThrow()).min(Comparator.naturalOrder()), currency);

        List<AssetDaysResponseDTO.AssetDayResponseDTO> days = from.datesUntil(to.plusDays(1)).map(day -> {
            Sum value = new Sum();
            Sum putIn = new Sum();
            for (PropertyWorth worth : worths) {
                Optional<BigDecimal> now = worth.on(day);
                if (now.isEmpty()) continue;
                LocalDate first = worth.firstDay().orElseThrow();
                value.add(rates.convertOn(now.get(), FxRates.PLN, currency, day));
                putIn.add(rates.convertOn(worth.on(first).orElseThrow(), FxRates.PLN, currency, first));
            }
            return new AssetDaysResponseDTO.AssetDayResponseDTO(day.toString(), value.text(), putIn.text());
        }).toList();
        return new AssetDaysResponseDTO(currency, days);
    }

    //An address is chosen in three steps: a town, a street of it, and a number on that street

    public List<TownResponseDTO> findTowns(String name) {
        return towns.find(name).stream().map(town -> new TownResponseDTO(town.id(), town.name(), town.where())).toList();
    }

    public List<StreetResponseDTO> findStreets(String townId) {
        return lookUp(() -> addressLookup.findStreets(townId)).stream()
                .map(street -> new StreetResponseDTO(street.id(), street.name())).toList();
    }

    public List<HouseNumberResponseDTO> findNumbers(HouseNumberSearchDTO search) {
        return lookUp(() -> addressLookup.findNumbers(search.getTownId(), search.getStreetId())).stream()
                .map(each -> new HouseNumberResponseDTO(each.number(), toDTO(each.place()))).toList();
    }

    private static <T> T lookUp(Supplier<T> question) {
        try {
            return question.get();
        } catch (RestClientException e) {
            //Without the message, which could name the address
            log.warn("The address lookup failed: {}", e.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The address lookup isn't answering. Try again in a moment.");
        }
    }

    //Changes

    @Transactional
    public UUID add(UUID userId, PropertyCreateDTO request) {
        if ((request.getBoughtOn() == null) != (request.getBoughtFor() == null)) {
            throw new IllegalArgumentException("Give both the day and the price of the purchase, or neither");
        }
        Property property = new Property(UUID.randomUUID(), userId, request.getType(), request.getName().strip(),
                toPlace(request.getPlace()), request.getArea(),
                request.getSharePct() == null ? ALL_OF_IT : request.getSharePct(), null, false, null);
        property = property.withEstimated(request.getValue() == null && property.canBeEstimated());
        if (request.getValue() == null && request.getBoughtFor() == null && !property.estimated()) {
            throw new IllegalArgumentException("Say what it's worth. TrackIt can estimate only flats, from their address and area.");
        }
        repository.save(property);
        if (request.getBoughtOn() != null) {
            requirePast(request.getBoughtOn());
            repository.saveValue(property.id(), PropertyValue.typedIn(request.getBoughtOn(), request.getBoughtFor(), PropertyValue.Source.PAID));
        }
        if (request.getValue() != null) {
            repository.saveValue(property.id(), PropertyValue.typedIn(today(), request.getValue(), PropertyValue.Source.OWN));
        }
        return property.id();
    }

    @Transactional
    public void change(UUID userId, UUID id, PropertyUpdateDTO request) {
        Property before = find(userId, id);
        if (request.getSoldOn() != null) requirePast(request.getSoldOn());
        Place place = toPlace(request.getPlace());
        boolean isSameFlat = samePlace(before.place(), place) && sameNumber(before.area(), request.getArea());
        Property after = new Property(id, userId, before.type(), request.getName().strip(), place, request.getArea(),
                request.getSharePct(), request.getSoldOn(), before.estimated(), isSameFlat ? before.checkedOn() : null);
        if (!isSameFlat) {
            //They were about another flat
            boolean hasOwnValue = valuesOf(id).stream().anyMatch(each -> each.source() != PropertyValue.Source.ESTIMATE);
            if (!hasOwnValue && !after.canBeEstimated()) {
                throw new IllegalArgumentException("Without its address and area, first type in what it's worth");
            }
            repository.deleteEstimates(id);
            after = after.withEstimated(before.estimated() && after.canBeEstimated());
        }
        repository.save(after);
    }

    @Transactional
    public void remove(UUID userId, UUID id) {
        repository.delete(find(userId, id).id());
    }

    //The user's own value. It counts from then on instead of estimates, unless it's about the past.
    @Transactional
    public void addValue(UUID userId, UUID id, PropertyValueCreateDTO request) {
        Property property = find(userId, id);
        requirePast(request.getDate());
        List<PropertyValue> values = valuesOf(id);
        boolean isNewest = values.stream().noneMatch(each -> each.date().isAfter(request.getDate()));
        //The day it was bought keeps saying that a corrected price was paid
        boolean wasPaid = values.stream().anyMatch(each -> each.date().equals(request.getDate()) && each.source() == PropertyValue.Source.PAID);
        repository.saveValue(id, PropertyValue.typedIn(request.getDate(), request.getValue(),
                wasPaid ? PropertyValue.Source.PAID : PropertyValue.Source.OWN));
        if (isNewest && !wasPaid) repository.save(property.withEstimated(false));
    }

    @Transactional
    public void removeValue(UUID userId, UUID id, LocalDate date) {
        Property property = find(userId, id);
        List<PropertyValue> values = valuesOf(id);
        PropertyValue value = values.stream().filter(each -> each.date().equals(date)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Value Not Found"));
        //The next one would only bring it back
        if (property.estimated() && value.source() == PropertyValue.Source.ESTIMATE) {
            throw new IllegalArgumentException("Type in your own value instead of removing an estimate");
        }
        if (values.size() == 1 && !property.estimated()) {
            throw new IllegalArgumentException("It needs at least one value");
        }
        repository.deleteValue(id, date);
    }

    //Without a database transaction, because the register can take some seconds
    public void estimate(UUID userId, UUID id) {
        Property property = find(userId, id);
        if (!property.canBeEstimated()) {
            throw new IllegalArgumentException("Only a flat with an address and an area can be estimated");
        }
        if (property.soldOn() != null) throw new IllegalArgumentException("It's sold already");
        if (property.estimated() && today().equals(property.checkedOn())) return;
        try {
            estimate(property);
        } catch (RestClientException | RegisterAnswer.UnreadableException e) {
            log.warn("The register of prices failed: {}", e.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The register of prices isn't answering. Try again in a moment.");
        }
    }

    //With too few sales nearby, only the day is saved, and what was known before still counts
    void estimate(Property property) {
        Optional<Estimate> estimate = Optional.empty();
        for (int distance : DISTANCES) {
            List<Sale> sales = priceRegister.findSales(property.place(), distance, today().minusYears(FlatEstimator.YEARS));
            estimate = FlatEstimator.estimate(property.place(), property.area(), sales, today());
            if (estimate.isPresent()) break;
        }
        //It can be deleted or changed while the register answers
        Property now = repository.find(property.id(), property.userId()).orElse(null);
        if (now == null || !samePlace(now.place(), property.place()) || !sameNumber(now.area(), property.area())) return;
        estimate.ifPresent(found -> repository.saveValue(now.id(), PropertyValue.estimated(today(), found)));
        repository.save(now.withEstimated(true).withCheckedOn(today()));
    }

    //Helpers

    private Property find(UUID userId, UUID id) {
        return repository.find(id, userId).orElseThrow(() -> new ResourceNotFoundException("Property Not Found"));
    }

    private List<PropertyValue> valuesOf(UUID id) {
        return repository.findValues(List.of(id)).getOrDefault(id, List.of());
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private void requirePast(LocalDate date) {
        if (date.isAfter(today())) throw new IllegalArgumentException("The day can't be in the future");
        if (date.isBefore(EARLIEST)) throw new IllegalArgumentException("The day is too long ago");
    }

    //Before any database transaction, because NBP can be slow
    private FxRates ratesSince(Optional<LocalDate> first, String currency) {
        if (!currency.equals(FxRates.PLN)) first.ifPresent(fxRateService::ensureSince);
        return fxRateService.load(List.of(currency));
    }

    private PropertyResponseDTO toResponse(Property property, List<PropertyValue> values, String currency, FxRates rates) {
        PropertyWorth worth = new PropertyWorth(property, values);
        PropertyResponseDTO response = new PropertyResponseDTO();
        response.setId(property.id().toString());
        response.setType(property.type().name());
        response.setName(property.name());
        response.setPlace(property.place() == null ? null : toDTO(property.place()));
        response.setArea(property.area() == null ? null : property.area().stripTrailingZeros().toPlainString());
        response.setSharePct(property.sharePct().stripTrailingZeros().toPlainString());
        response.setSoldOn(property.soldOn() == null ? null : property.soldOn().toString());
        response.setEstimated(property.estimated());
        response.setCanBeEstimated(property.canBeEstimated());
        response.setCheckedOn(property.checkedOn() == null ? null : property.checkedOn().toString());
        response.setValue(worth.on(today()).flatMap(value -> now(value, currency, rates)).orElse(null));

        List<PropertyValue> newestFirst = new ArrayList<>(values).reversed();
        response.setValues(newestFirst.stream().map(value -> {
            PropertyResponseDTO.PropertyValueResponseDTO dto = new PropertyResponseDTO.PropertyValueResponseDTO();
            dto.setDate(value.date().toString());
            dto.setValue(value.value().toPlainString());
            dto.setSource(value.source().name());
            return dto;
        }).toList());
        newestFirst.stream().filter(value -> value.estimate() != null).findFirst().ifPresent(value -> {
            Estimate estimate = value.estimate();
            PropertyResponseDTO.PropertyEstimateResponseDTO dto = new PropertyResponseDTO.PropertyEstimateResponseDTO();
            dto.setDate(value.date().toString());
            dto.setValue(now(worth.partOf(estimate.value()), currency, rates).orElse(null));
            dto.setLow(now(worth.partOf(estimate.low()), currency, rates).orElse(null));
            dto.setHigh(now(worth.partOf(estimate.high()), currency, rates).orElse(null));
            dto.setSales(estimate.sales());
            dto.setDistance(estimate.distance());
            dto.setNewestSale(estimate.newestSale().toString());
            response.setEstimate(dto);
        });
        return response;
    }

    private static Optional<String> now(BigDecimal zloty, String currency, FxRates rates) {
        return rates.convertNow(zloty, FxRates.PLN, currency).map(PropertyService::money);
    }

    private static String money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static boolean samePlace(Place a, Place b) {
        if (a == null || b == null) return a == b;
        return sameNumber(a.north(), b.north()) && sameNumber(a.east(), b.east());
    }

    private static boolean sameNumber(BigDecimal a, BigDecimal b) {
        return a == null || b == null ? Objects.equals(a, b) : a.compareTo(b) == 0;
    }

    private static Place toPlace(PlaceDTO dto) {
        return dto == null ? null : new Place(dto.getAddress().strip(), new BigDecimal(dto.getNorth()), new BigDecimal(dto.getEast()));
    }

    private static PlaceDTO toDTO(Place place) {
        return new PlaceDTO(place.address(), place.north().toPlainString(), place.east().toPlainString());
    }

    //Adds up, and an unknown part makes the whole unknown
    private static final class Sum {
        private BigDecimal sum = BigDecimal.ZERO;

        void add(Optional<BigDecimal> amount) {
            sum = sum == null || amount.isEmpty() ? null : sum.add(amount.get());
        }

        String text() {
            return sum == null ? null : money(sum);
        }
    }
}
