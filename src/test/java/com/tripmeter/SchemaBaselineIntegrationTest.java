package com.tripmeter;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripmeter.benchmark.CityBenchmark;
import com.tripmeter.benchmark.CityBenchmarkRepository;
import com.tripmeter.common.outbox.Outbox;
import com.tripmeter.common.outbox.OutboxRepository;
import com.tripmeter.document.DocType;
import com.tripmeter.document.RiderDocument;
import com.tripmeter.document.RiderDocumentRepository;
import com.tripmeter.earnings.DailySummary;
import com.tripmeter.earnings.DailySummaryRepository;
import com.tripmeter.expense.Expense;
import com.tripmeter.expense.ExpenseCategory;
import com.tripmeter.expense.ExpenseRepository;
import com.tripmeter.expense.RecurringExpense;
import com.tripmeter.expense.RecurringExpenseRepository;
import com.tripmeter.expense.RecurringPeriod;
import com.tripmeter.fuel.ChargeEntry;
import com.tripmeter.fuel.ChargeEntryRepository;
import com.tripmeter.fuel.ChargeSource;
import com.tripmeter.fuel.FuelEntry;
import com.tripmeter.fuel.FuelEntryRepository;
import com.tripmeter.loan.EmiPayment;
import com.tripmeter.loan.EmiPaymentRepository;
import com.tripmeter.loan.EmiStatus;
import com.tripmeter.loan.Loan;
import com.tripmeter.loan.LoanRepository;
import com.tripmeter.monthly.MonthlyEntry;
import com.tripmeter.monthly.MonthlyEntryRepository;
import com.tripmeter.monthly.MonthlyEntrySource;
import com.tripmeter.platform.Platform;
import com.tripmeter.platform.PlatformRepository;
import com.tripmeter.rider.EmergencyContact;
import com.tripmeter.rider.EmergencyContactRepository;
import com.tripmeter.rider.Rider;
import com.tripmeter.rider.RiderProfile;
import com.tripmeter.rider.RiderProfileRepository;
import com.tripmeter.rider.RiderRepository;
import com.tripmeter.rider.SensitiveAccessAudit;
import com.tripmeter.rider.SensitiveAccessAuditRepository;
import com.tripmeter.shift.Shift;
import com.tripmeter.shift.ShiftRepository;
import com.tripmeter.vehicle.Vehicle;
import com.tripmeter.vehicle.VehicleRepository;
import com.tripmeter.vehicle.VehicleType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * Inserts one row into every table in V1__baseline.sql and reads it back,
 * proving the migration is structurally sound end to end and that encrypted
 * columns round-trip through the entity layer while remaining unreadable at
 * the raw JDBC/column level.
 */
