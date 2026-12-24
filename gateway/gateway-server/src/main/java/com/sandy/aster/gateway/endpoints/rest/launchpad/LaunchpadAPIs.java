package com.sandy.aster.gateway.endpoints.rest.launchpad;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.gateway.endpoints.rest.launchpad.vo.SectionVO;
import com.sandy.aster.gateway.service.launchpad.LaunchpadService;
import com.sandy.aster.gateway.service.session.SessionUsers;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping( "/Launchpad" )
@RequiredArgsConstructor
public class LaunchpadAPIs {

    private final LaunchpadService launchpad ;
    private final SessionUsers sessionUsers ;

    @GetMapping
    public ResponseEntity<AR<List<SectionVO>>> getSections( HttpServletRequest request ) {
        return AR.success( launchpad.getTiles( sessionUsers.get( request ).orElse( null ) )
                .entrySet().stream()
                .map( e -> SectionVO.of( e.getKey(), e.getValue() ) )
                .toList() ) ;
    }
}
