package com.sandy.aster.sample.service.reach;

import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.ServerSocket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReachJobTest {

    @Test
    void tellsWhetherTheTargetAnswers() throws Exception {
        String target ;
        try( ServerSocket server = new ServerSocket( 0, 1, InetAddress.getLoopbackAddress() ) ) {
            target = "127.0.0.1:" + server.getLocalPort() ;
            assertThat( new ReachJob( target ).executeJob( null, null ) ).startsWith( "Reached " + target ) ;
        }
        assertThatThrownBy( () -> new ReachJob( target ).executeJob( null, null ) )
                .isInstanceOf( java.io.IOException.class ) ;
        assertThatThrownBy( () -> new ReachJob( "" ).executeJob( null, null ) )
                .hasMessageContaining( "sample.reach-target" ) ;
    }
}
