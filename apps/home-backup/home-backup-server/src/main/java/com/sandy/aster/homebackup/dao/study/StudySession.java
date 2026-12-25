package com.sandy.aster.homebackup.dao.study;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.LocalDateTime;

/** A finished study session, as copied from where it was recorded. */
@Data
@Entity
@Table( name = "study_session" )
public class StudySession {

    // As in the original
    @Id
    private Long id ;

    // On the wall clock, like the times of the images
    private LocalDateTime startedAt ;
    private LocalDateTime endedAt ;

    // Without the breaks
    private int seconds ;
    private String sessionType ;

    // Null if it isn't about one
    private Long topicId ;
    private String topic ;
    private String subject ;
}
