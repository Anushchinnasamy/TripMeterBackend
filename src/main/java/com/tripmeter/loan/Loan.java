package com.tripmeter.loan;

import com.tripmeter.common.BaseEntity;
import com.tripmeter.common.crypto.EncryptedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "loan")
public class Loan extends BaseEntity {

    @Column(name = "rider_id", nullable = false)
    private UUID riderId;

    @Column(name = "vehicle_id")
    private UUID vehicleId;

    @Column(name = "lender_name", nullable = false, length = 120)
    private String lenderName;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "account_number", nullable = false)
    private String accountNumber;

    @Column(name = "account_number_masked", nullable = false, length = 32)
    private String accountNumberMasked;

    @Column(name = "principal", nullable = false, precision = 12, scale = 2)
    private BigDecimal principal;

    @Column(name = "annual_interest_rate", nullable = false, precision = 6, scale = 2)
    private BigDecimal annualInterestRate;

    @Column(name = "tenure_months", nullable = false)
    private int tenureMonths;

    @Column(name = "first_emi_date", nullable = false)
    private LocalDate firstEmiDate;

    @Column(name = "emi_amount", precision = 12, scale = 2)
    private BigDecimal emiAmount;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "closed_at")
    private Instant closedAt;
}
