package com.sandy.aster.sample.endpoints.rest.board;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.core.security.AsterUser;
import com.sandy.aster.core.security.CurrentUser;
import com.sandy.aster.sample.endpoints.rest.board.vo.NoteVO;
import com.sandy.aster.sample.endpoints.rest.board.vo.reqres.AddNoteReq;
import com.sandy.aster.sample.service.note.NoteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Open to everybody, as app.json says. */
@RestController
@RequestMapping( "/Board/Note" )
@RequiredArgsConstructor
public class NoteAPIs {

    private static final String GUEST = "Guest" ;

    private final NoteService noteService ;
    private final CurrentUser currentUser ;

    @GetMapping
    public ResponseEntity<AR<List<NoteVO>>> getNotes() {
        return AR.success( noteService.getNotes().stream().map( NoteVO::new ).toList() ) ;
    }

    @PostMapping
    public ResponseEntity<AR<NoteVO>> addNote( @Valid @RequestBody AddNoteReq req ) {
        String author = currentUser.get().map( AsterUser::loginName ).orElse( GUEST ) ;
        return AR.success( new NoteVO( noteService.addNote( req.text(), author ) ) ) ;
    }

    @PutMapping( "/{id}/Done" )
    public ResponseEntity<AR<NoteVO>> markDone( @PathVariable int id ) {
        return AR.success( new NoteVO( noteService.markDone( id ) ) ) ;
    }
}
