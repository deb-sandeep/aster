package com.sandy.aster.gateway.service.status;

import com.sandy.aster.core.AsterProperties;
import com.sandy.aster.gateway.TestApps;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Path;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class JobStatusReaderTest {

    @TempDir Path home ;

    private Problem problemWith( String... files ) throws Exception {
        TestApps apps = new TestApps( home ) ;
        for( int i = 0; i < files.length; i++ ) apps.status( "a", "job" + i, files[ i ] ) ;
        return new JobStatusReader( new AsterProperties( "gateway", home, null ), new JsonMapper() )
                .findProblem( "a" ).orElse( null ) ;
    }

    private String status( String overall, long nextInSeconds ) {
        return "{\"overall\":\"" + overall + "\",\"next_scheduled\":\"" +
               Instant.now().plusSeconds( nextInSeconds ) + "\"}" ;
    }

    @Test
    void theWorstJobCounts() throws Exception {
        assertThat( problemWith() ).isNull() ;
        assertThat( problemWith( status( "ok", 60 ), "{\"overall\":\"ok\",\"next_scheduled\":null}" ) ).isNull() ;
        assertThat( problemWith( status( "ok", -200 ) ) ).isNull() ;
        assertThat( problemWith( status( "running", -9000 ) ) ).isNull() ;
        assertThat( problemWith( status( "ok", -400 ) ) ).isEqualTo( Problem.JOB_OVERDUE ) ;
        assertThat( problemWith( status( "ok", -400 ), status( "failed", 60 ) ) ).isEqualTo( Problem.JOB_FAILED ) ;
        assertThat( problemWith( "{ half a fi" ) ).isEqualTo( Problem.JOB_FAILED ) ;
    }
}
