package com.trackit.bankaccountservice.model;

import com.trackit.bankaccountservice.budget.BudgetPeriod;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

//The user's own period for budgets. Without one it's a calendar month.
@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "budget_periods")
public class BudgetPeriodChoice {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 5)
    private BudgetPeriod.Kind kind;

    @Column(name = "start_day", nullable = false)
    private int startDay;
}
