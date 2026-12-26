package com.sandy.aster.core.mail.internal;

import com.sandy.aster.core.AsterProperties;
import com.sandy.aster.core.mail.Mails;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.ObjectMapper;

@AutoConfiguration
public class MailAutoConfiguration {

    @Bean
    Mails asterMails( AsterProperties aster, ObjectMapper mapper ) {
        return new MailFolders( aster.home().resolve( "mail" ).resolve( aster.appId() ), mapper ) ;
    }
}
