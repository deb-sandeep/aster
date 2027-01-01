package com.sandy.aster.aihub.service.usage;

import com.sandy.aster.aihub.dao.UsageDao;
import com.sandy.aster.aihub.dao.UsageDao.Cached;
import com.sandy.aster.aihub.dao.UsageDao.Line;
import com.sandy.aster.aihub.dao.UsageDao.Reason;
import com.sandy.aster.aihub.service.HubSettings;
import com.sandy.aster.aihub.service.schedule.Scheduler;
import com.sandy.aster.aihub.service.setup.CentralSetup;
import com.sandy.aster.aihub.service.setup.CentralSetup.Price;
import com.sandy.aster.aihub.service.setup.SetupService;
import com.sandy.aster.aihub.service.setup.SetupSet.App;
import com.sandy.aster.core.api.InvalidRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** What was used, what it cost, and why. */
@Service
@RequiredArgsConstructor
public class UsageService {

    private static final int MAX_DAYS = 800 ;
    private static final BigDecimal MILLION = BigDecimal.valueOf( 1_000_000 ) ;

    /** @param amount Null if no model is chosen to compare with */
    public record Saved( String comparedWith, BigDecimal amount ) {}

    public record Report( List<Line> lines, List<Reason> whyPaid, Cached cached, Saved saved ) {}

    public record Budget( BigDecimal spentToday, BigDecimal dailyBudget, BigDecimal spentThisMonth, BigDecimal monthlyBudget ) {}

    public record OwnUse( long requestsToday, long requestsThisMonth, long tokensToday, long tokensThisMonth, Budget budget ) {}

    private final UsageDao dao ;
    private final Scheduler scheduler ;
    private final SetupService setup ;
    private final HubSettings settings ;
    private final Clock clock ;

    /** @param to The last day */
    public Report report( LocalDate from, LocalDate to ) {
        if( from == null || to == null || to.isBefore( from ) || from.plusDays( MAX_DAYS ).isBefore( to ) ) throw new InvalidRequestException( "Choose a period" ) ;
        Instant start = from.atStartOfDay( clock.getZone() ).toInstant() ;
        Instant end = to.plusDays( 1 ).atStartOfDay( clock.getZone() ).toInstant() ;
        List<Line> lines = lines( from, to ) ;
        Cached cached = dao.cached( start, end ) ;
        return new Report( lines, dao.whyPaid( start, end ), cached, saved( lines, cached ) ) ;
    }

    public OwnUse ownUse( App app ) {
        LocalDate today = LocalDate.now( clock ) ;
        List<Line> month = lines( today.withDayOfMonth( 1 ), today ).stream().filter( l -> l.app().equals( app.name() ) ).toList() ;
        List<Line> day = month.stream().filter( l -> l.day().equals( today ) ).toList() ;
        return new OwnUse( requests( day ), requests( month ), tokens( day ), tokens( month ), budget( app ) ) ;
    }

    public Budget budget( App app ) {
        return new Budget( scheduler.spentToday( app.id() ), app.bounds().dailyBudget(), scheduler.spentThisMonth( app.id() ), app.bounds().monthlyBudget() ) ;
    }

    private List<Line> lines( LocalDate from, LocalDate to ) {
        Instant start = from.atStartOfDay( clock.getZone() ).toInstant() ;
        Instant end = to.plusDays( 1 ).atStartOfDay( clock.getZone() ).toInstant() ;
        return dao.lines( start, end, from, to.plusDays( 1 ), clock.getZone().getRules().getOffset( end ).getTotalSeconds() ) ;
    }

    /** What local, free and cached answers would have cost with one paid model. */
    private Saved saved( List<Line> lines, Cached cached ) {
        CentralSetup central = setup.current().getCentral() ;
        String name = settings.getCompareWith().isBlank() ? null : central.resolve( settings.getCompareWith().strip() ) ;
        Price price = name == null || !central.models().containsKey( name ) ? null : central.models().get( name ).price() ;
        if( price == null || price.input() == null || price.output() == null ) return new Saved( null, null ) ;
        long in = cached.tokensIn() ;
        long out = cached.tokensOut() ;
        for( Line l : lines ) {
            if( l.tier().equals( "PAID" ) ) continue ;
            in += l.tokensIn() ;
            out += l.tokensOut() ;
        }
        return new Saved( name, price.input().multiply( BigDecimal.valueOf( in ) ).add( price.output().multiply( BigDecimal.valueOf( out ) ) )
                                     .divide( MILLION, 2, RoundingMode.HALF_UP ) ) ;
    }

    private static long requests( List<Line> lines ) { return lines.stream().mapToLong( Line::requests ).sum() ; }

    private static long tokens( List<Line> lines ) { return lines.stream().mapToLong( l -> l.tokensIn() + l.tokensOut() ).sum() ; }
}
