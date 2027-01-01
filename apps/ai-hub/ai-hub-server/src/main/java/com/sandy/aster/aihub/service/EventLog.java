package com.sandy.aster.aihub.service;

import com.sandy.aster.aihub.dao.EventDao;
import com.sandy.aster.aihub.dao.EventDao.EventChoices;
import com.sandy.aster.aihub.dao.EventDao.EventFilter;
import com.sandy.aster.aihub.dao.EventDao.EventRow;
import com.sandy.aster.aihub.dao.Found;
import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.core.security.AsterUser;
import com.sandy.aster.core.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;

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

    public Found<EventRow> find( EventFilter filter, int offset, int count ) { return dao.find( filter, offset, count ) ; }

    public EventChoices choices() { return dao.choices() ; }

    /** That they were deleted is recorded in turn. */
    public int delete( EventFilter filter ) {
        if( ( filter.ids() == null || filter.ids().isEmpty() ) && filter.maxId() == null ) throw new InvalidRequestException( "Choose what to delete" ) ;
        int count = dao.delete( filter ) ;
        if( count > 0 ) record( "USER_ACTIONS_DELETED", null, count == 1 ? "1 entry" : count + " entries" ) ;
        return count ;
    }

    private static String cut( String s, int max ) { return s == null || s.length() <= max ? s : s.substring( 0, max ) ; }
}
