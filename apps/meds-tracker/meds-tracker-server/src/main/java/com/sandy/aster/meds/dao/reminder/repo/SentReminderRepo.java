package com.sandy.aster.meds.dao.reminder.repo;

import com.sandy.aster.meds.dao.reminder.SentReminder;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SentReminderRepo extends JpaRepository<SentReminder, Long> {

    boolean existsByReminderKey( String reminderKey ) ;
}
