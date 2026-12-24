package com.sandy.aster.core.nvpconfig;

import com.sandy.aster.core.nvpconfig.internal.NVPConverter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/** A setting, as saved. */
public record NVPCfg( String groupName, String configName, String value, String description ) {

    public int intValue() { return as( Integer.class ) ; }
    public long longValue() { return as( Long.class ) ; }
    public double doubleValue() { return as( Double.class ) ; }
    public boolean boolValue() { return as( Boolean.class ) ; }
    public LocalDate dateValue() { return as( LocalDate.class ) ; }
    public LocalTime timeValue() { return as( LocalTime.class ) ; }
    public LocalDateTime dateTimeValue() { return as( LocalDateTime.class ) ; }

    @SuppressWarnings( "unchecked" )
    public List<String> listValue() { return as( List.class ) ; }

    private <T> T as( Class<T> type ) {
        return type.cast( NVPConverter.fromText( value, type ) ) ;
    }
}
