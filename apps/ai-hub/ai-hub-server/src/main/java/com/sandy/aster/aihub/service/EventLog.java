package com.sandy.aster.aihub.service;

import com.sandy.aster.aihub.dao.EventDao;
import com.sandy.aster.aihub.dao.EventDao.EventRow;
import com.sandy.aster.core.security.AsterUser;
import com.sandy.aster.core.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.List;

/** Records what people change or look at. */
@Service
@RequiredArgsConstructor
public class EventLog {

    private final EventDao dao ;
    private final CurrentUser user ;
    private final Clock clock ;

    public void record( String action, String target, String detail ) {
        dao.insert( clock.instant(), userName(), action, cut( target, 255 ), cut( detail, 1000 ) ) ;
    }

    public String userName() { return user.get().map( AsterUser::loginName ).orElse( "hub" ) ; }

    public List<EventRow> latest() { return dao.latest( 300 ) ; }

    private static String cut( String s, int max ) { return s == null || s.length() <= max ? s : s.substring( 0, max ) ; }
}
