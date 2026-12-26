package com.sandy.aster.gateway.dao.mail.repo;

import com.sandy.aster.gateway.dao.mail.MailSetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MailSettingRepo extends JpaRepository<MailSetting, Long> {
}
