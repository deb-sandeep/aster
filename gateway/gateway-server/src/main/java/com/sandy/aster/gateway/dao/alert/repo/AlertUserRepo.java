package com.sandy.aster.gateway.dao.alert.repo;

import com.sandy.aster.gateway.dao.alert.AlertUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface AlertUserRepo extends JpaRepository<AlertUser, Long> {

    // In one statement each, since two devices of the same user can do it at the same time

    @Modifying
    @Query( nativeQuery = true, value = "INSERT INTO alert_user ( alert_id, user_id, read_at, pinned ) " +
            "VALUES ( :alertId, :userId, :readAt, false ) ON DUPLICATE KEY UPDATE read_at = :readAt" )
    void setRead( long alertId, long userId, Instant readAt ) ;

    @Modifying
    @Query( nativeQuery = true, value = "INSERT INTO alert_user ( alert_id, user_id, read_at, pinned ) " +
            "VALUES ( :alertId, :userId, NULL, :pinned ) ON DUPLICATE KEY UPDATE pinned = :pinned" )
    void setPinned( long alertId, long userId, boolean pinned ) ;

    List<AlertUser> findByAlertId( long alertId ) ;
}
