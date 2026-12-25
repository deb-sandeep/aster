package com.sandy.aster.gateway.dao.launchpad.repo;

import com.sandy.aster.gateway.dao.launchpad.LaunchpadSetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LaunchpadSettingRepo extends JpaRepository<LaunchpadSetting, Long> {}
