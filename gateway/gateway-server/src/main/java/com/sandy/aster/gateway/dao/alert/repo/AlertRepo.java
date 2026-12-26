package com.sandy.aster.gateway.dao.alert.repo;

import com.sandy.aster.gateway.dao.alert.Alert;
import com.sandy.aster.gateway.dao.alert.AlertView;
import com.sandy.aster.gateway.dao.alert.Severity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AlertRepo extends JpaRepository<Alert, Long> {

    // A role is seen by those who are listed as 'app-id/role'. An admin sees everything
    String MINE = """
            FROM Alert a LEFT JOIN AlertUser u ON u.alertId = a.id AND u.userId = :userId
            WHERE ( :isAdmin = true OR CONCAT( a.appId, '/', a.role ) IN :roles )
            """ ;
    String FILTERED = MINE + """
            AND ( :appId IS NULL OR a.appId = :appId )
            AND ( :severity IS NULL OR a.severity = :severity )
            AND ( :isOpen = false OR a.resolvedAt IS NULL )
            AND ( :isUnread = false OR u.readAt IS NULL )
            AND ( :isPinned = false OR u.pinned = true )
            """ ;

    @Query( value = "SELECT new com.sandy.aster.gateway.dao.alert.AlertView( a, " +
                    "CASE WHEN u.readAt IS NULL THEN false ELSE true END, CASE WHEN u.pinned = true THEN true ELSE false END ) " +
                    FILTERED + "ORDER BY CASE WHEN u.pinned = true THEN 0 ELSE 1 END, a.lastAt DESC, a.id DESC",
            countQuery = "SELECT COUNT( a ) " + FILTERED )
    Page<AlertView> search( long userId, boolean isAdmin, Collection<String> roles, String appId, Severity severity,
                            boolean isOpen, boolean isUnread, boolean isPinned, Pageable page ) ;

    @Query( "SELECT DISTINCT a.appId " + MINE + "ORDER BY a.appId" )
    List<String> findApps( long userId, boolean isAdmin, Collection<String> roles ) ;

    @Query( "SELECT a " + MINE + "AND u.readAt IS NULL" )
    List<Alert> findUnread( long userId, boolean isAdmin, Collection<String> roles ) ;

    /** The one that lasts. The gateway makes sure that there is only one. */
    Optional<Alert> findFirstByAppIdAndPlatformAndAlertKeyAndResolvedAtIsNullOrderByIdDesc(
            String appId, boolean platform, String alertKey ) ;

    List<Alert> findByPlatformTrueAndResolvedAtIsNull() ;

    @Query( "SELECT a FROM Alert a WHERE a.mailedAt IS NULL AND a.severity IN :severities AND a.raisedAt > :since ORDER BY a.id" )
    List<Alert> findToMail( Collection<Severity> severities, Instant since ) ;

    boolean existsByAppIdAndPlatformAndAlertKeyAndMailedAtAfter( String appId, boolean platform, String alertKey, Instant since ) ;

    @Query( "SELECT a.id FROM Alert a WHERE a.lastAt < :before AND NOT EXISTS " +
            "( SELECT 1 FROM AlertUser u WHERE u.alertId = a.id AND u.pinned = true )" )
    List<Long> findOld( Instant before ) ;
}
