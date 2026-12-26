package com.sandy.aster.homebackup.service.screenshot;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.nio.file.Path;
import java.time.LocalTime;

/**
 * @param archive        Null if there are no screenshots. Enough to show them
 * @param sshHost        Alias in ~/.ssh/config of the machine that makes them
 * @param sourceFolder   Folder there, relative to the user's home folder
 * @param deleteAtSource Whether images are deleted there once they are filed here
 * @param quietFrom      With quietTo, the time of day without new images. It doesn't count towards
 *                       the age of the newest one. Null if there are always new ones
 */
@ConfigurationProperties( "home-backup.screenshots" )
public record ScreenshotProperties( Path archive, String sshHost, String sourceFolder,
                                    @DefaultValue( "false" ) boolean deleteAtSource,
                                    LocalTime quietFrom, LocalTime quietTo ) {

    public ScreenshotProperties {
        if( sourceFolder != null && !sourceFolder.matches( "[A-Za-z0-9._/-]+" ) ) {
            throw new IllegalArgumentException(
                    "home-backup.screenshots.source-folder can't have spaces or special characters" ) ;
        }
        if( ( quietFrom == null ) != ( quietTo == null ) ) {
            throw new IllegalArgumentException(
                    "home-backup.screenshots needs both quiet-from and quiet-to, or neither" ) ;
        }
    }

    public boolean isConfigured() {
        return archive != null ;
    }
}
