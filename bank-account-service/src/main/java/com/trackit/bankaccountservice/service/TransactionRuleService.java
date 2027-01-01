package com.trackit.bankaccountservice.service;

import com.trackit.bankaccountservice.category.Categoriser;
import com.trackit.bankaccountservice.category.RuleLearner;
import com.trackit.bankaccountservice.category.RuleUse;
import com.trackit.bankaccountservice.dto.RulePreviewRequestDTO;
import com.trackit.bankaccountservice.dto.RulePreviewResponseDTO;
import com.trackit.bankaccountservice.dto.TransactionRuleCreateDTO;
import com.trackit.bankaccountservice.dto.TransactionRuleResponseDTO;
import com.trackit.bankaccountservice.dto.TransactionRuleUpdateDTO;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.mapper.TransactionMapper;
import com.trackit.bankaccountservice.mapper.TransactionRuleMapper;
import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.model.TransactionRule;
import com.trackit.bankaccountservice.repository.CategoryRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import com.trackit.bankaccountservice.repository.TransactionRuleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RequiredArgsConstructor
@Service
public class TransactionRuleService {

    private final TransactionRuleRepository ruleRepository;
    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionRuleMapper mapper;
    private final TransactionMapper transactionMapper;
    private final RuleLearner ruleLearner;
    private final Categoriser categoriser;

    private static final int SHOWN_IN_PREVIEW = 5;

    // Queries

    @Transactional(readOnly = true)
    public List<TransactionRuleResponseDTO> getAllRulesForUser(UUID userId) {
        List<TransactionRule> rules = ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId);
        if (rules.isEmpty()) return List.of();
        Map<TransactionRule, Integer> counts = RuleUse.count(rules, transactionRepository.findByUserId(userId));
        return rules.stream().map(rule -> mapper.toResponseDTO(rule, counts.getOrDefault(rule, 0))).toList();
    }

    @Transactional(readOnly = true)
    public TransactionRuleResponseDTO getRuleById(UUID id, UUID userId) {
        return withPayments(findRule(id, userId));
    }

    @Transactional(readOnly = true)
    public RulePreviewResponseDTO previewRule(UUID userId, RulePreviewRequestDTO request) {
        TransactionRule existing = request.ruleId() == null ? null : findRule(request.ruleId(), userId);
        TransactionRule draft = new TransactionRule();
        draft.setMatchField(request.matchField());
        draft.setMatchPattern(request.matchPattern());
        draft.setDirection(request.direction());
        draft.setCategory(findCategory(request.categoryId(), userId));
        if (existing != null) {
            draft.setAmountMin(existing.getAmountMin());
            draft.setAmountMax(existing.getAmountMax());
        }
        // A new rule goes before the others, and a changed one stays where it is
        List<TransactionRule> before = existing == null || !existing.isActive() ? List.of()
                : ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId).stream()
                        .takeWhile(rule -> !rule.getId().equals(existing.getId())).toList();
        RuleUse.Effect effect = RuleUse.of(draft, before, transactionRepository.findByUserId(userId));
        int fits = effect.fits().size();
        return new RulePreviewResponseDTO(fits, effect.already(), effect.changes(),
                fits - effect.already() - effect.changes(),
                effect.fits().stream().limit(SHOWN_IN_PREVIEW).map(transactionMapper::toResponseDTO).toList());
    }

    // Commands. Each one categorises again, so that older transactions follow the rules as they are now.

    @Transactional
    public TransactionRuleResponseDTO createRule(UUID userId, TransactionRuleCreateDTO request) {
        TransactionRule rule = mapper.toEntity(request, findCategory(request.getCategoryId(), userId), userId);
        if (request.getPriority() == null) {
            List<TransactionRule> others = ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId);
            rule.setPriority(others.isEmpty() ? 1 : others.getFirst().getPriority() + 1);
        }
        TransactionRule saved = ruleRepository.save(rule);
        categoriser.categorise(userId);
        return withPayments(saved);
    }

    @Transactional
    public TransactionRuleResponseDTO updateRule(UUID id, UUID userId, TransactionRuleUpdateDTO request) {
        TransactionRule existing = findRule(id, userId);
        // Resolve new category only if caller is changing it
        Category category = request.getCategoryId() != null ? findCategory(request.getCategoryId(), userId) : null;
        TransactionRule saved = ruleRepository.save(mapper.applyUpdate(existing, request, category));
        categoriser.categorise(userId);
        return withPayments(saved);
    }

    //Rules from the categories the user chose without remembering them, then categorises again. Returns how many.
    @Transactional
    public int learnRules(UUID userId) {
        int added = ruleLearner.learn(userId);
        if (added > 0) categoriser.categorise(userId);
        return added;
    }

    @Transactional
    public void deleteRule(UUID id, UUID userId) {
        TransactionRule existing = findRule(id, userId);
        // Soft delete - keeps history and allows recovery if deleted by mistake
        existing.setActive(false);
        ruleRepository.save(existing);
        categoriser.categorise(userId);
    }

    private TransactionRuleResponseDTO withPayments(TransactionRule rule) {
        List<TransactionRule> rules = ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(rule.getUserId());
        return mapper.toResponseDTO(rule,
                RuleUse.count(rules, transactionRepository.findByUserId(rule.getUserId())).entrySet().stream()
                        .filter(counted -> counted.getKey() == rule).mapToInt(Map.Entry::getValue).sum());
    }

    // Ownership is part of the query, so someone else's is "not found"
    private TransactionRule findRule(UUID id, UUID userId) {
        return ruleRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Rule not found: " + id));
    }

    private Category findCategory(UUID id, UUID userId) {
        return categoryRepository.findById(id)
                .filter(found -> found.isUsableBy(userId))
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + id));
    }
}
