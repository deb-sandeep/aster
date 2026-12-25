package com.sandy.aster.core.job.internal;

import com.sandy.aster.core.AsterProperties;
import com.sandy.aster.core.api.ConflictException;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.core.job.AsterJob;
import com.sandy.aster.core.job.JobContext;
import com.sandy.aster.core.job.JobInfo;
import com.sandy.aster.core.job.JobManager;
import com.sandy.aster.core.job.JobState;
import com.sandy.aster.core.job.internal.JobsProperties.JobConfig;
import com.sandy.aster.core.log.RequestId;
import lombok.extern.slf4j.Slf4j;
import org.quartz.CronExpression;
import org.quartz.CronScheduleBuilder;
import org.quartz.JobBuilder;
import org.quartz.JobDataMap;
import org.quartz.JobDetail;
import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.TriggerBuilder;
import org.slf4j.MDC;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.ClassUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.ParseException;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registers the configured jobs with Quartz, and wraps each run with its
 * history, state, status file and the rule that a job never overlaps itself.
 */
@Slf4j
public class JobRunner implements JobManager, SmartInitializingSingleton {

    private static final String NAME_PATTERN = "[a-z0-9][a-z0-9-]{0,63}" ;
    private static final int MAX_REMARKS = 10_000 ;
    private static final int MAX_STACK_TRACE = 100_000 ;

    private final JobsProperties props ;
    private final JobRunRepo runRepo ;
    private final JobStateRepo stateRepo ;
    private final TransactionTemplate tx ;
    private final Scheduler scheduler ;
    private final ConfigurableListableBeanFactory beans ;
    private final ObjectMapper mapper ;
    private final JobStatusFiles statusFiles ;

    private final Map<String, String> beanNames = new ConcurrentHashMap<>() ;
    private final Set<String> running = ConcurrentHashMap.newKeySet() ;
    // By job name. Guarded by the run itself, since a run can be cut off while it ends.
    private final Map<String, JobRun> current = new ConcurrentHashMap<>() ;

    public JobRunner( JobsProperties props, AsterProperties aster, JobRunRepo runRepo,
                      JobStateRepo stateRepo, PlatformTransactionManager txManager,
                      Scheduler scheduler, ConfigurableListableBeanFactory beans,
                      ObjectMapper mapper ) {
        this.props = props ;
        this.runRepo = runRepo ;
        this.stateRepo = stateRepo ;
        this.tx = new TransactionTemplate( txManager ) ;
        this.scheduler = scheduler ;
        this.beans = beans ;
        this.mapper = mapper ;
        this.statusFiles = new JobStatusFiles(
                aster.home().resolve( "status" ).resolve( aster.appId() ), mapper ) ;
    }

    // ---------------- Setup --------------------------------------------------

    /** Runs before Quartz starts, so no job can start during the setup. */
    @Override
    public void afterSingletonsInstantiated() {
        Integer interrupted = tx.execute( s -> runRepo.failInterrupted() ) ;
        if( interrupted != null && interrupted > 0 ) {
            log.warn( "{} job runs were interrupted by a restart", interrupted ) ;
        }

        statusFiles.removeOthers( props.jobs().keySet() ) ;
        props.jobs().forEach( ( name, config ) -> {
            register( name, config ) ;
            statusFiles.write( name, lastRun( name ), nextRun( config ), Map.of() ) ;
        } ) ;
    }

