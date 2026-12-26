package com.sandy.aster.gateway.dao.mail.repo;

import com.sandy.aster.gateway.dao.mail.Mail;
import com.sandy.aster.gateway.dao.mail.MailState;
import com.sandy.aster.gateway.dao.mail.SenderKind;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface MailRepo extends JpaRepository<Mail, Long>, JpaSpecificationExecutor<Mail> {

    Optional<Mail> findBySenderKindAndSenderAndSenderMailId( SenderKind kind, String sender, String senderMailId ) ;

    // Those that somebody asked for again don't count
    int countBySenderKindAndSenderAndResendOfIsNullAndCreatedAtAfter( SenderKind kind, String sender, Instant since ) ;

    Optional<Mail> findFirstByStateAndNextAttemptAtLessThanEqualOrderById( MailState state, Instant now ) ;

    List<Mail> findByState( MailState state ) ;

    List<Mail> findByStateAndCreatedAtBefore( MailState state, Instant before ) ;

    boolean existsByStateAndCreatedAtBefore( MailState state, Instant before ) ;

    boolean existsByStateAndCreatedAtAfter( MailState state, Instant after ) ;

    @Query( "SELECT m FROM Mail m WHERE m.createdAt < :before AND m.state IN ( MailState.SENT, MailState.FAILED )" )
    List<Mail> findOld( Instant before ) ;

    @Query( "SELECT DISTINCT m.sender FROM Mail m ORDER BY m.sender" )
    List<String> findSenders() ;
}
