package com.sandy.aster.meds.dao.reminder;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.LocalDate;

@Data
@Entity
@Table( name = "sent_reminder" )
public class SentReminder {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    private String reminderKey ;
    private LocalDate sentOn ;
}
