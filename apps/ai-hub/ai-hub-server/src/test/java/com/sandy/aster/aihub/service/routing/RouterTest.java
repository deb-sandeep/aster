package com.sandy.aster.aihub.service.routing;

import com.sandy.aster.aihub.service.routing.Progress.Paid;
import com.sandy.aster.aihub.service.setup.Tier;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import static com.sandy.aster.aihub.service.setup.Tier.*;
import static com.sandy.aster.aihub.service.routing.FailureKind.*;
import static org.assertj.core.api.Assertions.assertThat;

class RouterTest {

    private static final Route ROUTE = new Route( List.of( "local" ), Map.of(
            "local", new Route.Node( LOCAL, 1, Map.of( "default", List.of( "free", "paid" ) ) ),
            "free", new Route.Node( Tier.FREE, 0, Map.of( "rateLimitedRPD", List.of( "paid" ), "badReply", List.of( "paid" ) ) ),
            "paid", new Route.Node( Tier.PAID, 0, Map.of( "default", List.of( "local" ) ) ) ) ) ;

    private final Map<String, FailureKind> holds = new HashMap<>() ;
    private final Map<String, Integer> tries = new HashMap<>() ;
    private String pinned, excluded, last ;
    private FailureKind lastKind ;
    private Paid paid = Paid.YES ;

    private Router router() {
        return new Router( ROUTE, new Progress( pinned, excluded, tries, last, lastKind, paid ), holds::get ) ;
    }

    private String takers() {
        TreeSet<String> names = new TreeSet<>() ;
        for( String m : ROUTE.models().keySet() ) if( router().reasonFor( m ).isPresent() ) names.add( m ) ;
        return String.join( ",", names ) ;
    }

    private void failed( String model, FailureKind kind ) {
        last = model ;
        lastKind = kind ;
        if( !kind.isHandedBack() ) tries.merge( model, 1, Integer::sum ) ;
    }

    @Test
    void startsOnItsRoot() {
        assertThat( takers() ).isEqualTo( "local" ) ;
    }

    @Test
    void theFirstFallbackThatIsntHeldStandsIn() {
        holds.put( "local", UNREACHABLE ) ;
        assertThat( takers() ).isEqualTo( "free" ) ;
        holds.put( "free", RATE_LIMITED_RPM ) ;
        assertThat( takers() ).isEqualTo( "paid" ) ;
        holds.put( "paid", BUDGET ) ;
        assertThat( takers() ).isEmpty() ;
        assertThat( router().hasFuture() ).isTrue() ;
    }

    @Test
    void retriesBeforeItFallsBack() {
        failed( "local", TIMEOUT ) ;
        assertThat( takers() ).isEqualTo( "local" ) ;
        failed( "local", TIMEOUT ) ;
        assertThat( takers() ).isEqualTo( "free" ) ;
        assertThat( router().reasonFor( "free" ) ).contains( "after local failed: timeout" ) ;
    }

    @Test
    void aRateLimitCostsNoRetry() {
        for( int i = 0 ; i < 5 ; i++ ) failed( "local", RATE_LIMITED_RPM ) ;
        assertThat( takers() ).isEqualTo( "local" ) ;
        holds.put( "local", RATE_LIMITED_RPM ) ;
        assertThat( takers() ).isEqualTo( "free" ) ;
    }

    @Test
    void endsWithoutAFallbackForTheKind() {
        failed( "free", SERVER_ERROR ) ;
        assertThat( takers() ).isEmpty() ;
        assertThat( router().hasFuture() ).isFalse() ;
    }

    @Test
    void aCutOffReplyFollowsTheListForBadOnes() {
        failed( "free", TRUNCATED ) ;
        assertThat( takers() ).isEqualTo( "paid" ) ;
    }

    @Test
    void namesWhereAJobWantsToGo() {
        assertThat( router().next() ).contains( "local" ) ;
        failed( "local", TIMEOUT ) ;
        assertThat( router().next() ).contains( "local" ) ;
        failed( "local", TIMEOUT ) ;
        // Although it is held back
        holds.put( "free", RATE_LIMITED_RPD ) ;
        assertThat( router().next() ).contains( "free" ) ;
        failed( "free", TIMEOUT ) ;
        assertThat( router().next() ).isEmpty() ;
    }

    @Test
    void circlesEnd() {
        failed( "local", OTHER ) ;
        failed( "local", OTHER ) ;
        failed( "paid", OTHER ) ;
        assertThat( router().hasFuture() ).isFalse() ;
    }

    @Test
    void whatCanWaitDoesntPay() {
        failed( "free", BAD_REPLY ) ;
        paid = Paid.NOT_YET ;
        assertThat( takers() ).isEmpty() ;
        assertThat( router().hasFuture() ).isTrue() ;
        paid = Paid.NEVER ;
        assertThat( router().hasFuture() ).isFalse() ;
        paid = Paid.YES ;
        assertThat( takers() ).isEqualTo( "paid" ) ;
    }

    @Test
    void aPinnedJobStaysWhereItIs() {
        pinned = "free" ;
        assertThat( takers() ).isEqualTo( "free" ) ;
        holds.put( "free", RATE_LIMITED_RPD ) ;
        assertThat( takers() ).isEmpty() ;
        assertThat( router().hasFuture() ).isTrue() ;
        failed( "free", BAD_REPLY ) ;
        assertThat( router().hasFuture() ).isFalse() ;
    }

    @Test
    void withoutTheOnlyModelOfItsRootItFallsBack() {
        excluded = "local" ;
        assertThat( takers() ).isEqualTo( "free" ) ;
        holds.put( "free", RATE_LIMITED_RPD ) ;
        assertThat( takers() ).isEqualTo( "paid" ) ;
        assertThat( router().hasFuture() ).isTrue() ;
    }
}
