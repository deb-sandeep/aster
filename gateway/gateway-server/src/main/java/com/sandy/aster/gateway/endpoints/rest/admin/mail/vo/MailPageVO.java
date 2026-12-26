package com.sandy.aster.gateway.endpoints.rest.admin.mail.vo;

import com.sandy.aster.gateway.dao.mail.Mail;
import org.springframework.data.domain.Page;

import java.util.List;

/**
 * @param senders   All that occur, to filter by
 * @param ready     Whether mails are sent at the moment
 * @param delivered False in development, where mails go nowhere
 */
public record MailPageVO( List<MailVO> mails, int page, int totalPages, long totalMails, List<String> senders,
                          boolean ready, boolean delivered ) {

    public MailPageVO( Page<Mail> p, List<String> senders, boolean ready, boolean delivered ) {
        this( p.getContent().stream().map( MailVO::new ).toList(), p.getNumber(), p.getTotalPages(),
              p.getTotalElements(), senders, ready, delivered ) ;
    }
}
