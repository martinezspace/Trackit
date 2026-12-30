package com.trackit.socialservice.model;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

//Limits two partners set together for what they share. It goes with the partnership.
@Entity
@Table(name = "household_budgets")
@Getter
@NoArgsConstructor
public class HouseholdBudget {

    public enum Period { MONTH, WEEK }

    @Id
    private UUID partnershipId;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind")
    private Period period;

    //The day of the month it starts on, or the weekday, where 1 is Monday
    private int startDay;

    private String currency;

    //By the category's key, as HouseholdCategories gives it
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "household_budget_limits", joinColumns = @JoinColumn(name = "partnership_id"))
    @MapKeyColumn(name = "category")
    private Map<String, Limit> limits = new HashMap<>();

    @Embeddable
    public record Limit(String name, BigDecimal amount) {}

    public HouseholdBudget(UUID partnershipId) {
        this.partnershipId = partnershipId;
    }

    public void change(Period period, int startDay, String currency, Map<String, Limit> limits) {
        if (startDay < 1 || startDay > (period == Period.WEEK ? 7 : 31)) {
            throw new IllegalArgumentException("The budget can't start on that day");
        }
        this.period = period;
        this.startDay = startDay;
        this.currency = currency;
        this.limits.keySet().retainAll(limits.keySet());
        this.limits.putAll(limits);
    }
}