    private void register( String name, JobConfig config ) {
        if( !name.matches( NAME_PATTERN ) ) {
            throw new IllegalStateException( "Job name '" + name +
                    "' must be lowercase letters, digits and hyphens" ) ;
        }
        beanNames.put( name, findBean( name, config.type() ) ) ;

        // Durable, so that it exists even without a trigger
        JobDetail detail = JobBuilder.newJob( QuartzJobAdapter.class )
                .withIdentity( name ).storeDurably().build() ;
        try {
            scheduler.addJob( detail, true ) ;
            if( isScheduled( config ) ) {
                scheduler.scheduleJob( TriggerBuilder.newTrigger()
                        .withIdentity( name ).forJob( detail )
                        .withSchedule( CronScheduleBuilder.cronSchedule( cron( name, config ) ) )
                        .build() ) ;
            }
        }
        catch( SchedulerException e ) {
            throw new IllegalStateException( "Can't schedule job " + name, e ) ;
        }
        log.info( "Job {}: {}", name, !config.active() ? "inactive" :
                  config.schedule() == null ? "runs only when asked" : config.schedule() ) ;
    }

    private String findBean( String name, String type ) {
        List<String> found = List.of( beans.getBeanNamesForType( AsterJob.class ) ).stream()
                .filter( b -> {
                    Class<?> cls = beans.getType( b ) ;
                    return cls != null && ClassUtils.getUserClass( cls ).getSimpleName().equals( type ) ;
                } )
                .toList() ;
        if( found.size() != 1 ) {
            throw new IllegalStateException( "Job " + name + " needs one AsterJob bean of type '" +
                                             type + "', but there are " + found.size() ) ;
        }
        return found.getFirst() ;
    }

    private CronExpression cron( String name, JobConfig config ) {
        try {
            return new CronExpression( config.schedule() ) ;
        }
        catch( ParseException e ) {
            throw new IllegalStateException( "Job " + name + " has an invalid schedule '" +
                                             config.schedule() + "': " + e.getMessage(), e ) ;
        }
    }

    private boolean isScheduled( JobConfig config ) {
        return config.active() && config.schedule() != null && !config.schedule().isBlank() ;
    }

    // ---------------- Queries ------------------------------------------------

    @Override
    public List<JobInfo> getJobs() {
        return new TreeMap<>( props.jobs() ).entrySet().stream().map( e -> {
            JobConfig c = e.getValue() ;
            JobRun last = lastRun( e.getKey() ) ;
            return new JobInfo( e.getKey(), c.description(), c.active(), c.schedule(),
                                nextRun( c ), last == null ? null : last.toVO() ) ;
        } ).toList() ;
    }

    private JobRun lastRun( String name ) {
        return runRepo.findFirstByJobNameOrderByIdDesc( name ).orElse( null ) ;
    }

    private Instant nextRun( JobConfig config ) {
        if( !isScheduled( config ) ) return null ;
        Date next = cron( "", config ).getNextValidTimeAfter( new Date() ) ;
        return next == null ? null : next.toInstant() ;
    }

    // ---------------- Running ------------------------------------------------

    @Override
    public long runNow( String name, String user ) {
        JobConfig config = props.jobs().get( name ) ;
        if( config == null ) {
            throw new NotFoundException( "Job " + name + " not found" ) ;
        }
        if( !config.active() ) {
            throw new ConflictException( "Job " + name + " is not active" ) ;
        }

        // Begun here, so that the caller hears at once if it can't run
        JobRun run = begin( name, JobRun.MANUAL, user ) ;
        if( run == null ) {
            throw new ConflictException( "Job " + name + " is already running" ) ;
        }
        try {
            JobDataMap data = new JobDataMap() ;
            data.put( QuartzJobAdapter.RUN_ID, run.getId() ) ;
            scheduler.triggerJob( JobKey.jobKey( name ), data ) ;
        }
        catch( SchedulerException e ) {
            finish( run, null, e, Map.of() ) ;
            throw new IllegalStateException( "Can't start job " + name, e ) ;
        }
        return run.getId() ;
    }

    void runScheduled( String name ) {
        JobRun run ;
        try {
            run = begin( name, JobRun.SCHEDULE, null ) ;
        }
        catch( RuntimeException e ) {
            log.error( "Job {} couldn't start", name, e ) ;
            return ;
        }
        if( run == null ) {
            log.warn( "Job {} skipped. Its previous run hasn't finished.", name ) ;
            return ;
        }
        execute( run ) ;
    }

