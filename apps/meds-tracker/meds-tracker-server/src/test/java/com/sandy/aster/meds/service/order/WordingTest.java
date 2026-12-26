package com.sandy.aster.meds.service.order;

import com.sandy.aster.meds.dao.medicine.Form;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class WordingTest {

    @ParameterizedTest
    @CsvSource( delimiter = '|', value = {
            "34.50 | 15.00 | TABLET  | 2 strips, 4.5 loose",
            "20    | 15    | TABLET  | 1 strip, 5 loose",
            "30.00 | 10.00 | CAPSULE | 3 strips",
            "5     | 15    | TABLET  | 5 loose",
            "0     | 15    | TABLET  | 0 strips",
            "280   | 200   | SYRUP   | 1 bottle, 80 ml loose",
            "121   | 120   | SPRAY   | 1 unit, 1 puff loose" } )
    void stockIsInPacksAndLoose( BigDecimal amount, BigDecimal size, Form form, String text ) {
        assertThat( Wording.stock( amount, form.getUsualPack(), size, form ) ).isEqualTo( text ) ;
    }
}
