package com.sandy.aster.gateway.dao.launchpad.repo;

import com.sandy.aster.gateway.dao.launchpad.ExternalLink;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExternalLinkRepo extends JpaRepository<ExternalLink, Long> {

    List<ExternalLink> findAllByOrderByName() ;
}
