package com.sandy.aster.gateway.endpoints.rest.admin.launchpad;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.gateway.endpoints.rest.admin.launchpad.vo.AdminSectionVO;
import com.sandy.aster.gateway.endpoints.rest.admin.launchpad.vo.LinkVO;
import com.sandy.aster.gateway.service.launchpad.LaunchpadService;
import com.sandy.aster.gateway.service.launchpad.LaunchpadService.Arrangement;
import com.sandy.aster.gateway.service.launchpad.LinkService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Order, hidden items and links of the launchpad. For admins only: see GatewayApiInterceptor. */
@RestController
@RequestMapping( "/Admin" )
@RequiredArgsConstructor
public class LaunchpadAdminAPIs {

    private final LaunchpadService launchpad ;
    private final LinkService links ;

    /** Everything, whoever may see it. */
    @GetMapping( "/Launchpad" )
    public ResponseEntity<AR<List<AdminSectionVO>>> getLaunchpad() {
        return AR.success( launchpad.getAll().sections().stream().map( AdminSectionVO::new ).toList() ) ;
    }

    /** Takes every item, in the wanted order. */
    @PutMapping( "/Launchpad" )
    public ResponseEntity<AR<List<AdminSectionVO>>> arrange( @RequestBody List<Arrangement> items ) {
        launchpad.arrange( items ) ;
        return getLaunchpad() ;
    }

    @GetMapping( "/Link" )
    public ResponseEntity<AR<List<LinkVO>>> getLinks() {
        return AR.success( links.getAll().stream().map( LinkVO::new ).toList() ) ;
    }

    @PostMapping( "/Link" )
    public ResponseEntity<AR<LinkVO>> addLink( @RequestBody LinkVO link ) {
        return AR.success( new LinkVO( links.save( link.toLink( null ) ) ) ) ;
    }

    @PutMapping( "/Link/{id}" )
    public ResponseEntity<AR<LinkVO>> changeLink( @PathVariable long id, @RequestBody LinkVO link ) {
        return AR.success( new LinkVO( links.save( link.toLink( id ) ) ) ) ;
    }

    @DeleteMapping( "/Link/{id}" )
    public ResponseEntity<AR<String>> deleteLink( @PathVariable long id ) {
        links.delete( id ) ;
        return AR.success() ;
    }
}
