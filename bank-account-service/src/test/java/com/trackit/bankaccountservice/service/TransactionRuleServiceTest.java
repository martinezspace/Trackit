package com.trackit.bankaccountservice.service;

import com.trackit.bankaccountservice.category.Categoriser;
import com.trackit.bankaccountservice.category.RuleLearner;
import com.trackit.bankaccountservice.dto.RulePreviewRequestDTO;
import com.trackit.bankaccountservice.dto.TransactionRuleCreateDTO;
import com.trackit.bankaccountservice.dto.TransactionRuleResponseDTO;
import com.trackit.bankaccountservice.dto.TransactionRuleUpdateDTO;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.mapper.TransactionMapper;
import com.trackit.bankaccountservice.mapper.TransactionRuleMapper;
import com.trackit.bankaccountservice.model.*;
import com.trackit.bankaccountservice.repository.CategoryRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import com.trackit.bankaccountservice.repository.TransactionRuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

public class TransactionRuleServiceTest {

    @Mock
    private TransactionRuleRepository transactionRuleRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private TransactionRuleMapper transactionRuleMapper;

    @Mock
    private TransactionMapper transactionMapper;

    @Mock
    private RuleLearner ruleLearner;

    @Mock
    private Categoriser categoriser;

    @InjectMocks
    private TransactionRuleService transactionRuleService;

