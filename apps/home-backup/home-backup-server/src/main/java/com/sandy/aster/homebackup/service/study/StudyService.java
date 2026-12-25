package com.sandy.aster.homebackup.service.study;

import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.homebackup.dao.study.StudySession;
import com.sandy.aster.homebackup.dao.study.repo.StudySessionRepo;
import com.sandy.aster.homebackup.service.screenshot.ScreenshotArchive;
import com.sandy.aster.homebackup.service.screenshot.ScreenshotArchive.Month;
import com.sandy.aster.homebackup.service.study.Milestones.Milestone;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.NavigableSet;
import java.util.TreeMap;
import java.util.TreeSet;

/** Brings the screenshots and the study sessions together. Works without sessions too. */
@Service
@RequiredArgsConstructor
public class StudyService {

    // "2026-01-31 142500": in the order of time, and the same for both
    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern( "uuuu-MM-dd HHmmss" ) ;
    // The next image after a session shows what it achieved. They are 5 minutes apart
    private static final int RESULT_MINUTES = 6 ;
    // So close to the start or end of a session, the screen can still show the dashboard
    private static final int CHANGE_SECONDS = 2 ;

    /**
     * @param subjects Seconds by subject
     * @param image    Time of the day's last image, like 235500. Null if there is none
     */
    public record Day( String date, int seconds, int sessions, Map<String, Integer> subjects, String image ) {}

    public record Topic( long id, String name, String subject, int seconds, int sessions, int days,
                         String first, String last ) {}

    /**
     * @param days   Every day with an image or a session, in order
     * @param topics The ones with the most time first
     */
    public record Journey( List<Day> days, List<Topic> topics, List<Milestone> milestones ) {}

    /** @param images Moments like "2026-01-31 142500" */
    public record Session( long id, LocalDateTime startedAt, LocalDateTime endedAt, int seconds,
                           String type, Long topicId, String topic, String subject, List<String> images ) {}

    /** @param times Of all images of the day, like 142500 */
    public record DayDetail( String date, List<String> times, List<Session> sessions,
                             String previous, String next ) {}

    public record TopicDetail( Topic topic, List<Session> sessions ) {}

    private final StudySessionRepo repo ;
    private final ScreenshotArchive archive ;

    public Journey getJourney() {
        List<StudySession> sessions = repo.findAllByOrderByStartedAt() ;
        NavigableMap<LocalDate, Integer> seconds = new TreeMap<>() ;
        Map<String, Integer> counts = new TreeMap<>() ;
        Map<String, Map<String, Integer>> subjects = new TreeMap<>() ;
        Map<Long, List<StudySession>> byTopic = new LinkedHashMap<>() ;
        for( StudySession s : sessions ) {
            if( s.getSeconds() == 0 ) continue ;
            LocalDate day = s.getStartedAt().toLocalDate() ;
            seconds.merge( day, s.getSeconds(), Integer::sum ) ;
            counts.merge( day.toString(), 1, Integer::sum ) ;
            subjects.computeIfAbsent( day.toString(), d -> new TreeMap<>() )
                    .merge( s.getSubject() == null ? "" : s.getSubject(), s.getSeconds(), Integer::sum ) ;
            if( s.getTopicId() != null ) byTopic.computeIfAbsent( s.getTopicId(), id -> new ArrayList<>() ).add( s ) ;
        }
        NavigableMap<String, List<String>> images = imagesByDay() ;
        TreeSet<String> dates = new TreeSet<>( images.keySet() ) ;
        dates.addAll( counts.keySet() ) ;
        List<Day> days = dates.stream().map( date -> new Day(
                date, seconds.getOrDefault( LocalDate.parse( date ), 0 ), counts.getOrDefault( date, 0 ),
                subjects.getOrDefault( date, Map.of() ),
                images.containsKey( date ) ? images.get( date ).getLast() : null ) ).toList() ;
        List<Topic> topics = byTopic.values().stream().map( StudyService::topicOf )
                .sorted( Comparator.comparingInt( Topic::seconds ).reversed() ).toList() ;
        return new Journey( days, topics, Milestones.of( seconds, LocalDate.now() ) ) ;
    }

