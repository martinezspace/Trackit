package com.trackit.analyticsservice.service;

import com.trackit.analyticsservice.repository.AccountRepository;
import com.trackit.analyticsservice.repository.AllocationRepository;
import com.trackit.analyticsservice.repository.CashflowRepository;
import com.trackit.analyticsservice.repository.DailyValueRepository;
import com.trackit.analyticsservice.repository.FxRateRepository;
import com.trackit.analyticsservice.repository.InvestmentFlowRepository;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

// A test on the real database, with everything the charts are built from
@Retention(RetentionPolicy.RUNTIME)
@JdbcTest
@Import({SnapshotStore.class, AccountSelector.class, RateLoader.class, AccountRepository.class,
        DailyValueRepository.class, CashflowRepository.class, InvestmentFlowRepository.class,
        AllocationRepository.class, FxRateRepository.class})
@interface ChartTest {}
