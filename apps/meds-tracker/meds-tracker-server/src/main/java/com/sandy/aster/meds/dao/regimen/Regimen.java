package com.sandy.aster.meds.dao.regimen;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** A person takes a medicine. Another dose is another regimen, so that the past stays right. */
@Data
@Entity
@Table( name = "regimen" )
public class Regimen {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    private long personId ;
    private long medicineId ;

    // In the unit of the medicine
    private BigDecimal morning ;
    private BigDecimal afternoon ;
    private BigDecimal evening ;
    private BigDecimal night ;

    @Enumerated( EnumType.STRING )
    private DayPattern dayPattern ;
    // Such as MON,THU. Only for WEEKDAYS
    private String weekdays ;
    // Only for INTERVAL
    private Integer intervalDays ;
    // From 1 to 31. Only for MONTHLY
    private Integer monthDay ;

    private LocalDate startDate ;
    // The last day, or null if nobody knows it
    private LocalDate endDate ;
    private String note ;

    public BigDecimal getPerDay() {
        return morning.add( afternoon ).add( evening ).add( night ) ;
    }

    /** What is taken on this day, which can be nothing. */
    public BigDecimal amountOn( LocalDate day ) {
        if( day.isBefore( startDate ) || endDate != null && day.isAfter( endDate ) ) return BigDecimal.ZERO ;
        boolean isTaken = switch( dayPattern ) {
            case DAILY -> true ;
            case WEEKDAYS -> weekdays.contains( day.getDayOfWeek().name().substring( 0, 3 ) ) ;
            case INTERVAL -> ChronoUnit.DAYS.between( startDate, day ) % intervalDays == 0 ;
            // The 31st is the last day of a shorter month
            case MONTHLY -> day.getDayOfMonth() == Math.min( monthDay, day.lengthOfMonth() ) ;
        } ;
        return isTaken ? getPerDay() : BigDecimal.ZERO ;
    }

    /** Whether it lasts on this day, or begins later. */
    public boolean isCurrentOrLater( LocalDate day ) {
        return endDate == null || !endDate.isBefore( day ) ;
    }
}
