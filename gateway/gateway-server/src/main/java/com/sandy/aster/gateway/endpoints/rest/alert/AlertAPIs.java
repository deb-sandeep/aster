package com.sandy.aster.gateway.endpoints.rest.alert;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.core.api.NotLoggedInException;
import com.sandy.aster.gateway.endpoints.rest.alert.vo.AlertPageVO;
import com.sandy.aster.gateway.service.alert.AlertService;
import com.sandy.aster.gateway.service.alert.AlertService.AlertFilter;
import com.sandy.aster.gateway.service.alert.AlertService.Count;
import com.sandy.aster.gateway.service.registry.AppRegistry;
import com.sandy.aster.gateway.service.session.GatewayUser;
import com.sandy.aster.gateway.service.session.SessionUsers;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The alerts that the user may see. */
@RestController
@RequestMapping( "/Alert" )
@RequiredArgsConstructor
public class AlertAPIs {

    private final AlertService alerts ;
    private final AppRegistry registry ;
    private final SessionUsers sessionUsers ;

    @GetMapping
    public ResponseEntity<AR<AlertPageVO>> search( AlertFilter filter,
                                                   @RequestParam( defaultValue = "0" ) int page,
                                                   @RequestParam( defaultValue = "50" ) int size,
                                                   HttpServletRequest request ) {
        GatewayUser user = userOf( request ) ;
        return AR.success( new AlertPageVO( alerts.search( user, filter, page, size ), alerts.getApps( user ), this::nameOf ) ) ;
    }

    /** For the header of every page. Null for a guest, who isn't sent to the login because of it. */
    @GetMapping( "/Count" )
    public ResponseEntity<AR<Count>> count( HttpServletRequest request ) {
        return AR.success( sessionUsers.get( request ).map( alerts::count ).orElse( null ) ) ;
    }

    @PutMapping( "/{id}/Read/{read}" )
    public ResponseEntity<AR<Void>> setRead( @PathVariable long id, @PathVariable boolean read, HttpServletRequest request ) {
        alerts.setRead( userOf( request ), id, read ) ;
        return AR.success( null ) ;
    }

    @PutMapping( "/{id}/Pinned/{pinned}" )
    public ResponseEntity<AR<Void>> setPinned( @PathVariable long id, @PathVariable boolean pinned, HttpServletRequest request ) {
        alerts.setPinned( userOf( request ), id, pinned ) ;
        return AR.success( null ) ;
    }

    /** Marks everything as read, except what is newer than upTo. */
    @PutMapping( "/Read" )
    public ResponseEntity<AR<Void>> setAllRead( @RequestParam long upTo, HttpServletRequest request ) {
        alerts.setAllRead( userOf( request ), upTo ) ;
        return AR.success( null ) ;
    }

    private GatewayUser userOf( HttpServletRequest request ) {
        return sessionUsers.get( request ).orElseThrow( NotLoggedInException::new ) ;
    }

    private String nameOf( String appId ) {
        return registry.find( appId ).map( a -> a.manifest().name() ).orElse( appId ) ;
    }
}
