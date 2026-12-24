package com.sandy.aster.core.db.internal;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CoreMigrationTest {

    @Test
    void onlyAsterSchemasAreAccepted() {
        assertThatCode( () -> CoreMigration.checkSchema( "aster_x" ) ).doesNotThrowAnyException() ;
        assertThatThrownBy( () -> CoreMigration.checkSchema( "other" ) ).hasMessageContaining( "other" ) ;
        assertThatThrownBy( () -> CoreMigration.checkSchema( null ) ).isInstanceOf( IllegalStateException.class ) ;
    }
}