    void execute( String name, long runId ) {
        JobRun run ;
        try {
            run = runRepo.findById( runId ).orElseThrow() ;
        }
        catch( RuntimeException e ) {
            running.remove( name ) ;
            throw e ;
        }
        execute( run ) ;
    }

    /** Null if the job is already running. */
    private JobRun begin( String name, String trigger, String user ) {
        if( !running.add( name ) ) return null ;
        try {
            JobRun run = new JobRun() ;
            run.setJobName( name ) ;
            run.setTriggerType( trigger ) ;
            run.setTriggeredBy( user ) ;
            run.setStartedAt( Instant.now() ) ;
            run.setResult( JobRun.RUNNING ) ;
            run.setRequestId( RequestId.create() ) ;
            run = runRepo.save( run ) ;
            current.put( name, run ) ;
            statusFiles.write( name, run, nextRun( props.jobs().get( name ) ), Map.of() ) ;
            return run ;
        }
        catch( RuntimeException e ) {
            running.remove( name ) ;
            throw e ;
        }
    }

    private void execute( JobRun run ) {
        String name = run.getJobName() ;
        Run ctx = new Run( run, props.jobs().get( name ) ) ;
        MDC.put( RequestId.MDC_KEY, run.getRequestId() ) ;
        current.put( name, run ) ;
        try {
            log.info( "Job {} started", name ) ;
            String remarks = null ;
            Throwable failure = null ;
            try {
                ctx.state = loadState( name ) ;
                remarks = beans.getBean( beanNames.get( name ), AsterJob.class ).run( ctx, ctx.state ) ;
            }
            // Errors too, or the run would stay unfinished for ever
            catch( Throwable t ) {
                failure = t ;
            }

            if( failure == null ) {
                log.info( "Job {} succeeded: {}", name, remarks ) ;
            }
            else {
                log.error( "Job {} failed", name, failure ) ;
            }
            finish( run, failure == null ? new Outcome( remarks, ctx.state ) : null,
                    failure, ctx.detail ) ;
        }
        finally {
            MDC.remove( RequestId.MDC_KEY ) ;
        }
    }

    private record Outcome( String remarks, JobState state ) {}

    private void finish( JobRun run, Outcome outcome, Throwable failure, Map<String, Object> detail ) {
        synchronized( run ) {
            if( !JobRun.RUNNING.equals( run.getResult() ) ) {
                log.warn( "Job {} ended after it was cut off", run.getJobName() ) ;
                return ;
            }
            record( run, outcome, failure, detail ) ;
        }
        deleteOldRuns() ;
    }

    private void record( JobRun run, Outcome outcome, Throwable failure, Map<String, Object> detail ) {
        run.setEndedAt( Instant.now() ) ;
        if( failure == null ) {
            run.setResult( JobRun.SUCCESS ) ;
            run.setRemarks( shorten( outcome.remarks(), MAX_REMARKS ) ) ;
        }
        else {
            run.setResult( JobRun.FAILURE ) ;
            run.setRemarks( shorten( failure.getMessage() != null ? failure.getMessage()
                                     : failure.getClass().getSimpleName(), MAX_REMARKS ) ) ;
            run.setStackTrace( shorten( stackTrace( failure ), MAX_STACK_TRACE ) ) ;
        }

        try {
            tx.executeWithoutResult( s -> {
                if( outcome != null ) saveState( run.getJobName(), outcome.state() ) ;
                runRepo.save( run ) ;
            } ) ;
        }
        catch( RuntimeException e ) {
            log.error( "Can't save the result of job {}", run.getJobName(), e ) ;
            run.setResult( JobRun.FAILURE ) ;
            run.setRemarks( "The result couldn't be saved" ) ;
        }
        finally {
            statusFiles.write( run.getJobName(), run,
                               nextRun( props.jobs().get( run.getJobName() ) ), detail ) ;
            current.remove( run.getJobName() ) ;
            running.remove( run.getJobName() ) ;
        }
    }

