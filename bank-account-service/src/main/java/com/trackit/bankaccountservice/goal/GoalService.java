package com.trackit.bankaccountservice.goal;

import com.trackit.bankaccountservice.dto.GoalRequestDTO;
import com.trackit.bankaccountservice.dto.GoalResponseDTO;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.fx.MainCurrency;
import com.trackit.bankaccountservice.fx.Rates;
import com.trackit.bankaccountservice.fx.RatesClient;
import com.trackit.bankaccountservice.model.Goal;
import com.trackit.bankaccountservice.model.GoalKind;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.GoalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * What the user saves for. Only the goal itself is kept here. How far along it is comes from accounts, investments and
 * property together, which only the web app has, as for net worth.
 */
@Service
@RequiredArgsConstructor
public class GoalService {

    private final GoalRepository repository;
    private final BankAccountRepository accountRepository;
    private final RatesClient ratesClient;
    private final Clock clock;

    //In the order they were added
    @Transactional(readOnly = true)
    public List<GoalResponseDTO> goals(UUID userId, String currency) {
        String main = MainCurrency.of(currency);
        List<Goal> goals = repository.findByUserIdOrderByCreatedAt(userId);
        Rates rates = goals.stream().allMatch(goal -> goal.getCurrency().equals(main)) ? Rates.none()
                : ratesClient.since(LocalDate.now(clock).minusDays(14));
        return goals.stream().map(goal -> new GoalResponseDTO(goal.getId().toString(), goal.getKind().name(), goal.getName(),
                inMain(goal.getTarget(), goal, rates, main), goal.getMonths(), main,
                goal.getDueOn() == null ? null : goal.getDueOn().toString(),
                goal.getAccountId() == null ? null : goal.getAccountId().toString(),
                goal.getAccountSource() == null ? null : goal.getAccountSource().name(),
                inMain(goal.getSaved(), goal, rates, main))).toList();
    }

    @Transactional
    public UUID add(UUID userId, GoalRequestDTO request) {
        if (request.kind().isOnlyOne() && repository.existsByUserIdAndKind(userId, request.kind())) {
            throw new IllegalArgumentException("You already have this goal");
        }
        Goal goal = new Goal();
        goal.setUserId(userId);
        goal.setKind(request.kind());
        goal.setCreatedAt(clock.instant());
        fill(goal, request);
        return repository.save(goal).getId();
    }

    @Transactional
    public void change(UUID userId, UUID id, GoalRequestDTO request) {
        Goal goal = find(userId, id);
        if (goal.getKind() != request.kind()) throw new IllegalArgumentException("A goal can't become another kind");
        fill(goal, request);
    }

    @Transactional
    public void remove(UUID userId, UUID id) {
        repository.delete(find(userId, id));
    }

    private Goal find(UUID userId, UUID id) {
        return repository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Goal not found: " + id));
    }

    //Only what its kind has, so that nothing left over from a form can confuse it later
    private void fill(Goal goal, GoalRequestDTO request) {
        GoalKind kind = goal.getKind();
        boolean fund = kind == GoalKind.EMERGENCY_FUND;
        boolean named = kind == GoalKind.NAMED;
        if (named && (request.name() == null || request.name().isBlank())) throw new IllegalArgumentException("A goal needs a name");
        if (fund && request.months() == null) throw new IllegalArgumentException("Say how many months it should be enough for");
        if (!fund && request.target() == null) throw new IllegalArgumentException("Say how much you want to save");
        if ((request.accountId() == null) != (request.accountSource() == null)) {
            throw new IllegalArgumentException("An account needs to be a bank or an investment account");
        }
        //An investment account is another service's, and one that isn't the user's just isn't found by the web app
        if (request.accountSource() == Goal.AccountSource.BANK
                && accountRepository.findByIdAndUserId(request.accountId(), goal.getUserId()).isEmpty()) {
            throw new ResourceNotFoundException("Account not found: " + request.accountId());
        }

        boolean inAccount = kind.isPutAside() && request.accountId() != null;
        goal.setName(named ? request.name().strip() : null);
        goal.setTarget(fund ? null : request.target());
        goal.setMonths(fund ? request.months() : null);
        goal.setCurrency(MainCurrency.of(request.currency()));
        goal.setDueOn(named ? request.dueOn() : null);
        goal.setAccountId(inAccount ? request.accountId() : null);
        goal.setAccountSource(inAccount ? request.accountSource() : null);
        goal.setSaved(!kind.isPutAside() || inAccount ? null : request.saved() == null ? BigDecimal.ZERO : request.saved());
    }

    private static UUID userId(Goal goal) {
        return goal.getUserId();
    }

    private static String inMain(BigDecimal amount, Goal goal, Rates rates, String main) {
        return amount == null ? null : rates.convertNow(amount, goal.getCurrency(), main)
                .map(converted -> converted.setScale(2, RoundingMode.HALF_UP).toPlainString()).orElse(null);
    }
}
