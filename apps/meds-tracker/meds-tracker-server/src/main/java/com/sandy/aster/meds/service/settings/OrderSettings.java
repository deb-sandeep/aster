package com.sandy.aster.meds.service.settings;

import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.core.nvpconfig.NVPConfig;
import com.sandy.aster.core.nvpconfig.NVPConfigGroup;
import com.sandy.aster.core.nvpconfig.NVPManager;
import com.sandy.aster.meds.service.order.Schedule;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** When medicines are ordered. */
@Component
@NVPConfigGroup( groupName = OrderSettings.GROUP )
public class OrderSettings {

    static final String GROUP = "Order" ;

    @NVPConfig( description = "Day of the month on which medicines are ordered, 1 to 28" )
    private int orderDay = 1 ;

    @NVPConfig( description = "Days from an order until the medicines are there" )
    private int deliveryDays = 3 ;

    @NVPConfig( description = "Days that the stock lasts longer than it has to" )
    private int marginDays = 7 ;

    @NVPConfig( description = "Days before an order, or the last chance for one, to send a mail" )
    private int noticeDays = 7 ;

    private final NVPManager settings ;

    public OrderSettings( NVPManager settings ) {
        this.settings = settings ;
    }

    public Schedule getSchedule() {
        return new Schedule( orderDay, deliveryDays, marginDays, noticeDays ) ;
    }

    @Transactional
    public void change( Schedule s ) {
        // Not later than 28, so that every month has the day
        check( s.orderDay(), 1, 28, "The order day" ) ;
        check( s.deliveryDays(), 0, 30, "The days for delivery" ) ;
        check( s.marginDays(), 0, 60, "The margin" ) ;
        check( s.noticeDays(), 1, 21, "The notice" ) ;
        settings.setValue( GROUP, "orderDay", s.orderDay() ) ;
        settings.setValue( GROUP, "deliveryDays", s.deliveryDays() ) ;
        settings.setValue( GROUP, "marginDays", s.marginDays() ) ;
        settings.setValue( GROUP, "noticeDays", s.noticeDays() ) ;
    }

    private void check( int value, int min, int max, String name ) {
        if( value < min || value > max ) {
            throw new InvalidRequestException( name + " must be from " + min + " to " + max ) ;
        }
    }
}
