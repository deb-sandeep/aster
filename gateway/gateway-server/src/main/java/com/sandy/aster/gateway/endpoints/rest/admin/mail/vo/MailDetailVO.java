package com.sandy.aster.gateway.endpoints.rest.admin.mail.vo;

import com.sandy.aster.gateway.service.mail.MailService.AttachmentInfo;
import com.sandy.aster.gateway.service.mail.MailService.MailDetail;

import java.util.List;

/** @param text Null if the content is gone */
public record MailDetailVO( MailVO mail, String text, boolean hasHtml, List<AttachmentInfo> attachments ) {

    public MailDetailVO( MailDetail d ) {
        this( new MailVO( d.mail() ), d.text(), d.hasHtml(), d.attachments() ) ;
    }
}
