package com.trackit.socialservice.service;

import com.trackit.socialservice.client.OwnerDataClient;
import com.trackit.socialservice.client.OwnerDataClient.Paid;
import com.trackit.socialservice.dto.HouseholdAccountDTO;
import com.trackit.socialservice.dto.HouseholdCostsResponseDTO;
import com.trackit.socialservice.dto.HouseholdCostsResponseDTO.HouseholdCategoryResponseDTO;
import com.trackit.socialservice.dto.HouseholdCostsResponseDTO.HouseholdPayerResponseDTO;
import com.trackit.socialservice.dto.HouseholdMoneyResponseDTO;
import com.trackit.socialservice.dto.HouseholdMoneyResponseDTO.HouseholdHoldingResponseDTO;
import com.trackit.socialservice.dto.HouseholdMoneyResponseDTO.HouseholdAccountResponseDTO;
import com.trackit.socialservice.dto.HouseholdMoneyResponseDTO.HouseholdDayResponseDTO;
import com.trackit.socialservice.dto.HouseholdMoneyResponseDTO.HouseholdPartResponseDTO;
import com.trackit.socialservice.dto.HouseholdPaymentsResponseDTO;
import com.trackit.socialservice.dto.HouseholdPaymentsResponseDTO.HouseholdPaymentResponseDTO;
import com.trackit.socialservice.dto.HouseholdPaymentsResponseDTO.PaidBackResponseDTO;
import com.trackit.socialservice.dto.HouseholdSharingDTO;
import com.trackit.socialservice.dto.HouseholdSpendingDaysResponseDTO.HouseholdSpendingDayResponseDTO;
import com.trackit.socialservice.dto.client.AccountDTO;
import com.trackit.socialservice.dto.client.BankAccountDTO;
import com.trackit.socialservice.dto.client.BankBalancesDTO;
import com.trackit.socialservice.dto.client.BankSummaryDTO;
import com.trackit.socialservice.dto.client.CategoryDTO;
import com.trackit.socialservice.dto.client.PortfolioDTO;
import com.trackit.socialservice.dto.client.SpendingDaysDTO;
import com.trackit.socialservice.dto.client.TransactionsDTO;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.exception.UnavailableException;
import com.trackit.socialservice.model.HouseholdLevel;
import com.trackit.socialservice.model.Profile;
import com.trackit.socialservice.repository.ProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.ResourceAccessException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

//Who may see what is decided by the real database. The other services are stood in for.
@DataJpaTest
@Import({HouseholdService.class, HouseholdAccounts.class, HouseholdCategories.class, HouseholdChoices.class, PartnerService.class,
        PeopleService.class, Audience.class, HouseholdServiceTest.Now.class})
class HouseholdServiceTest {

    @TestConfiguration
    static class Now {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-03T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate FROM = LocalDate.of(2026, 12, 1);
    private static final LocalDate TO = LocalDate.of(2026, 12, 3);
    private static final UUID GROCERIES = UUID.randomUUID();
    private static final UUID MY_DOG = UUID.randomUUID();
    private static final UUID THEIR_DOG = UUID.randomUUID();

    @Autowired private HouseholdService household;
    @Autowired private PartnerService partners;
    @Autowired private ProfileRepository profiles;
    @MockitoBean private OwnerDataClient owners;

    private final UUID myIke = UUID.randomUUID();
    private final UUID myBank = UUID.randomUUID();
    private final UUID myHidden = UUID.randomUUID();
    private final UUID theirBank = UUID.randomUUID();
    private final UUID theirSavings = UUID.randomUUID();
    private UUID me;
    private UUID ola;

    @BeforeEach
    void setUp() {
        me = profile("marcin");
        ola = profile("ola");
        when(owners.accounts(me)).thenReturn(List.of(new AccountDTO(myIke, "IKE", "XTB", true, "My IKE")));
        accounts(me, bank(myBank, "Everyday", "PL11 2222"), bank(myHidden, "Secret", "PL99"));
        accounts(ola, bank(theirBank, "Home", "PL33"), bank(theirSavings, "Savings", "PL44"));
        when(owners.categories(me)).thenReturn(List.of(new CategoryDTO(GROCERIES, "Groceries", "GROCERIES", List.of()),
                new CategoryDTO(MY_DOG, "Dog", null, List.of())));
        when(owners.categories(ola)).thenReturn(List.of(new CategoryDTO(GROCERIES, "Groceries", "GROCERIES",
                List.of(new CategoryDTO(THEIR_DOG, "dog", null, null)))));
    }