    private UUID userId;
    private UUID ruleId;
    private UUID categoryId;
    private Category foodCategory;
    private TransactionRule testRule;
    private TransactionRuleResponseDTO testResponseDTO;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);

        userId = UUID.randomUUID();
        ruleId = UUID.randomUUID();
        categoryId = UUID.randomUUID();

        // Build reusable food category
        foodCategory = new Category();
        foodCategory.setName("Food & Dining");
        foodCategory.setType(CategoryType.DEBIT);
        foodCategory.setSystem(true);

        // Build reusable test rule
        testRule = new TransactionRule();
        testRule.setUserId(userId);
        testRule.setName("Lidl rule");
        testRule.setMatchField(RuleMatchField.MERCHANT);
        testRule.setMatchPattern("lidl");
        testRule.setCategory(foodCategory);
        testRule.setPriority(100);
        testRule.setActive(true);

        // Build reusable test response DTO
        testResponseDTO = new TransactionRuleResponseDTO();
        testResponseDTO.setId(ruleId.toString());
        testResponseDTO.setName("Lidl rule");
        testResponseDTO.setMatchPattern("lidl");
        testResponseDTO.setPriority(100);
        testResponseDTO.setActive(true);
    }

    // getAllRulesForUser

    @Test
    public void learnRules_categorisesAgain_whenItAddedRules() {
        when(ruleLearner.learn(userId)).thenReturn(4);

        assertThat(transactionRuleService.learnRules(userId)).isEqualTo(4);
        verify(categoriser).categorise(userId);
    }

    @Test
    public void learnRules_leavesCategoriesAsTheyAre_whenThereWasNothingToLearn() {
        when(ruleLearner.learn(userId)).thenReturn(0);

        assertThat(transactionRuleService.learnRules(userId)).isZero();
        verify(categoriser, never()).categorise(any());
    }

    @Test
    public void getAllRulesForUser_returnsListOfDTOs() {
        when(transactionRuleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId))
                .thenReturn(List.of(testRule));
        when(transactionRuleMapper.toResponseDTO(eq(testRule), anyInt())).thenReturn(testResponseDTO);

        List<TransactionRuleResponseDTO> result = transactionRuleService.getAllRulesForUser(userId);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Lidl rule");
        assertThat(result.get(0).getPriority()).isEqualTo(100);
    }

    @Test
    public void getAllRulesForUser_returnsEmptyList_whenUserHasNoRules() {
        when(transactionRuleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId))
                .thenReturn(List.of());

        assertThat(transactionRuleService.getAllRulesForUser(userId)).isEmpty();
    }

    // getRuleById

    @Test
    public void getRuleById_returnsDTO_whenRuleExists() {
        when(transactionRuleRepository.findByIdAndUserId(ruleId, userId))
                .thenReturn(Optional.of(testRule));
        when(transactionRuleMapper.toResponseDTO(eq(testRule), anyInt())).thenReturn(testResponseDTO);

        TransactionRuleResponseDTO result = transactionRuleService.getRuleById(ruleId, userId);

        assertThat(result.getName()).isEqualTo("Lidl rule");
    }

    @Test
    public void getRuleById_throwsException_whenRuleNotFound() {
        when(transactionRuleRepository.findByIdAndUserId(ruleId, userId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionRuleService.getRuleById(ruleId, userId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Rule not found");
    }

    @Test
    public void getRuleById_throwsException_whenRuleBelongsToDifferentUser() {
        UUID differentUserId = UUID.randomUUID();
        when(transactionRuleRepository.findByIdAndUserId(ruleId, differentUserId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionRuleService.getRuleById(ruleId, differentUserId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Rule not found");
    }

    // previewRule

    @Test
    public void previewRule_leavesOutWhatARuleBeforeItDecides_whenOneIsChanged() {
        foodCategory.setId(categoryId);
        testRule.setId(UUID.randomUUID());
        TransactionRule changed = new TransactionRule();
        changed.setId(ruleId);
        changed.setActive(true);
        changed.setMatchField(RuleMatchField.MERCHANT);
        changed.setMatchPattern("biedronka");
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(foodCategory));
        when(transactionRuleRepository.findByIdAndUserId(ruleId, userId)).thenReturn(Optional.of(changed));
        when(transactionRuleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId))
                .thenReturn(List.of(testRule, changed));
        when(transactionRepository.findByUserId(userId)).thenReturn(List.of(paidAt("Lidl"), paidAt("Lidl i Biedronka")));

        var preview = transactionRuleService.previewRule(userId,
                new RulePreviewRequestDTO(ruleId, RuleMatchField.MERCHANT, "Biedronka", null, categoryId));

        assertThat(preview.fits()).isEqualTo(1);
        assertThat(preview.changes()).isZero();
        assertThat(preview.kept()).isEqualTo(1);
        verify(transactionRuleRepository, never()).save(any());
        verify(categoriser, never()).categorise(any());
    }

    @Test
    public void previewRule_countsEverythingThatFits_whenItsNew() {
        foodCategory.setId(categoryId);
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(foodCategory));
        when(transactionRepository.findByUserId(userId)).thenReturn(List.of(paidAt("Lidl"), paidAt("Orlen"), paidAt("LIDL")));

        var preview = transactionRuleService.previewRule(userId,
                new RulePreviewRequestDTO(null, RuleMatchField.MERCHANT, "lidl", null, categoryId));

        assertThat(preview.fits()).isEqualTo(2);
        assertThat(preview.changes()).isEqualTo(2);
        assertThat(preview.newest()).hasSize(2);
    }

    private static Transaction paidAt(String merchant) {
        Transaction transaction = new Transaction();
        transaction.setMerchantName(merchant);
        transaction.setAmount(BigDecimal.TEN);
        transaction.setDirection(TransactionDirection.OUTBOUND);
        transaction.setBookingDate(LocalDate.of(2026, 12, 1));
        return transaction;
    }

    // createRule

    @Test
    public void createRule_savesAndReturnsDTO() {
        TransactionRuleCreateDTO createDTO = new TransactionRuleCreateDTO();
        createDTO.setName("Lidl rule");
        createDTO.setMatchField(RuleMatchField.MERCHANT);
        createDTO.setMatchPattern("lidl");
        createDTO.setCategoryId(categoryId);
        createDTO.setPriority(100);

        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(foodCategory));
        when(transactionRuleMapper.toEntity(createDTO, foodCategory, userId)).thenReturn(testRule);
        when(transactionRuleRepository.save(testRule)).thenReturn(testRule);
        when(transactionRuleMapper.toResponseDTO(eq(testRule), anyInt())).thenReturn(testResponseDTO);

        TransactionRuleResponseDTO result = transactionRuleService.createRule(userId, createDTO);

        assertThat(result.getName()).isEqualTo("Lidl rule");
        verify(transactionRuleRepository, times(1)).save(testRule);
        verify(categoriser).categorise(userId);
    }

    @Test
    public void createRule_goesBeforeTheOthers_whenNoPriorityIsGiven() {
        TransactionRuleCreateDTO createDTO = new TransactionRuleCreateDTO();
        createDTO.setCategoryId(categoryId);
        TransactionRule added = new TransactionRule();
        added.setUserId(userId);
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(foodCategory));
        when(transactionRuleMapper.toEntity(createDTO, foodCategory, userId)).thenReturn(added);
        when(transactionRuleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId)).thenReturn(List.of(testRule));
        when(transactionRuleRepository.save(added)).thenReturn(added);

        transactionRuleService.createRule(userId, createDTO);

        assertThat(added.getPriority()).isEqualTo(101);
    }

    @Test
    public void createRule_throwsException_whenCategoryNotFound() {
        TransactionRuleCreateDTO createDTO = new TransactionRuleCreateDTO();
        createDTO.setCategoryId(categoryId);
        createDTO.setMatchField(RuleMatchField.MERCHANT);
        createDTO.setMatchPattern("lidl");

        when(categoryRepository.findById(categoryId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionRuleService.createRule(userId, createDTO))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Category not found");

        verify(transactionRuleRepository, never()).save(any());
    }

    @Test
    public void createRule_throwsException_whenTheCategoryIsAnotherUsers() {
        TransactionRuleCreateDTO createDTO = new TransactionRuleCreateDTO();
        createDTO.setCategoryId(categoryId);
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(categoryOfSomeoneElse()));

        assertThatThrownBy(() -> transactionRuleService.createRule(userId, createDTO))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(transactionRuleRepository, never()).save(any());
    }

    // updateRule

    @Test
    public void updateRule_appliesChangesAndReturnsDTO() {
        TransactionRuleUpdateDTO updateDTO = new TransactionRuleUpdateDTO();
        updateDTO.setName("Updated Lidl rule");
        updateDTO.setPriority(200);

        TransactionRuleResponseDTO updatedResponse = new TransactionRuleResponseDTO();
        updatedResponse.setName("Updated Lidl rule");
        updatedResponse.setPriority(200);

        when(transactionRuleRepository.findByIdAndUserId(ruleId, userId))
                .thenReturn(Optional.of(testRule));
        when(transactionRuleMapper.applyUpdate(testRule, updateDTO, null)).thenReturn(testRule);
        when(transactionRuleRepository.save(testRule)).thenReturn(testRule);
        when(transactionRuleMapper.toResponseDTO(eq(testRule), anyInt())).thenReturn(updatedResponse);

        TransactionRuleResponseDTO result = transactionRuleService.updateRule(ruleId, userId, updateDTO);

        assertThat(result.getName()).isEqualTo("Updated Lidl rule");
        verify(transactionRuleMapper, times(1)).applyUpdate(testRule, updateDTO, null);
        verify(transactionRuleRepository, times(1)).save(testRule);
        verify(categoriser).categorise(userId);
    }

    @Test
    public void updateRule_throwsException_whenRuleNotFound() {
        when(transactionRuleRepository.findByIdAndUserId(ruleId, userId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionRuleService.updateRule(ruleId, userId, new TransactionRuleUpdateDTO()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Rule not found");

        verify(transactionRuleRepository, never()).save(any());
    }

    @Test
    public void updateRule_throwsException_whenTheCategoryIsAnotherUsers() {
        TransactionRuleUpdateDTO updateDTO = new TransactionRuleUpdateDTO();
        updateDTO.setCategoryId(categoryId);
        when(transactionRuleRepository.findByIdAndUserId(ruleId, userId)).thenReturn(Optional.of(testRule));
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(categoryOfSomeoneElse()));

        assertThatThrownBy(() -> transactionRuleService.updateRule(ruleId, userId, updateDTO))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(transactionRuleRepository, never()).save(any());
    }

    private static Category categoryOfSomeoneElse() {
        Category theirs = new Category();
        theirs.setUserId(UUID.randomUUID());
        return theirs;
    }

    // deleteRule

    @Test
    public void deleteRule_softDeletes_setsActiveFalse() {
        when(transactionRuleRepository.findByIdAndUserId(ruleId, userId))
                .thenReturn(Optional.of(testRule));

        transactionRuleService.deleteRule(ruleId, userId);

        assertThat(testRule.isActive()).isFalse();
        verify(transactionRuleRepository, times(1)).save(testRule);
        // Soft delete - must never call hard delete
        verify(transactionRuleRepository, never()).delete(any());
        verify(categoriser).categorise(userId);
    }

    @Test
    public void deleteRule_throwsException_whenRuleNotFound() {
        when(transactionRuleRepository.findByIdAndUserId(ruleId, userId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionRuleService.deleteRule(ruleId, userId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Rule not found");

        verify(transactionRuleRepository, never()).save(any());
    }
}