package com.sandy.aster.homebackup.service.command;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Full paths, since launchd gives the server no PATH to search. */
@ConfigurationProperties( "home-backup.programs" )
public record ProgramPaths( @DefaultValue( "/opt/homebrew/bin/mariadb" ) String mariadb,
                            @DefaultValue( "/opt/homebrew/bin/mariadb-dump" ) String mariadbDump,
                            @DefaultValue( "/opt/homebrew/bin/restic" ) String restic,
                            @DefaultValue( "/usr/bin/rsync" ) String rsync,
                            @DefaultValue( "/usr/bin/ssh" ) String ssh ) {}