    @Test
    void everything_isNotFound_withoutAPartner_andWhileAnInvitationWaits() {
        assertNothingToSee(me);
        partners.invite(me, ola, bankSharing(myBank, HouseholdLevel.PAYMENTS));

        assertNothingToSee(me);
        assertNothingToSee(ola);
        verify(owners, never()).sharedSummary(any(), any(), any(), any(), any());
    }

    @Test
    void nothingIsAskedFor_whenNothingIsShared() {
        together(null, null);

        assertThat(household.money(me, FROM, TO, "PLN").parts()).isEmpty();
        assertThat(household.payments(me, FROM, TO, null, 0).payments()).isEmpty();
        HouseholdCostsResponseDTO costs = household.costs(me, FROM, TO, "PLN");
        assertThat(costs.payers()).extracting(HouseholdPayerResponseDTO::owner,
                HouseholdPayerResponseDTO::sharing).containsExactly(tuple("ME", false), tuple("PARTNER", false));
        verify(owners, never()).sharedBalances(any(), any(), any(), any(), any());
        verify(owners, never()).sharedPortfolio(any(), any(), any(), any(), any());
        verify(owners, never()).sharedSummary(any(), any(), any(), any(), any());
    }

    @Test
    void costs_addUpBothPeople_byWhoPaidAndByCategory_onlyFromAccountsSharedWithPayments() {
        together(bankSharing(myBank, HouseholdLevel.PAYMENTS), new HouseholdSharingDTO(true, List.of(
                new HouseholdAccountDTO(theirBank, HouseholdLevel.PAYMENTS),
                new HouseholdAccountDTO(theirSavings, HouseholdLevel.BALANCE))));
        spent(me, myBank, flow("SPENDING", "300", GROCERIES, 3), flow("SPENDING", "50", MY_DOG, 1),
                flow("TRANSFER", "999", null, 1), flow("INCOME", "9000", null, 1));
        spent(ola, theirBank, flow("SPENDING", "100", GROCERIES, 1), flow("SPENDING", "70", THEIR_DOG, 2),
                flow("SPENDING", "5", null, 1));

        HouseholdCostsResponseDTO mine = household.costs(me, FROM, TO, null);

        assertThat(mine.payers()).extracting(HouseholdPayerResponseDTO::owner,
                HouseholdPayerResponseDTO::spent).containsExactly(tuple("ME", "350.00"), tuple("PARTNER", "175.00"));
        assertThat(mine.categories()).extracting(HouseholdCategoryResponseDTO::key,
                        HouseholdCategoryResponseDTO::name, HouseholdCategoryResponseDTO::amount,
                        HouseholdCategoryResponseDTO::count)
                .containsExactly(tuple("GROCERIES", null, "400.00", 4), tuple("own:dog", "Dog", "120.00", 3),
                        tuple("none", null, "5.00", 1));
        //The other person sees the same, the other way round
        assertThat(household.costs(ola, FROM, TO, null).payers()).extracting(HouseholdPayerResponseDTO::spent)
                .containsExactly("175.00", "350.00");
    }

    @Test
    void payments_areBothPeoples_theNewestFirst_withoutTheBanksOwnText() {
        together(bankSharing(myBank, HouseholdLevel.PAYMENTS), bankSharing(theirBank, HouseholdLevel.PAYMENTS));
        when(owners.sharedPayments(eq(me), eq(List.of(myBank)), eq(FROM), eq(TO), eq(Paid.ALL), anyInt())).thenReturn(
                new TransactionsDTO(List.of(payment(2, "Lidl"), payment(1, "Orlen")), 2));
        when(owners.sharedPayments(eq(ola), eq(List.of(theirBank)), eq(FROM), eq(TO), eq(Paid.ALL), anyInt()))
                .thenReturn(new TransactionsDTO(List.of(payment(3, "Rossmann"), payment(1, null)), 30));

        HouseholdPaymentsResponseDTO found = household.payments(me, FROM, TO, null, 0);

        assertThat(found.total()).isEqualTo(32);
        assertThat(found.payments()).extracting(HouseholdPaymentResponseDTO::date,
                        HouseholdPaymentResponseDTO::paidBy, HouseholdPaymentResponseDTO::mine)
                .contains(tuple("2026-12-02", "ME", true), tuple("2026-12-01", "PARTNER", false))
                .startsWith(tuple("2026-12-03", "PARTNER", false));
    }

