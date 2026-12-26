package com.sandy.aster.gateway.endpoints.rest.alert.vo;

import com.sandy.aster.gateway.dao.alert.Alert;
import com.sandy.aster.gateway.dao.alert.AlertView;
import com.sandy.aster.gateway.dao.alert.Severity;
import org.springframework.data.domain.Page;

import java.time.Instant;
import java.util.List;
import java.util.function.UnaryOperator;

/** @param apps The applications to filter by */
public record AlertPageVO( List<AlertVO> alerts, int page, int totalPages, long totalAlerts, List<AppNameVO> apps ) {

    public record AppNameVO( String id, String name ) {}

    /**
     * @param raisedAt   When it began
     * @param lastAt     When it was reported the last time
     * @param resolvedAt Null while it lasts
     */
    public record AlertVO( long id, String appId, String appName, Severity severity, String title, String detail,
                           String link, Instant raisedAt, Instant lastAt, int occurrences, Instant resolvedAt,
                           boolean read, boolean pinned ) {

        static AlertVO of( AlertView v, UnaryOperator<String> appName ) {
            Alert a = v.alert() ;
            return new AlertVO( a.getId(), a.getAppId(), appName.apply( a.getAppId() ), a.getSeverity(), a.getTitle(),
                                a.getDetail(), a.getLink(), a.getRaisedAt(), a.getLastAt(), a.getOccurrences(),
                                a.getResolvedAt(), v.read(), v.pinned() ) ;
        }
    }

    public AlertPageVO( Page<AlertView> p, List<String> apps, UnaryOperator<String> appName ) {
        this( p.getContent().stream().map( v -> AlertVO.of( v, appName ) ).toList(), p.getNumber(), p.getTotalPages(),
              p.getTotalElements(), apps.stream().map( id -> new AppNameVO( id, appName.apply( id ) ) ).toList() ) ;
    }
}
