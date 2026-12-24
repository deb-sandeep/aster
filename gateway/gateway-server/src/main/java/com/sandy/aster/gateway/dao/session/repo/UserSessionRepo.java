package com.sandy.aster.gateway.dao.session.repo;

import com.sandy.aster.gateway.dao.session.UserSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface UserSessionRepo extends JpaRepository<UserSession, Long> {

    Optional<UserSession> findByTokenHash( String tokenHash ) ;

    List<UserSession> findByUserIdOrderByLastUsedAtDesc( Long userId ) ;

    @Query( "SELECT s.id FROM UserSession s WHERE s.lastUsedAt < :idleSince OR s.createdAt < :createdBefore" )
    List<Long> findExpired( Instant idleSince, Instant createdBefore ) ;

    @Modifying
    @Query( "UPDATE UserSession s SET s.lastUsedAt = :now WHERE s.id = :id" )
    void touch( Long id, Instant now ) ;
}