    @Test
    void payments_showMoneyBackBelowZero_andWhatOthersPaidBackOfAnExpense() {
        together(bankSharing(myBank, HouseholdLevel.PAYMENTS), bankSharing(theirBank, HouseholdLevel.PAYMENTS));
        when(owners.sharedPayments(eq(ola), any(), any(), any(), any(), anyInt()))
                .thenReturn(new TransactionsDTO(List.of(), 0));
        TransactionsDTO.Transaction friend = new TransactionsDTO.Transaction(UUID.randomUUID(), new BigDecimal("40"), "PLN",
                LocalDate.of(2026, 12, 3), "Jan", null, null, null, "FAMILY_FRIENDS", "INBOUND", null);
        TransactionsDTO.Transaction house = new TransactionsDTO.Transaction(UUID.randomUUID(), new BigDecimal("4000"),
                "EUR", LocalDate.of(2026, 12, 2), "Booking", null, null, null, "TRAVEL", "OUTBOUND",
                List.of(new TransactionsDTO.PaidBack("PLN", new BigDecimal("1750"))));
        when(owners.sharedPayments(eq(me), any(), any(), any(), any(), anyInt()))
                .thenReturn(new TransactionsDTO(List.of(friend, house), 2));

        assertThat(household.payments(me, FROM, TO, null, 0).payments())
                .extracting(HouseholdPaymentResponseDTO::amount, HouseholdPaymentResponseDTO::paidBack)
                .containsExactly(tuple("-40.00", List.of()),
                        tuple("4000.00", List.of(new PaidBackResponseDTO("PLN", "1750.00"))));
    }

    @Test
    void payments_ofACategoryPeopleNamedThemselves_areFoundByItsNameForEach() {
        together(bankSharing(myBank, HouseholdLevel.PAYMENTS), bankSharing(theirBank, HouseholdLevel.PAYMENTS));
        when(owners.sharedPayments(any(), any(), any(), any(), any(), anyInt()))
                .thenReturn(new TransactionsDTO(List.of(), 0));

        household.payments(me, FROM, TO, "own:dog", 0);

        verify(owners).sharedPayments(me, List.of(myBank), FROM, TO, new Paid(MY_DOG, false), 20);
        verify(owners).sharedPayments(ola, List.of(theirBank), FROM, TO, new Paid(THEIR_DOG, false), 20);
    }

    @Test
    void money_hasBothPeoplesSharedAccounts_andTheirWorthEachDay() {
        together(new HouseholdSharingDTO(false, List.of(new HouseholdAccountDTO(myIke, HouseholdLevel.HOLDINGS))),
                bankSharing(theirSavings, HouseholdLevel.BALANCE));
        when(owners.sharedPortfolio(me, List.of(myIke), null, TO, "PLN")).thenReturn(new PortfolioDTO(
                performance("1100", "100"),
                List.of(day(2, "1000", "1000"), day(3, "1100", "1000")),
                List.of(new PortfolioDTO.Account(myIke, performance("1100", "100"), List.of(new PortfolioDTO.Holding(
                        "i1", "Apple", "AAPL", performance("1000", "100"))), new BigDecimal("100")))));
        balances(ola, theirSavings, "500");

        HouseholdMoneyResponseDTO money = household.money(me, null, null, "PLN");

        assertThat(money.from()).isEqualTo("2026-12-02");
        assertThat(money.parts()).extracting(HouseholdPartResponseDTO::owner).containsExactly("ME", "PARTNER");
        HouseholdAccountResponseDTO ike = money.parts().get(0).accounts().getFirst();
        assertThat(ike.name()).isEqualTo("My IKE");
        assertThat(ike.earned()).isEqualTo("100.00");
        assertThat(ike.holdings()).extracting(HouseholdHoldingResponseDTO::value).containsExactly("1000.00");
        assertThat(money.parts().get(0).days().getLast())
                .isEqualTo(new HouseholdDayResponseDTO("2026-12-03", "1100.00", "1000.00", "0.00"));
        HouseholdAccountResponseDTO savings = money.parts().get(1).accounts().getFirst();
        assertThat(savings.bank()).isTrue();
        assertThat(savings.value()).isEqualTo("500.00");
        assertThat(money.parts().get(1).days().getLast().banks()).isEqualTo("500.00");
    }