    /**
     * Apart from saving the result, which must not be lost if this fails. Old
     * runs are looked up first and deleted by ID: a DELETE that searches also
     * touches the rows of jobs that end now, and MariaDB then cancels it.
     */
    private void deleteOldRuns() {
        try {
            Instant before = Instant.now().minus( Duration.ofDays( props.jobHistoryDays() ) ) ;
            List<Long> ids = runRepo.findOld( before ) ;
            if( !ids.isEmpty() ) runRepo.deleteAllByIdInBatch( ids ) ;
        }
        catch( RuntimeException e ) {
            log.warn( "Can't delete old job runs. The next run tries again.", e ) ;
        }
    }

    // ---------------- Stopping -----------------------------------------------

    /** Waits for running jobs, and records those that take too long as failed. */
    void stopJobs() {
        Instant end = Instant.now().plusSeconds( props.jobStopSeconds() ) ;
        if( !running.isEmpty() ) log.info( "Waiting for jobs: {}", running ) ;
        try {
            while( !running.isEmpty() && Instant.now().isBefore( end ) ) Thread.sleep( 50 ) ;
        }
        catch( InterruptedException e ) {
            Thread.currentThread().interrupt() ;
        }
        for( JobRun run : List.copyOf( current.values() ) ) {
            synchronized( run ) {
                if( !JobRun.RUNNING.equals( run.getResult() ) ) continue ;
                log.warn( "Job {} is cut off, since the server stops", run.getJobName() ) ;
                record( run, null, new IllegalStateException( "Cut off: the server stopped before the job had ended" ), Map.of() ) ;
            }
        }
    }

    // ---------------- State --------------------------------------------------

    private JobState loadState( String name ) {
        return new JobState( stateRepo.findByJobName( name )
                .map( e -> mapper.readValue( e.getState(), new TypeReference<Map<String, String>>() {} ) )
                .orElse( Map.of() ) ) ;
    }

    private void saveState( String name, JobState state ) {
        JobStateEntity e = stateRepo.findByJobName( name ).orElseGet( JobStateEntity::new ) ;
        e.setJobName( name ) ;
        e.setState( mapper.writeValueAsString( state.asMap() ) ) ;
        e.setUpdatedAt( Instant.now() ) ;
        stateRepo.save( e ) ;
    }

    private static String shorten( String s, int max ) {
        return s == null || s.length() <= max ? s : s.substring( 0, max ) ;
    }

    private static String stackTrace( Throwable t ) {
        StringWriter out = new StringWriter() ;
        t.printStackTrace( new PrintWriter( out ) ) ;
        return out.toString() ;
    }

    private class Run implements JobContext {

        private final JobRun run ;
        private final JobConfig config ;
        private final Map<String, Object> detail = new LinkedHashMap<>() ;
        private JobState state ;

        Run( JobRun run, JobConfig config ) {
            this.run = run ;
            this.config = config ;
        }

        @Override public String jobName()    { return run.getJobName() ; }
        @Override public Instant startedAt() { return run.getStartedAt() ; }
        @Override public boolean isManual()  { return JobRun.MANUAL.equals( run.getTriggerType() ) ; }

        @Override
        public String data( String key ) {
            return config.data() == null ? null : config.data().get( key ) ;
        }

        @Override
        public String requireData( String key ) {
            String value = data( key ) ;
            if( value == null || value.isBlank() ) {
                throw new IllegalStateException( "Job " + jobName() + " needs data '" + key + "'" ) ;
            }
            return value ;
        }

        @Override
        public void detail( String key, Object value ) {
            detail.put( key, value ) ;
        }

        @Override
        public void checkpoint() {
            saveState( jobName(), state ) ;
        }
    }
}
