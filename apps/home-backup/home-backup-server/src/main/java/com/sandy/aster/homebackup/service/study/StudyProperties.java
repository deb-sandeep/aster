package com.sandy.aster.homebackup.service.study;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param database One of the databases that are backed up. It has the study sessions */
@ConfigurationProperties( "home-backup.study" )
public record StudyProperties( String database ) {}
