package com.sandy.aster.gateway.service.log;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Divides text into entries. The format is the one that core gives every server. */
final class LogParser {

    private static final String TIME = "\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d\\.\\d{3}" ;
    private static final Pattern HEAD = Pattern.compile( "(" + TIME + ") ([A-Z]+) +\\[([^\\]]*)] " ) ;
    private static final Pattern NEXT_ENTRY = Pattern.compile( "\n(?=" + TIME + " [A-Z]+ )" ) ;

    // The worst first
    private static final List<String> LEVELS = List.of( "ERROR", "WARN", "INFO", "DEBUG", "TRACE" ) ;
    private static final int MAX_TEXT = 100_000 ;

    private LogParser() {}

    static boolean isLevel( String level ) {
        return LEVELS.contains( level ) ;
    }

    /** Where the first entry begins that isn't at the very start, or -1. */
    static int firstEntry( String text ) {
        Matcher m = NEXT_ENTRY.matcher( text ) ;
        return m.find() ? m.end() : -1 ;
    }

    static List<LogEntry> parse( String text ) {
        List<LogEntry> entries = new ArrayList<>() ;
        int start = 0 ;
        Matcher m = NEXT_ENTRY.matcher( text ) ;
        while( m.find() ) {
            add( entries, text.substring( start, m.start() ) ) ;
            start = m.end() ;
        }
        add( entries, text.substring( start ) ) ;
        return entries ;
    }

    private static void add( List<LogEntry> entries, String text ) {
        String whole = text.stripTrailing() ;
        if( !whole.isEmpty() ) entries.add( toEntry( whole ) ) ;
    }

    static LogEntry toEntry( String text ) {
        String shown = text.length() <= MAX_TEXT ? text : text.substring( 0, MAX_TEXT ) + "..." ;
        Matcher m = HEAD.matcher( text ) ;
        return m.lookingAt() ? new LogEntry( m.group( 1 ), m.group( 2 ), m.group( 3 ), shown )
                             : new LogEntry( null, null, null, shown ) ;
    }

    static boolean startsEntry( String line ) {
        return HEAD.matcher( line ).lookingAt() ;
    }

    /** @param level The mildest level that is wanted, or null for everything */
    static boolean isWanted( LogEntry entry, String level ) {
        if( level == null ) return true ;
        return entry.level() != null && LEVELS.contains( entry.level() ) &&
               LEVELS.indexOf( entry.level() ) <= LEVELS.indexOf( level ) ;
    }
}
