package com.medifarma.regression;

import static org.assertj.core.api.Assertions.assertThat;

import com.medifarma.integration.FakeMediLabClient;
import com.medifarma.integration.LabValue;
import com.medifarma.safety.SafetyCheck;
import com.medifarma.safety.SafetyRequest;
import com.medifarma.safety.SafetyService;
import com.medifarma.safety.Warning;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class Far19RegressionTest {

    static final String METFORMINA = "012345016";
    static final String MARINO_PAOLO = "MRNPLA61S03C351V";
    static final long MARINO_PAOLO_ID = 9L;

    @Autowired
    SafetyService service;

    @Autowired
    FakeMediLabClient mediLab;

    @AfterEach
    void defaults() {
        mediLab.reset();
    }

    @Test
    @DisplayName("FAR-19: a MediLab creatinine of 2,50 mg/dL gives eGFR about 28 and the ALTA metformin warning")
    void creatinineInMgDlGivesEgfrAbout28AndAHighMetforminWarning() {
        // Since LAB-18 MediLab reports creatinine in mg/dL: Marino Paolo, 2,50 mg/dL (request of 3 November).
        mediLab.creatinine.put(MARINO_PAOLO,
                new LabValue(new BigDecimal("2.50"), "mg/dL", LocalDateTime.of(2026, 11, 3, 14, 5), "RL-2026-00052"));

        SafetyCheck check = service.check(new SafetyRequest(MARINO_PAOLO_ID, List.of(METFORMINA)));

        assertThat(check.creatinineUnit()).isEqualTo("mg/dL");
        assertThat(check.egfr())
                .as("eGFR from 2,50 mg/dL (male, born 1961) must be about 28, not computed as if the value were µmol/L")
                .isBetween(26, 30);
        assertThat(check.warnings()).extracting(Warning::drug, Warning::severity)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Metformina 500 mg compresse", Warning.ALTA));
    }
}
