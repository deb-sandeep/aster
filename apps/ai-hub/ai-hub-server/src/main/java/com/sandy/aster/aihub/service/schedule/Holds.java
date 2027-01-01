package com.sandy.aster.aihub.service.schedule;

import com.sandy.aster.aihub.dao.SetupDao.HoldRow;
import com.sandy.aster.aihub.service.routing.FailureKind;
import com.sandy.aster.aihub.service.setup.Tier;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What is held back, apart from limits and budgets. Guarded by the scheduler's lock. */
final class Holds {

    /** @param until Null until an operator ends it */
    record Hold( FailureKind kind, String reason, Instant until ) {}

    private final Map<String, Hold> holds = new LinkedHashMap<>() ;
    private boolean changed ;

    static String model( String model ) { return "model:" + model ; }
    static String gateway( String gateway ) { return "gateway:" + gateway ; }
    static String tier( String gateway, Tier tier ) { return "tier:" + tier + ":" + gateway ; }
    static String passthrough( String model ) { return "pass:" + model ; }

    Hold get( String target ) { return holds.get( target ) ; }

    void put( String target, Hold hold ) {
        holds.put( target, hold ) ;
        changed = true ;
    }

    void remove( String target ) { if( holds.remove( target ) != null ) changed = true ; }

    /** Ends what has run out. Unreachable gateways stay until they answer. */
    boolean expire( Instant now ) {
        boolean any = holds.entrySet().removeIf( e -> e.getValue().until() != null && e.getValue().kind() != FailureKind.UNREACHABLE
                                                      && !e.getValue().until().isAfter( now ) ) ;
        changed |= any ;
        return any ;
    }

    void load( List<HoldRow> rows ) {
        rows.forEach( r -> holds.put( r.target(), new Hold( FailureKind.valueOf( r.kind() ), r.reason(), r.until() ) ) ) ;
    }

    /** @return Null if nothing has changed since the last call */
    List<HoldRow> takeChanges() {
        if( !changed ) return null ;
        changed = false ;
        return holds.entrySet().stream().map( e -> new HoldRow( e.getKey(), e.getValue().kind().name(), e.getValue().reason(), e.getValue().until() ) ).toList() ;
    }

    Map<String, Hold> all() { return holds ; }
}
