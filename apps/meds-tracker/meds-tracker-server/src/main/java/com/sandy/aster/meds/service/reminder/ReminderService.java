package com.sandy.aster.meds.service.reminder;

import com.sandy.aster.core.mail.Mail;
import com.sandy.aster.core.mail.Mails;
import com.sandy.aster.meds.dao.order.OrderKind;
import com.sandy.aster.meds.dao.order.OrderState;
import com.sandy.aster.meds.dao.order.PurchaseOrder;
import com.sandy.aster.meds.dao.reminder.SentReminder;
import com.sandy.aster.meds.dao.reminder.repo.SentReminderRepo;
import com.sandy.aster.meds.service.order.OrderService;
import com.sandy.aster.meds.service.order.Plan;
import com.sandy.aster.meds.service.settings.OrderSettings;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Decides which mails are due. Each is sent once. */
@Service
@RequiredArgsConstructor
public class ReminderService {

    /** After the order day, and after an expected delivery. */
    private static final int LATE_DAYS = 2 ;

    private final OrderService orderService ;
    private final OrderSettings settings ;
    private final SentReminderRepo sentRepo ;
    private final ReminderMails texts ;
    private final Mails mails ;
    private final Clock clock ;

    /** @return The subjects of what was sent */
    @Transactional
    public List<String> sendDue() {
        List<String> sent = new ArrayList<>() ;
        remindOfOrder( sent ) ;
        remindOfDeliveries( sent ) ;
        remindOfEarlyOnes( sent ) ;
        return sent ;
    }

    private void remindOfOrder( List<String> sent ) {
        Plan plan = orderService.getPlan( OrderKind.MONTHLY ) ;
        if( plan.linesToBuy().isEmpty() ) return ;
        LocalDate today = today() ;
        LocalDate day = plan.orderDate() ;
        Mail mail ;
        if( today.isBefore( day ) ) {
            int days = (int) ( day.toEpochDay() - today.toEpochDay() ) ;
            if( days > settings.getSchedule().noticeDays() ) return ;
            mail = texts.orderSoon( plan, days ) ;
        }
        else mail = today.isBefore( day.plusDays( LATE_DAYS ) ) ? texts.orderToday( plan ) : texts.orderLate( plan ) ;
        sendOnce( mail, List.of( mail.id() ), sent ) ;
    }

    private void remindOfDeliveries( List<String> sent ) {
        for( PurchaseOrder order : orderService.getOrders() ) {
            boolean isLate = order.getState() == OrderState.PLACED
                    && !today().isBefore( order.getExpectedOn().plusDays( LATE_DAYS ) ) ;
            if( !isLate ) continue ;
            Mail mail = texts.didItArrive( orderService.getOrder( order.getId() ) ) ;
            sendOnce( mail, List.of( mail.id() ), sent ) ;
        }
    }

    // The keys have the order day and not the day it runs out, since that moves with each count
    private void remindOfEarlyOnes( List<String> sent ) {
        Plan plan = orderService.getPlan( OrderKind.EARLY ) ;
        LocalDate today = today() ;
        List<Plan.Line> last = plan.linesToBuy().stream().filter( l -> !today.isBefore( l.buyBy() ) )
                .filter( l -> !isSent( lastKey( plan, l ) ) ).toList() ;
        if( !last.isEmpty() ) {
            List<String> keys = new ArrayList<>( last.stream().map( l -> lastKey( plan, l ) ).toList() ) ;
            last.stream().map( l -> firstKey( plan, l ) ).filter( k -> !isSent( k ) ).forEach( keys::add ) ;
            sendOnce( texts.early( plan, last, today, true ), keys, sent ) ;
        }
        int notice = settings.getSchedule().noticeDays() ;
        List<Plan.Line> soon = plan.linesToBuy().stream()
                .filter( l -> today.isBefore( l.buyBy() ) && !today.isBefore( l.buyBy().minusDays( notice ) ) )
                .filter( l -> !isSent( firstKey( plan, l ) ) ).toList() ;
        if( !soon.isEmpty() ) {
            sendOnce( texts.early( plan, soon, today, false ), soon.stream().map( l -> firstKey( plan, l ) ).toList(), sent ) ;
        }
    }

    private String firstKey( Plan plan, Plan.Line line ) {
        return "early/" + plan.orderDate() + "/" + line.medicineId() ;
    }

    private String lastKey( Plan plan, Plan.Line line ) {
        return "early-last/" + plan.orderDate() + "/" + line.medicineId() ;
    }

    private boolean isSent( String key ) {
        return sentRepo.existsByReminderKey( key ) ;
    }

    // If this is rolled back after sending, the gateway knows the mail by its ID
    private void sendOnce( Mail mail, List<String> keys, List<String> sent ) {
        if( keys.stream().allMatch( this::isSent ) ) return ;
        mails.send( mail ) ;
        for( String key : keys ) {
            SentReminder reminder = new SentReminder() ;
            reminder.setReminderKey( key ) ;
            reminder.setSentOn( today() ) ;
            sentRepo.saveAndFlush( reminder ) ;
        }
        sent.add( mail.subject() ) ;
    }

    private LocalDate today() {
        return LocalDate.now( clock ) ;
    }
}
