package com.sandy.aster.gateway.dao.user.repo;

import com.sandy.aster.gateway.dao.user.GatewayRole;
import com.sandy.aster.gateway.dao.user.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepo extends JpaRepository<User, Long> {

    Optional<User> findByLoginName( String loginName ) ;

    List<User> findAllByOrderByLoginName() ;

    long countByGatewayRoleAndEnabledTrueAndIdNot( GatewayRole role, Long id ) ;
}
