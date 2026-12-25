package com.sandy.aster.homebackup.service.study;

import com.sandy.aster.homebackup.dao.study.StudySession;
import com.sandy.aster.homebackup.dao.study.repo.StudySessionRepo;
import com.sandy.aster.homebackup.service.database.DatabaseProperties;
import com.sandy.aster.homebackup.service.database.DatabaseProperties.Server;
import com.sandy.aster.homebackup.service.database.MariaDb;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Copies the study sessions from the database that records them. Only reads there. */
@Service
@RequiredArgsConstructor
public class SessionImport {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern( "uuuu-MM-dd HH:mm:ss" ) ;
    private static final String NONE = "NULL" ;
    private static final int COLUMNS = 8 ;

    private final StudyProperties props ;
    private final DatabaseProperties databases ;
    private final MariaDb mariaDb ;
    private final StudySessionRepo repo ;
    private final TransactionTemplate transaction ;

    /** @param changed New ones and changed ones */
    public record Outcome( int total, int changed, int removed ) {}

    public Outcome importAll() throws IOException, InterruptedException {
        Server server = databases.servers().values().stream()
                .filter( s -> s.databases().contains( props.database() ) ).findFirst()
                .orElseThrow( () -> new IllegalStateException(
                        "Set home-backup.study.database to one of the databases that are backed up" ) ) ;
        String db = "`" + props.database() + "`." ;
        String rows = mariaDb.query( server.credentialsFile(),
                "SELECT s.id, s.start_time, s.end_time, s.effective_duration, s.session_type, " +
                "s.topic_id, t.topic_name, COALESCE( t.syllabus_name, s.syllabus_name ) " +
                "FROM " + db + "session s LEFT JOIN " + db + "topic_master t ON t.id = s.topic_id " +
                "WHERE s.end_time IS NOT NULL" ) ;
        List<StudySession> found = parse( rows ) ;
        // Nobody deletes them all. More likely, something is wrong over there
        if( found.isEmpty() ) throw new IOException( "There are no study sessions" ) ;
        return transaction.execute( status -> save( found ) ) ;
    }

    private Outcome save( List<StudySession> found ) {
        Map<Long, StudySession> known = repo.findAll().stream()
                .collect( Collectors.toMap( StudySession::getId, Function.identity() ) ) ;
        List<StudySession> changed = new ArrayList<>() ;
        for( StudySession session : found ) {
            if( !session.equals( known.remove( session.getId() ) ) ) changed.add( session ) ;
        }
        repo.saveAll( changed ) ;
        repo.deleteAllInBatch( known.values() ) ;
        return new Outcome( found.size(), changed.size(), known.size() ) ;
    }

    static List<StudySession> parse( String rows ) throws IOException {
        List<StudySession> sessions = new ArrayList<>() ;
        for( String row : rows.lines().toList() ) {
            String[] columns = row.split( "\t", -1 ) ;
            if( columns.length != COLUMNS ) throw new IOException( "Unexpected columns: " + columns.length ) ;
            StudySession session = new StudySession() ;
            session.setId( Long.valueOf( columns[ 0 ] ) ) ;
            session.setStartedAt( LocalDateTime.parse( columns[ 1 ], TIME ) ) ;
            session.setEndedAt( LocalDateTime.parse( columns[ 2 ], TIME ) ) ;
            session.setSeconds( columns[ 3 ].equals( NONE ) ? 0 : Math.max( 0, Integer.parseInt( columns[ 3 ] ) ) ) ;
            session.setSessionType( columns[ 4 ].equals( NONE ) ? "" : columns[ 4 ] ) ;
            session.setTopicId( columns[ 5 ].equals( NONE ) ? null : Long.valueOf( columns[ 5 ] ) ) ;
            session.setTopic( columns[ 6 ].equals( NONE ) ? null : columns[ 6 ] ) ;
            session.setSubject( columns[ 7 ].equals( NONE ) ? null : columns[ 7 ] ) ;
            sessions.add( session ) ;
        }
        return sessions ;
    }
}