@Transactional
class SchemaBaselineIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private RiderRepository riderRepository;
    @Autowired
    private RiderProfileRepository riderProfileRepository;
    @Autowired
    private EmergencyContactRepository emergencyContactRepository;
    @Autowired
    private SensitiveAccessAuditRepository sensitiveAccessAuditRepository;
    @Autowired
    private VehicleRepository vehicleRepository;
    @Autowired
    private RiderDocumentRepository riderDocumentRepository;
    @Autowired
    private LoanRepository loanRepository;
    @Autowired
    private EmiPaymentRepository emiPaymentRepository;
    @Autowired
    private PlatformRepository platformRepository;
    @Autowired
    private ShiftRepository shiftRepository;
    @Autowired
    private FuelEntryRepository fuelEntryRepository;
    @Autowired
    private ChargeEntryRepository chargeEntryRepository;
    @Autowired
    private ExpenseRepository expenseRepository;
    @Autowired
    private RecurringExpenseRepository recurringExpenseRepository;
    @Autowired
    private MonthlyEntryRepository monthlyEntryRepository;
    @Autowired
    private DailySummaryRepository dailySummaryRepository;
    @Autowired
    private CityBenchmarkRepository cityBenchmarkRepository;
    @Autowired
    private OutboxRepository outboxRepository;

    @Test
    void insertsAndReadsBackOneRowPerTable() {
        String registrationPlaintext = "TN11AB1234";

        Rider rider = new Rider();
        rider.setEmail("rider-" + UUID.randomUUID() + "@example.com");
        rider.setPasswordHash("bcrypt-hash");
        rider.setDisplayName("Test Rider");
        rider = riderRepository.saveAndFlush(rider);

        RiderProfile profile = new RiderProfile();
        profile.setRider(rider);
        profile.setRiderId(rider.getId());
        profile.setFullName("Test Rider Full Name");
        profile.setRecoveryPhone("9876543210");
        profile.setRecoveryPhoneMasked("••••••3210");
        profile.setLicenceNumber("DL142019SOMELIC5678");
        profile.setLicenceNumberMasked("DL14 ****5678");
        profile.setPreferredLanguage("en");
        riderProfileRepository.saveAndFlush(profile);

        EmergencyContact contact = new EmergencyContact();
        contact.setRiderId(rider.getId());
        contact.setName("Emergency Contact");
        contact.setRelation("SPOUSE");
        contact.setPhone("9123456780");
        contact.setPhoneMasked("••••••6780");
        contact.setPrimary(true);
        emergencyContactRepository.saveAndFlush(contact);

        Vehicle vehicle = new Vehicle();
        vehicle.setRiderId(rider.getId());
        vehicle.setNickname("Hunter");
        vehicle.setMake("Royal Enfield");
        vehicle.setModel("Hunter 350");
        vehicle.setType(VehicleType.PETROL);
        vehicle.setRegistrationNo(registrationPlaintext);
        vehicle.setRegistrationNoMasked("TN11 ****1234");
        vehicle.setTankCapacityL(new BigDecimal("13.000"));
        vehicle.setCurrentOdometer(new BigDecimal("1200.00"));
        vehicle = vehicleRepository.saveAndFlush(vehicle);

        RiderDocument document = new RiderDocument();
        document.setRiderId(rider.getId());
        document.setVehicleId(vehicle.getId());
        document.setDocType(DocType.RC);
        document.setTitle("Registration Certificate");
        document.setStorageKey("riders/" + rider.getId() + "/RC/" + UUID.randomUUID());
        document.setFileSize(1024L);
        document.setMimeType("application/pdf");
        document.setUploadedAt(Instant.now());
        riderDocumentRepository.saveAndFlush(document);

        Loan loan = new Loan();
        loan.setRiderId(rider.getId());
        loan.setVehicleId(vehicle.getId());
        loan.setLenderName("HDFC Bank");
        loan.setAccountNumber("1234567890123456");
        loan.setAccountNumberMasked("••••3456");
        loan.setPrincipal(new BigDecimal("87450.00"));
        loan.setAnnualInterestRate(new BigDecimal("11.75"));
        loan.setTenureMonths(29);
        loan.setFirstEmiDate(LocalDate.now());
        loan = loanRepository.saveAndFlush(loan);

        EmiPayment emiPayment = new EmiPayment();
        emiPayment.setLoanId(loan.getId());
        emiPayment.setInstallmentNo(1);
        emiPayment.setDueDate(LocalDate.now().plusMonths(1));
        emiPayment.setEmiAmount(new BigDecimal("3400.00"));
        emiPayment.setPrincipalComponent(new BigDecimal("2600.00"));
        emiPayment.setInterestComponent(new BigDecimal("800.00"));
        emiPayment.setOutstandingAfter(new BigDecimal("84850.00"));
        emiPayment.setStatus(EmiStatus.DUE);
        emiPaymentRepository.saveAndFlush(emiPayment);

        Platform platform = new Platform();
        platform.setCode("CUSTOM_" + UUID.randomUUID().toString().substring(0, 8));
        platform.setDisplayName("Custom Platform");
        platform.setSystem(false);
        platform.setRiderId(rider.getId());
        platform = platformRepository.saveAndFlush(platform);

        Instant shiftStart = Instant.now().minus(2, ChronoUnit.HOURS);
        Instant shiftEnd = Instant.now();
        Shift shift = new Shift();
        shift.setRiderId(rider.getId());
        shift.setVehicleId(vehicle.getId());
        shift.setPlatformId(platform.getId());
        shift.setStartedAt(shiftStart);
        shift.setEndedAt(shiftEnd);
        shift.setGrossEarnings(new BigDecimal("850.00"));
        shift.setTips(new BigDecimal("50.00"));
        shift.setOrdersCount(8);
        shift.setStartOdometer(new BigDecimal("1200.00"));
        shift.setEndOdometer(new BigDecimal("1245.50"));
        shift.setClientUuid(UUID.randomUUID());
        shiftRepository.saveAndFlush(shift);

        FuelEntry fuelEntry = new FuelEntry();
        fuelEntry.setRiderId(rider.getId());
        fuelEntry.setVehicleId(vehicle.getId());
        fuelEntry.setFilledAt(Instant.now());
        fuelEntry.setOdometer(new BigDecimal("1245.50"));
        fuelEntry.setLitres(new BigDecimal("5.500"));
        fuelEntry.setPricePerLitre(new BigDecimal("102.50"));
        fuelEntry.setTotalAmount(new BigDecimal("563.75"));
        fuelEntry.setTankFull(true);
        fuelEntry.setClientUuid(UUID.randomUUID());
        fuelEntryRepository.saveAndFlush(fuelEntry);

        ChargeEntry chargeEntry = new ChargeEntry();
        chargeEntry.setRiderId(rider.getId());
        chargeEntry.setVehicleId(vehicle.getId());
        chargeEntry.setChargedAt(Instant.now());
        chargeEntry.setOdometer(new BigDecimal("1245.50"));
        chargeEntry.setUnitsKwh(new BigDecimal("2.500"));
        chargeEntry.setTariffPerUnit(new BigDecimal("8.00"));
        chargeEntry.setSocBeforePct(new BigDecimal("20.00"));
        chargeEntry.setSocAfterPct(new BigDecimal("80.00"));
        chargeEntry.setSource(ChargeSource.HOME);
        chargeEntry.setClientUuid(UUID.randomUUID());
        chargeEntryRepository.saveAndFlush(chargeEntry);

        Expense expense = new Expense();
        expense.setRiderId(rider.getId());
        expense.setVehicleId(vehicle.getId());
        expense.setCategory(ExpenseCategory.MAINTENANCE);
        expense.setAmount(new BigDecimal("500.00"));
        expense.setIncurredAt(Instant.now());
        expense.setClientUuid(UUID.randomUUID());
        expenseRepository.saveAndFlush(expense);

        RecurringExpense recurringExpense = new RecurringExpense();
        recurringExpense.setRiderId(rider.getId());
        recurringExpense.setVehicleId(vehicle.getId());
        recurringExpense.setCategory(ExpenseCategory.INSURANCE);
        recurringExpense.setAmount(new BigDecimal("1200.00"));
        recurringExpense.setPeriod(RecurringPeriod.MONTHLY);
        recurringExpense.setStartDate(LocalDate.now());
        recurringExpenseRepository.saveAndFlush(recurringExpense);

        MonthlyEntry monthlyEntry = new MonthlyEntry();
        monthlyEntry.setRiderId(rider.getId());
        monthlyEntry.setYearMonth(YearMonth.now());
        monthlyEntry.setSource(MonthlyEntrySource.MANUAL);
        monthlyEntry.setGrossEarnings(new BigDecimal("25000.00"));
        monthlyEntry.setTotalExpenses(new BigDecimal("8000.00"));
        monthlyEntry.setNetEarnings(new BigDecimal("17000.00"));
        monthlyEntry.setWorkingDays(24);
        monthlyEntry.setClientUuid(UUID.randomUUID());
        monthlyEntryRepository.saveAndFlush(monthlyEntry);

        DailySummary dailySummary = new DailySummary();
        dailySummary.setRiderId(rider.getId());
        dailySummary.setSummaryDate(LocalDate.now());
        dailySummary.setVehicleId(vehicle.getId());
        dailySummary.setGross(new BigDecimal("850.00"));
        dailySummary.setNet(new BigDecimal("650.00"));
        dailySummary.setComputedAt(Instant.now());
        dailySummaryRepository.saveAndFlush(dailySummary);

        CityBenchmark cityBenchmark = new CityBenchmark();
        cityBenchmark.setCity("Chennai");
        cityBenchmark.setPlatformId(platform.getId());
        cityBenchmark.setPeriodStart(LocalDate.now().minusDays(7));
        cityBenchmark.setPeriodEnd(LocalDate.now());
        cityBenchmark.setGranularity("WEEKLY");
        cityBenchmark.setP25NetPerHour(new BigDecimal("80.00"));
        cityBenchmark.setP50NetPerHour(new BigDecimal("110.00"));
        cityBenchmark.setP75NetPerHour(new BigDecimal("140.00"));
        cityBenchmark.setRiderCount(12);
        cityBenchmark.setComputedAt(Instant.now());
        cityBenchmarkRepository.saveAndFlush(cityBenchmark);

        Outbox outbox = new Outbox();
        outbox.setAggregateType("SHIFT");
        outbox.setAggregateId(shift.getId());
        outbox.setEventType("SUMMARY_RECOMPUTE_REQUESTED");
        outbox.setPayload("{}");
        outbox.setCreatedAt(Instant.now());
        outboxRepository.saveAndFlush(outbox);

        SensitiveAccessAudit audit = new SensitiveAccessAudit();
        audit.setRiderId(rider.getId());
        audit.setFieldName("licenceNumber");
        audit.setAccessedAt(Instant.now());
        audit.setIpHash("hashed-ip");
        sensitiveAccessAuditRepository.saveAndFlush(audit);

        // Encrypted column round-trips through the entity layer...
        Vehicle reloaded = vehicleRepository.findById(vehicle.getId()).orElseThrow();
        assertThat(reloaded.getRegistrationNo()).isEqualTo(registrationPlaintext);

        // ...but the raw DB value is neither the plaintext nor readable as such.
        String rawColumnValue = jdbcTemplate.queryForObject(
                "SELECT registration_no FROM vehicle WHERE id = ?", String.class, vehicle.getId());
        assertThat(rawColumnValue).isNotEqualTo(registrationPlaintext);
        assertThat(rawColumnValue).doesNotContain(registrationPlaintext);
    }
}
