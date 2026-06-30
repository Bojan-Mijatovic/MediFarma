package com.medifarma.safety;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class SafetyServiceTest {

    static final String METFORMINA = "012345016";
    static final String RAMIPRIL = "023456018";
    static final String ENOXAPARINA = "034567010";
    static final String IBUPROFENE = "056789014";
    static final String WARFARIN = "067890016";
    static final String PARACETAMOLO = "089012010";

    @Autowired
    SafetyService service;

    @Test
    void interactionsAreFoundInEitherOrder() {
        assertThat(service.check(new SafetyRequest(1L, List.of(WARFARIN, IBUPROFENE))).warnings())
                .extracting(Warning::type, Warning::severity).containsExactly(org.assertj.core.groups.Tuple.tuple("INTERAZIONE", Warning.ALTA));
        assertThat(service.check(new SafetyRequest(1L, List.of(IBUPROFENE, WARFARIN, RAMIPRIL))).warnings())
                .extracting(Warning::severity).containsExactly(Warning.ALTA, Warning.MEDIA);
    }
}
