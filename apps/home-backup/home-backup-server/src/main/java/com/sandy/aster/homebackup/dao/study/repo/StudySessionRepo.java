package com.sandy.aster.homebackup.dao.study.repo;

import com.sandy.aster.homebackup.dao.study.StudySession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface StudySessionRepo extends JpaRepository<StudySession, Long> {

    List<StudySession> findAllByOrderByStartedAt() ;

    List<StudySession> findByTopicIdOrderByStartedAt( Long topicId ) ;

    List<StudySession> findByStartedAtGreaterThanEqualAndStartedAtLessThanOrderByStartedAt(
            LocalDateTime from, LocalDateTime before ) ;
}
