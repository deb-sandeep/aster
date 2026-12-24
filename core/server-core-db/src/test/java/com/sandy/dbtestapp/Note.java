package com.sandy.dbtestapp;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@Entity
public class Note {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Integer id ;

    private String text ;
    private Instant createdAt ;
}
