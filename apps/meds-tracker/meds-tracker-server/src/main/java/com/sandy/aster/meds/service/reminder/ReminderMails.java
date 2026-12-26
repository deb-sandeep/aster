package com.sandy.aster.meds.service.reminder;

import com.sandy.aster.core.mail.Mail;
import com.sandy.aster.meds.dao.medicine.Medicine;
import com.sandy.aster.meds.service.order.PlacedOrder;
import com.sandy.aster.meds.service.order.Plan;
import com.sandy.aster.meds.service.order.Wording;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/** Writes the mails. Without names of people, since a mail leaves the house. */
@Component
public class ReminderMails {

    private static final String ORDER_PAGE = "meds/order" ;
    private static final String CELL = "padding:6px 12px 6px 0;border-bottom:1px solid #ddd;text-align:left" ;

    public Mail orderSoon( Plan plan, int days ) {
        String day = Wording.day( plan.orderDate() ) ;
        return order( "order-soon/" + plan.orderDate(), "Medicines: order on " + day + ", in " + days( days ),
                      "Please count the medicines before you order. This is the list for now:", plan ) ;
    }

    public Mail orderToday( Plan plan ) {
        return order( "order-today/" + plan.orderDate(), "Medicines: order today",
                      "Today is order day. Mark the order as placed when it is done.", plan ) ;
    }

    public Mail orderLate( Plan plan ) {
        Optional<Plan.Line> first = plan.lines().stream().filter( l -> l.runsOut() != null )
                .min( Comparator.comparing( Plan.Line::runsOut ) ) ;
        String intro = "The order of " + Wording.day( plan.orderDate() ) + " isn't placed yet."
                + first.map( l -> " " + l.name() + " runs out first, on " + Wording.day( l.runsOut() ) + "." ).orElse( "" ) ;
        return order( "order-late/" + plan.orderDate(), "Medicines: still not ordered", intro, plan ) ;
    }

    private Mail order( String id, String subject, String intro, Plan plan ) {
        return mail( id, subject, intro, plan.linesToBuy(), ORDER_PAGE ) ;
    }

    /** @param isLastChance An order after today arrives too late */
    public Mail early( Plan plan, List<Plan.Line> lines, LocalDate today, boolean isLastChance ) {
        String id = ( isLastChance ? "early-last/" : "early/" ) + today + "/" + lines.getFirst().medicineId() ;
        String what = lines.size() == 1 ? lines.getFirst().name() + " runs out" : lines.size() + " run out" ;
        String intro = "The order of " + Wording.day( plan.orderDate() ) + " arrives too late for this."
                + ( isLastChance ? " Please buy it today." : "" ) ;
        return mail( id, "Medicines: " + what + " early", intro, lines, "meds/order/early" ) ;
    }

    public Mail didItArrive( PlacedOrder placed ) {
        List<String> items = placed.items().stream().map( i -> {
            Medicine m = placed.medicines().get( i.getMedicineId() ) ;
            return m.getName() + ": " + Wording.packs( i.getOrderedPacks(), i.getPackType(), i.getPackSize(), m.getForm() ) ;
        } ).toList() ;
        String intro = "The order of " + Wording.day( placed.order().getPlacedOn() ) + " was expected on "
                + Wording.day( placed.order().getExpectedOn() ) + ". Please enter what came, or the stock is wrong." ;
        String html = "<p>" + escape( intro ) + "</p><ul>" + items.stream()
                .map( i -> "<li>" + escape( i ) + "</li>" ).collect( Collectors.joining() ) + "</ul>" ;
        return Mail.of( "arrived/" + placed.order().getId(), "Medicines: did the order arrive?" )
                   .withText( intro + "\n\n" + String.join( "\n", items ) ).withHtml( html )
                   .withLink( "meds/order/" + placed.order().getId() ) ;
    }

    private Mail mail( String id, String subject, String intro, List<Plan.Line> lines, String link ) {
        StringBuilder html = new StringBuilder( "<p>" + escape( intro ) + "</p><table style='border-collapse:collapse'><tr>" ) ;
        for( String h : List.of( "Medicine", "Buy", "Left then", "Runs out" ) ) {
            html.append( "<th style='" ).append( CELL ).append( "'>" ).append( h ).append( "</th>" ) ;
        }
        StringBuilder text = new StringBuilder( intro ).append( "\n" ) ;
        for( Plan.Line l : lines ) {
            String packs = Wording.packs( l.packs(), l.packType(), l.packSize(), l.form() ) ;
            String left = l.counted() ? Wording.stock( l.left(), l.packType(), l.packSize(), l.form() ) : "not counted" ;
            String runsOut = !l.counted() || l.runsOut() == null ? "" : Wording.day( l.runsOut() ) ;
            html.append( "</tr><tr>" ) ;
            for( String cell : List.of( l.name(), packs, left, runsOut ) ) {
                html.append( "<td style='" ).append( CELL ).append( "'>" ).append( escape( cell ) ).append( "</td>" ) ;
            }
            text.append( "\n" ).append( l.name() ).append( ": " ).append( packs ) ;
        }
        html.append( "</tr></table>" ) ;
        return Mail.of( id, subject ).withText( text.toString() ).withHtml( html.toString() ).withLink( link ) ;
    }

    private static String days( int days ) {
        return days == 1 ? "1 day" : days + " days" ;
    }

    private static String escape( String text ) {
        return HtmlUtils.htmlEscape( text, "UTF-8" ) ;
    }
}