    @Test
    void aBankAccountBothPeopleHave_isCountedOnce_asJoint() {
        accounts(ola, bank(theirBank, "Our account", "112222"));
        together(bankSharing(myBank, HouseholdLevel.PAYMENTS), bankSharing(theirBank, HouseholdLevel.PAYMENTS));
        spent(me, myBank, flow("SPENDING", "300", GROCERIES, 3));
        balances(me, myBank, "500");

        assertThat(household.costs(me, FROM, TO, "PLN").payers()).extracting(HouseholdPayerResponseDTO::owner,
                        HouseholdPayerResponseDTO::spent)
                .containsExactly(tuple("ME", "0.00"), tuple("PARTNER", "0.00"), tuple("JOINT", "300.00"));
        assertThat(household.money(me, FROM, TO, "PLN").parts()).singleElement()
                .satisfies(part -> assertThat(part.owner()).isEqualTo("JOINT"))
                .satisfies(part -> assertThat(part.accounts()).hasSize(1));
        verify(owners, never()).sharedSummary(eq(ola), any(), any(), any(), any());
    }

    @Test
    void aBankAccountBothPeopleHave_isntCalledJoint_whenOnlyOneSharesIt() {
        accounts(ola, bank(theirBank, "Our account", "112222"));
        together(bankSharing(myBank, HouseholdLevel.PAYMENTS), null);
        spent(me, myBank, flow("SPENDING", "300", GROCERIES, 3));

        assertThat(household.costs(me, FROM, TO, "PLN").payers()).extracting(HouseholdPayerResponseDTO::owner)
                .containsExactly("ME", "PARTNER");
    }

    @Test
    void anAccount_isNoLongerSeen_onceClosedTakenBackOrTheHouseholdEnds() {
        together(null, bankSharing(theirBank, HouseholdLevel.PAYMENTS));
        spent(ola, theirBank, flow("SPENDING", "100", GROCERIES, 1));
        assertThat(household.costs(me, FROM, TO, "PLN").categories()).hasSize(1);

        accounts(ola, new BankAccountDTO(theirBank, "Home", "Erste", "PL33", null, false));
        assertThat(household.costs(me, FROM, TO, "PLN").categories()).isEmpty();
        accounts(ola, bank(theirBank, "Home", "PL33"));
        assertThat(household.costs(me, FROM, TO, "PLN").categories()).hasSize(1);

        partners.share(ola, me, bankSharing(theirBank, HouseholdLevel.BALANCE));
        assertThat(household.costs(me, FROM, TO, "PLN").categories()).isEmpty();

        partners.end(ola);
        assertNothingToSee(me);
    }

    @Test
    void nothingIsShown_whenAServiceCantAnswer() {
        together(bankSharing(myBank, HouseholdLevel.PAYMENTS), bankSharing(theirBank, HouseholdLevel.PAYMENTS));
        spent(me, myBank, flow("SPENDING", "300", GROCERIES, 3));
        when(owners.sharedSummary(eq(ola), any(), any(), any(), any())).thenThrow(new ResourceAccessException("down"));

        assertThatThrownBy(() -> household.costs(me, FROM, TO, "PLN")).isInstanceOf(UnavailableException.class)
                .hasMessage("What you share can't be read right now. Try again in a moment.");
    }

    @Test
    void anUnknownAmount_makesTheTotalUnknown() {
        together(null, bankSharing(theirBank, HouseholdLevel.PAYMENTS));
        spent(ola, theirBank, flow("SPENDING", "100", GROCERIES, 1), flow("SPENDING", null, GROCERIES, 1));

        assertThat(household.costs(me, FROM, TO, "PLN").payers().get(1).spent()).isNull();
        assertThat(household.costs(me, FROM, TO, "PLN").categories().getFirst().amount()).isNull();
    }

