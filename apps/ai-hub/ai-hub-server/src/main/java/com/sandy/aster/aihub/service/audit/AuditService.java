package com.sandy.aster.aihub.service.audit;

import com.sandy.aster.aihub.dao.AppDao;
import com.sandy.aster.aihub.dao.Found;
import com.sandy.aster.aihub.dao.JobDao;
import com.sandy.aster.aihub.dao.JobDao.AttemptRow;
import com.sandy.aster.aihub.dao.JobDao.Filter;
import com.sandy.aster.aihub.dao.JobDao.JobRow;
import com.sandy.aster.aihub.service.EventLog;
import com.sandy.aster.core.api.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Finds jobs, and opens what was said. */
@Service
@RequiredArgsConstructor
public class AuditService {

    private static final Pattern IMAGE = Pattern.compile( "sha256:([0-9a-f]{64})" ) ;

    public record JobDetail( JobRow job, List<AttemptRow> attempts ) {}

    public record AppName( long id, String name ) {}

    public record Picture( String type, byte[] bytes ) {}

    private final JobDao jobs ;
    private final AppDao apps ;
    private final TrafficFiles files ;
    private final EventLog events ;

    public Found<JobRow> find( Filter filter, int offset, int count ) { return jobs.find( filter, offset, count ) ; }

    /** Every application, for the filter of the list. */
    public List<AppName> apps() { return apps.findAll().stream().map( a -> new AppName( a.id(), a.name() ) ).toList() ; }

    public JobDetail job( long id ) { return new JobDetail( row( id ), jobs.attemptsOf( id ) ) ; }

    /** @return The files of a job, by their part, such as 'a1.sent' */
    public Map<String, String> content( long id ) throws IOException {
        JobRow row = row( id ) ;
        if( row.prunedAt() != null ) throw new NotFoundException( "The content of this job was pruned" ) ;
        events.record( "CONTENT_OPENED", "Job " + id, row.appName() ) ;
        return read( row ) ;
    }

    public Picture image( long jobId, String hash ) throws IOException {
        String type = hash.matches( "[0-9a-f]{64}" ) ? jobs.imageType( jobId, hash ).orElse( null ) : null ;
        if( type == null ) throw new NotFoundException( "There is no such image" ) ;
        return new Picture( type, files.readImage( hash ) ) ;
    }

    public void writeZip( long id, OutputStream out ) throws IOException {
        Map<String, String> content = content( id ) ;
        ZipOutputStream zip = new ZipOutputStream( out ) ;
        TreeSet<String> hashes = new TreeSet<>() ;
        for( Map.Entry<String, String> e : content.entrySet() ) {
            zip.putNextEntry( new ZipEntry( "job-" + id + "/" + e.getKey() + ".json" ) ) ;
            zip.write( e.getValue().getBytes( StandardCharsets.UTF_8 ) ) ;
            zip.closeEntry() ;
            Matcher m = IMAGE.matcher( e.getValue() ) ;
            while( m.find() ) hashes.add( m.group( 1 ) ) ;
        }
        for( String hash : hashes ) {
            // Only those of this job, whatever a prompt says
            String type = jobs.imageType( id, hash ).orElse( null ) ;
            if( type == null ) continue ;
            zip.putNextEntry( new ZipEntry( "job-" + id + ( type.startsWith( "audio/" ) ? "/recordings/" : "/images/" ) + hash + "." + type.substring( type.indexOf( '/' ) + 1 ) ) ) ;
            zip.write( files.readImage( hash ) ) ;
            zip.closeEntry() ;
        }
        zip.finish() ;
    }

    private Map<String, String> read( JobRow row ) throws IOException {
        Map<String, String> content = new LinkedHashMap<>() ;
        add( content, row, "request" ) ;
        for( int n = 1 ; n <= row.attempts() ; n++ ) {
            add( content, row, "a" + n + ".sent" ) ;
            add( content, row, "a" + n + ".received" ) ;
        }
        add( content, row, "result" ) ;
        return content ;
    }

    private void add( Map<String, String> content, JobRow row, String part ) throws IOException {
        if( files.exists( row.trafficPath(), part ) ) content.put( part, files.read( row.trafficPath(), part ) ) ;
    }

    private JobRow row( long id ) { return jobs.find( id ).orElseThrow( () -> new NotFoundException( "There is no such job" ) ) ; }
}
