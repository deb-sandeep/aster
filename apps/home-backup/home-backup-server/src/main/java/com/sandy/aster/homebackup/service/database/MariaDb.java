package com.sandy.aster.homebackup.service.database;

import com.sandy.aster.homebackup.service.command.Command;
import com.sandy.aster.homebackup.service.command.CommandRunner;
import com.sandy.aster.homebackup.service.command.ProgramPaths;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;

/** MariaDB's own programs. The login is always in a credentials file. */
@Component
@RequiredArgsConstructor
public class MariaDb {

    private static final String END_OF_DUMP = "-- Dump completed" ;
    private static final int END_BYTES = 200 ;

    private final CommandRunner runner ;
    private final ProgramPaths programs ;

    /** One consistent state of all InnoDB tables, without locking them. */
    public void dump( Path credentials, String db, Path file ) throws IOException, InterruptedException {
        runner.run( Command.of( programs.mariadbDump(), login( credentials ),
                                "--single-transaction", "--quick", "--routines", "--triggers", "--events",
                                "--hex-blob", "--default-character-set=utf8mb4", "--databases", db )
                           .to( file ) ) ;
        if( !isComplete( file ) ) throw new IOException( "The dump is incomplete" ) ;
    }

    public Map<String, Long> countRows( Path credentials, String db )
            throws IOException, InterruptedException {

        String tables = query( credentials, "SELECT table_name FROM information_schema.tables " +
                "WHERE table_type = 'BASE TABLE' AND table_schema = '" + db + "'" ) ;
        StringJoiner counts = new StringJoiner( " UNION ALL " ) ;
        tables.lines().forEach( table -> counts.add(
                "SELECT '" + table.replace( "'", "''" ) + "', COUNT(*) FROM `" + db + "`.`" +
                table.replace( "`", "``" ) + "`" ) ) ;

        Map<String, Long> result = new TreeMap<>() ;
        if( counts.length() == 0 ) return result ;
        query( credentials, counts.toString() ).lines().forEach( line -> {
            int tab = line.lastIndexOf( '\t' ) ;
            result.put( line.substring( 0, tab ), Long.parseLong( line.substring( tab + 1 ) ) ) ;
        } ) ;
        return result ;
    }

    public String query( Path credentials, String sql ) throws IOException, InterruptedException {
        return runner.run( Command.of( programs.mariadb(), login( credentials ), "-N", "-e", sql ) ) ;
    }

    /** Reads statements for one schema. */
    public Command load( Path credentials, String db ) {
        return Command.of( programs.mariadb(), login( credentials ), "--binary-mode", db ) ;
    }

    // Has to be the first argument
    private static String login( Path credentials ) {
        return "--defaults-extra-file=" + credentials ;
    }

    private static boolean isComplete( Path file ) throws IOException {
        try( RandomAccessFile in = new RandomAccessFile( file.toFile(), "r" ) ) {
            byte[] end = new byte[ (int) Math.min( END_BYTES, in.length() ) ] ;
            in.seek( in.length() - end.length ) ;
            in.readFully( end ) ;
            return new String( end, StandardCharsets.UTF_8 ).contains( END_OF_DUMP ) ;
        }
    }
}
