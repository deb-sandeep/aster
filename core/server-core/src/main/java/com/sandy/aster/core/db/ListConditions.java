package com.sandy.aster.core.db;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Conditions of a list that the user filters and sorts by its columns, for use
 * in a Specification. What is null or empty doesn't limit the list.
 */
@RequiredArgsConstructor
public class ListConditions {

    private final CriteriaBuilder cb ;
    private final List<Predicate> all = new ArrayList<>() ;

    /** In any case, and without characters that stand for others. */
    public ListConditions contains( Expression<String> text, String part ) {
        if( part != null && !part.isBlank() ) {
            // Not LIKE, in which '_' and '%' would match anything
            all.add( cb.gt( cb.locate( cb.lower( text ), part.strip().toLowerCase() ), 0 ) ) ;
        }
        return this ;
    }

    public <X> ListConditions oneOf( Expression<X> value, Collection<? extends X> allowed ) {
        if( allowed != null && !allowed.isEmpty() ) all.add( value.in( allowed ) ) ;
        return this ;
    }

    public <X extends Comparable<? super X>> ListConditions atLeast( Expression<X> value, X limit ) {
        if( limit != null ) all.add( cb.greaterThanOrEqualTo( value, limit ) ) ;
        return this ;
    }

    public <X extends Comparable<? super X>> ListConditions atMost( Expression<X> value, X limit ) {
        if( limit != null ) all.add( cb.lessThanOrEqualTo( value, limit ) ) ;
        return this ;
    }

    public <X extends Comparable<? super X>> ListConditions before( Expression<X> value, X limit ) {
        if( limit != null ) all.add( cb.lessThan( value, limit ) ) ;
        return this ;
    }

    public Predicate toPredicate() {
        return cb.and( all.toArray( Predicate[]::new ) ) ;
    }

    /**
     * Sorts with empty values last in both directions, and the newest first
     * among equals. Give the page no sorting of its own.
     *
     * @param by Null for only the newest first
     */
    public void sort( CriteriaQuery<?> query, Expression<?> by, boolean descending, Expression<?> id ) {
        // The query that counts the rows
        if( query.getResultType() == Long.class || query.getResultType() == long.class ) return ;
        if( by == null ) {
            query.orderBy( cb.desc( id ) ) ;
            return ;
        }
        query.orderBy( cb.asc( cb.selectCase().when( cb.isNull( by ), 1 ).otherwise( 0 ) ),
                       descending ? cb.desc( by ) : cb.asc( by ), cb.desc( id ) ) ;
    }
}
