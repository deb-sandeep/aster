package com.sandy.aster.homebackup.service.database;

import com.sandy.aster.homebackup.service.database.DatabaseProperties.Server;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RestoreTestTest {

    private static DatabaseProperties props( String prefix ) {
        Path file = Path.of( "x" ) ;
        return new DatabaseProperties( Map.of( "a", new Server( file, List.of( "shop", "user" ) ) ), file, file, "h",
                                       new DatabaseProperties.RestoreTest( file, prefix ) ) ;
    }

    @Test
    void sendsTheDumpToTheTestSchema() {
        var filter = new RestoreTest( props( "aster_try_" ), null, null, null, null ).forTestSchema() ;
        assertThat( filter.apply( "CREATE DATABASE /*!32312 IF NOT EXISTS*/ `shop`;" ) ).isNull() ;
        assertThat( filter.apply( "USE `shop`;" ) ).isNull() ;
        assertThat( filter.apply( "  FOREIGN KEY (`u`) REFERENCES `user`.`user` (`id`)" ) )
                .isEqualTo( "  FOREIGN KEY (`u`) REFERENCES `aster_try_user`.`user` (`id`)" ) ;
        assertThat( filter.apply( "/*!50013 DEFINER=`joe`@`%` SQL SECURITY DEFINER */" ) )
                .isEqualTo( "/*!50013  SQL SECURITY DEFINER */" ) ;
        String data = "INSERT INTO `t` VALUES ('USE `user`.`x`')" ;
        assertThat( filter.apply( data ) ).isEqualTo( data ) ;
    }

    @Test
    void onlyLostDataFails() throws Exception {
        assertThat( RestoreTest.compare( Map.of( "a", 5L, "b", 0L ), Map.of( "a", 5L, "b", 0L ) ) )
                .isEqualTo( "2 tables, 5 rows, all as at the source" ) ;
        assertThat( RestoreTest.compare( Map.of( "a", 5L ), Map.of( "a", 4L ) ) ).contains( "a 5/4" ) ;
        assertThat( RestoreTest.compare( Map.of(), Map.of( "a", 4L ) ) ).contains( "nothing to compare" ) ;
        assertThatThrownBy( () -> RestoreTest.compare( Map.of( "a", 5L, "b", 1L ), Map.of( "a", 0L ) ) )
                .hasMessage( "Missing or empty: a, b" ) ;
        assertThatThrownBy( () -> RestoreTest.compare( Map.of(), Map.of() ) ).hasMessage( "Nothing was restored" ) ;
    }

    @Test
    void refusesAPrefixThatCouldDropRealSchemas() {
        for( String prefix : List.of( "", "aster_", "shop_", "aster_x", "aster_`x_" ) ) {
            assertThatThrownBy( () -> props( prefix ) ).hasMessageContaining( "schema-prefix" ) ;
        }
    }
}
