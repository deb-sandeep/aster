package com.sandy.aster.sample.dao.note;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.Instant;

@Data
@Entity
@Table( name = "note" )
public class Note {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Integer id ;

    private String text ;
    private String author ;
    private boolean done ;
    private Instant createdAt ;

    // Null until the note is done
    private Instant doneAt ;
}
