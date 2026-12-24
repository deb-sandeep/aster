package com.sandy.aster.gateway.dao.user.repo;

import com.sandy.aster.gateway.dao.user.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UserRoleRepo extends JpaRepository<UserRole, Long> {

    List<UserRole> findByUserId( Long userId ) ;

    List<UserRole> findByUserIdAndAppId( Long userId, String appId ) ;
}