    public DayDetail getDay( LocalDate day ) {
        NavigableMap<String, List<String>> images = imagesByDay() ;
        List<StudySession> sessions = repo.findByStartedAtGreaterThanEqualAndStartedAtLessThanOrderByStartedAt(
                day.atStartOfDay(), day.plusDays( 1 ).atStartOfDay() ) ;
        List<String> times = images.getOrDefault( day.toString(), List.of() ) ;
        if( times.isEmpty() && sessions.isEmpty() ) throw new NotFoundException( "There is nothing of " + day ) ;
        return new DayDetail( day.toString(), times, withResults( sessions, momentsOf( images ) ),
                              images.lowerKey( day.toString() ), images.higherKey( day.toString() ) ) ;
    }

    public TopicDetail getTopic( long id ) {
        List<StudySession> sessions = repo.findByTopicIdOrderByStartedAt( id ).stream()
                .filter( s -> s.getSeconds() > 0 ).toList() ;
        if( sessions.isEmpty() ) throw new NotFoundException( "There are no sessions of topic " + id ) ;
        return new TopicDetail( topicOf( sessions ), withoutDashboards( sessions, momentsOf( imagesByDay() ) ) ) ;
    }

    /** For a day: also the image after each session, which often is the dashboard with the result. */
    private static List<Session> withResults( List<StudySession> sessions, NavigableSet<String> moments ) {
        return sessions.stream().map( s -> {
            String end = MOMENT.format( s.getEndedAt() ) ;
            List<String> images = new ArrayList<>( moments.subSet( MOMENT.format( s.getStartedAt() ), true, end, true ) ) ;
            String result = moments.higher( end ) ;
            if( result != null && result.compareTo( MOMENT.format( s.getEndedAt().plusMinutes( RESULT_MINUTES ) ) ) <= 0 ) {
                images.add( result ) ;
            }
            return sessionOf( s, images ) ;
        } ).toList() ;
    }

    /** For a topic: only while the screen shows the session, and not the dashboard. */
    private static List<Session> withoutDashboards( List<StudySession> sessions, NavigableSet<String> moments ) {
        return sessions.stream().map( s -> {
            LocalDateTime from = s.getStartedAt().plusSeconds( CHANGE_SECONDS ) ;
            LocalDateTime to = s.getEndedAt().minusSeconds( CHANGE_SECONDS ) ;
            return sessionOf( s, from.isAfter( to ) ? List.of() : List.copyOf(
                    moments.subSet( MOMENT.format( from ), false, MOMENT.format( to ), false ) ) ) ;
        } ).toList() ;
    }

    private static Session sessionOf( StudySession s, List<String> images ) {
        return new Session( s.getId(), s.getStartedAt(), s.getEndedAt(), s.getSeconds(), s.getSessionType(),
                            s.getTopicId(), s.getTopic(), s.getSubject(), images ) ;
    }

    private static Topic topicOf( List<StudySession> sessions ) {
        StudySession last = sessions.getLast() ;
        return new Topic( last.getTopicId(), last.getTopic(), last.getSubject(),
                          sessions.stream().mapToInt( StudySession::getSeconds ).sum(), sessions.size(),
                          (int) sessions.stream().map( s -> s.getStartedAt().toLocalDate() ).distinct().count(),
                          sessions.getFirst().getStartedAt().toLocalDate().toString(),
                          last.getStartedAt().toLocalDate().toString() ) ;
    }

    private NavigableMap<String, List<String>> imagesByDay() {
        try {
            NavigableMap<String, List<String>> all = new TreeMap<>() ;
            for( Month month : archive.getMonths() ) all.putAll( month.days() ) ;
            return all ;
        }
        catch( IOException e ) {
            throw new UncheckedIOException( e ) ;
        }
    }

    private static NavigableSet<String> momentsOf( Map<String, List<String>> images ) {
        NavigableSet<String> moments = new TreeSet<>() ;
        images.forEach( ( date, times ) -> times.forEach( time -> moments.add( date + " " + time ) ) ) ;
        return moments ;
    }
}
