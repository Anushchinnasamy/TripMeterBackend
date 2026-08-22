package com.tripmeter.common.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MaskerTest {

    @Test
    void masksPhoneKeepingLastFourDigits() {
        assertThat(Masker.maskPhone("9876543210")).isEqualTo("••••••3210");
    }

    @Test
    void masksLicenceKeepingFirstAndLastFour() {
        assertThat(Masker.maskLicence("DL142019SOMELIC5678")).isEqualTo("DL14 ****5678");
    }

    @Test
    void masksRegistrationKeepingFirstAndLastFour() {
        assertThat(Masker.maskRegistration("TN11AB1234")).isEqualTo("TN11 ****1234");
    }

    @Test
    void nullInputProducesNullMask() {
        assertThat(Masker.maskPhone(null)).isNull();
        assertThat(Masker.maskLicence(null)).isNull();
    }
}