    @Test
    void costsByDay_addUpBothPeople_onlyFromAccountsSharedWithPayments() {
        together(bankSharing(myBank, HouseholdLevel.PAYMENTS), bankSharing(theirBank, HouseholdLevel.PAYMENTS));
        when(owners.sharedDays(me, List.of(myBank), FROM, TO, "PLN")).thenReturn(new SpendingDaysDTO(List.of(
                new SpendingDaysDTO.Day(FROM, new BigDecimal("10")), new SpendingDaysDTO.Day(TO, new BigDecimal("30")))));
        when(owners.sharedDays(ola, List.of(theirBank), FROM, TO, "PLN")).thenReturn(new SpendingDaysDTO(List.of(
                new SpendingDaysDTO.Day(FROM, new BigDecimal("5.50")), new SpendingDaysDTO.Day(TO, null))));

        assertThat(household.costsByDay(me, FROM, TO, null).days())
                .extracting(HouseholdSpendingDayResponseDTO::date, HouseholdSpendingDayResponseDTO::spent)
                .containsExactly(tuple("2026-12-01", "15.50"), tuple("2026-12-03", null));
    }

    @Test
    void costsByDay_areEmpty_whenNobodySharesPayments() {
        together(bankSharing(myBank, HouseholdLevel.BALANCE), null);

        assertThat(household.costsByDay(me, FROM, TO, "PLN").days()).isEmpty();
        verify(owners, never()).sharedDays(any(), any(), any(), any(), any());
    }

    private void assertNothingToSee(UUID userId) {
        assertThatThrownBy(() -> household.money(userId, FROM, TO, "PLN"))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> household.costs(userId, FROM, TO, "PLN"))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> household.costsByDay(userId, FROM, TO, "PLN"))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> household.payments(userId, FROM, TO, null, 0))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private void together(HouseholdSharingDTO mine, HouseholdSharingDTO theirs) {
        partners.invite(me, ola, mine);
        partners.accept(ola, me, theirs);
    }

    private static HouseholdSharingDTO bankSharing(UUID accountId, HouseholdLevel level) {
        return new HouseholdSharingDTO(false, List.of(new HouseholdAccountDTO(accountId, level)));
    }

    private void accounts(UUID userId, BankAccountDTO... accounts) {
        when(owners.bankAccounts(userId)).thenReturn(List.of(accounts));
    }

    private static BankAccountDTO bank(UUID id, String name, String iban) {
        return new BankAccountDTO(id, name, "Erste", iban, "CURRENT", true);
    }

    private void spent(UUID userId, UUID accountId, BankSummaryDTO.Flow... flows) {
        when(owners.sharedSummary(userId, List.of(accountId), FROM, TO, "PLN"))
                .thenReturn(new BankSummaryDTO(List.of(), List.of(flows)));
    }

    private static BankSummaryDTO.Flow flow(String kind, String amount, UUID categoryId, int count) {
        return new BankSummaryDTO.Flow(kind, "OUTBOUND", amount == null ? null : new BigDecimal(amount), categoryId,
                count);
    }

    private void balances(UUID userId, UUID accountId, String balance) {
        when(owners.sharedBalances(eq(userId), eq(List.of(accountId)), any(), any(), eq("PLN"))).thenReturn(
                new BankBalancesDTO(List.of(new BankBalancesDTO.Day(TO, new BigDecimal(balance))),
                        List.of(new BankBalancesDTO.Account(accountId, new BigDecimal(balance), true))));
    }

    private static TransactionsDTO.Transaction payment(int day, String payee) {
        return new TransactionsDTO.Transaction(UUID.randomUUID(), new BigDecimal("10.00"), "PLN",
                LocalDate.of(2026, 12, day), payee, null, GROCERIES, "Groceries", "GROCERIES",
                "OUTBOUND", List.of());
    }

    private static PortfolioDTO.PerformanceDTO performance(String value, String earned) {
        return new PortfolioDTO.PerformanceDTO(new BigDecimal(value), BigDecimal.ZERO, new BigDecimal(earned), "10.00",
                "10.00", "10.00", "10.00", 2L);
    }

    private static PortfolioDTO.Day day(int day, String value, String withoutEarnings) {
        return new PortfolioDTO.Day(LocalDate.of(2026, 12, day), new BigDecimal(value),
                new BigDecimal(withoutEarnings));
    }

    private UUID profile(String handle) {
        Profile profile = new Profile();
        profile.setUserId(UUID.randomUUID());
        profile.setHandle(handle);
        profile.setDisplayName(handle);
        return profiles.saveAndFlush(profile).getUserId();
    }
}
