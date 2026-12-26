package com.sandy.aster.gateway.dao.mail.repo;

import com.sandy.aster.gateway.dao.mail.MailKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MailKeyRepo extends JpaRepository<MailKey, Long> {

    Optional<MailKey> findByKeyHash( String keyHash ) ;

    boolean existsByName( String name ) ;

    List<MailKey> findAllByOrderByName() ;
}
