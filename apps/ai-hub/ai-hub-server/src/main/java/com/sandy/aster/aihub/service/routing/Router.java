package com.sandy.aster.aihub.service.routing;

import com.sandy.aster.aihub.service.routing.Progress.Paid;
import com.sandy.aster.aihub.service.setup.Tier;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Decides which models may take a job. A later model in a list takes it only
 * while all before it are held back, never because they are busy. Otherwise
 * paid models would take every overflow.
 */
public final class Router {

    private final Route route ;
    private final Progress job ;
    // Why a model is held back. Null if it isn't
    private final Function<String, FailureKind> holds ;

    public Router( Route route, Progress job, Function<String, FailureKind> holds ) {
        this.route = route ;
        // A change of the configuration can have removed the last model. The job then starts again
        this.job = job.lastModel() == null || route.models().containsKey( job.lastModel() ) ? job : job.restarted() ;
        this.holds = holds ;
    }

    /** @return Why the model may take the job now, in words. Empty if it may not */
    public Optional<String> reasonFor( String model ) {
        if( !canUse( model ) || isUsedUp( model ) || holds.apply( model ) != null ) return Optional.empty() ;
        if( isTooEarlyToPay( model ) ) return Optional.empty() ;
        if( job.pinned() != null ) return Optional.of( job.lastModel() == null ? "asked for by the caller" : "again" ) ;
        return job.lastModel() == null ? reasonToStart( model ) : reasonToGoOn( model ) ;
    }

    /** @return False if no model is left that could take the job, now or later */
    public boolean hasFuture() {
        if( job.pinned() != null ) return canUse( job.pinned() ) && !isUsedUp( job.pinned() ) ;
        if( job.lastModel() == null ) {
            return route.entry().stream().anyMatch( this::isLeft ) || insteadOfExcluded().stream().anyMatch( this::isLeft ) ;
        }
        if( isLeft( job.lastModel() ) ) return true ;
        return route.models().get( job.lastModel() ).after( job.lastKind() ).stream().anyMatch( this::isLeft ) ;
    }

    /** The model that the job would go to if nothing were held back or busy. Empty if none is left. */
    public Optional<String> next() {
        if( job.pinned() != null ) return Optional.of( job.pinned() ) ;
        if( job.lastModel() == null ) {
            return Stream.concat( route.entry().stream(), insteadOfExcluded().stream() ).filter( this::isLeft ).findFirst() ;
        }
        if( isLeft( job.lastModel() ) ) return Optional.of( job.lastModel() ) ;
        return route.models().get( job.lastModel() ).after( job.lastKind() ).stream().filter( this::isLeft ).findFirst() ;
    }

    private Optional<String> reasonToStart( String model ) {
        if( route.entry().contains( model ) ) return Optional.of( "in its root" ) ;
        List<String> left = route.entry().stream().filter( this::isLeft ).toList() ;
        if( left.isEmpty() ) {
            return !insteadOfExcluded().isEmpty() && isNextAfter( job.excluded(), FailureKind.BAD_REPLY, model )
                    ? Optional.of( "instead of " + job.excluded() + ", which the caller didn't want" ) : Optional.empty() ;
        }
        // Stands in only if nobody of the root can take it
        if( left.stream().anyMatch( m -> holds.apply( m ) == null ) ) return Optional.empty() ;
        return left.stream().filter( m -> isNextAfter( m, holds.apply( m ), model ) ).findFirst()
                   .map( m -> "instead of " + m + ", held back: " + words( holds.apply( m ) ) ) ;
    }

    /** The caller wants another model than the only one of the root. That is as if its reply had been bad. */
    private List<String> insteadOfExcluded() {
        return job.excluded() != null && route.entry().contains( job.excluded() )
                ? route.models().get( job.excluded() ).after( FailureKind.BAD_REPLY ) : List.of() ;
    }

    private Optional<String> reasonToGoOn( String model ) {
        String last = job.lastModel() ;
        if( isLeft( last ) ) {
            if( model.equals( last ) ) {
                return Optional.of( job.lastKind().isHandedBack() ? "again after " + words( job.lastKind() )
                                                                 : "retry after " + words( job.lastKind() ) ) ;
            }
            FailureKind hold = holds.apply( last ) ;
            return hold != null && isNextAfter( last, hold, model )
                    ? Optional.of( "instead of " + last + ", held back: " + words( hold ) ) : Optional.empty() ;
        }
        return isNextAfter( last, job.lastKind(), model )
                ? Optional.of( "after " + last + " failed: " + words( job.lastKind() ) ) : Optional.empty() ;
    }

    /** True if the model is the first in the fallbacks that isn't held back. */
    private boolean isNextAfter( String from, FailureKind kind, String model ) {
        for( String m : candidates( from, kind ) ) {
            if( m.equals( model ) ) return true ;
            if( holds.apply( m ) == null ) return false ;
        }
        return false ;
    }

    private List<String> candidates( String from, FailureKind kind ) {
        List<String> list = new ArrayList<>( route.models().get( from ).after( kind ) ) ;
        list.removeIf( m -> !isLeft( m ) || isTooEarlyToPay( m ) ) ;
        return list ;
    }

    private boolean isLeft( String model ) { return canUse( model ) && !isUsedUp( model ) ; }

    private boolean canUse( String model ) {
        Route.Node node = route.models().get( model ) ;
        if( node == null || model.equals( job.excluded() ) ) return false ;
        if( job.pinned() != null && !model.equals( job.pinned() ) ) return false ;
        return node.tier() != Tier.PAID || job.paid() != Paid.NEVER ;
    }

    private boolean isUsedUp( String model ) { return job.triesOn( model ) > route.models().get( model ).retries() ; }

    private boolean isTooEarlyToPay( String model ) {
        return job.paid() == Paid.NOT_YET && route.models().get( model ).tier() == Tier.PAID ;
    }

    private static String words( FailureKind kind ) {
        return switch( kind ) {
            case RATE_LIMITED_RPM -> "rate limit" ;
            case RATE_LIMITED_RPD -> "daily limit" ;
            case UNREACHABLE      -> "not reachable" ;
            case SERVER_ERROR     -> "server error" ;
            case TIMEOUT          -> "timeout" ;
            case BAD_REPLY        -> "bad reply" ;
            case TRUNCATED        -> "reply cut off" ;
            case BUDGET           -> "budget spent" ;
            case PASSTHROUGH      -> "passed through by an operator" ;
            case OTHER            -> "error" ;
        } ;
    }
}
