package com.sandy.aster.sample.service.note;

import com.sandy.aster.core.alert.Alert;
import com.sandy.aster.core.alert.Alerts;
import com.sandy.aster.core.alert.Severity;
import com.sandy.aster.core.api.ConflictException;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.sample.dao.note.Note;
import com.sandy.aster.sample.dao.note.repo.NoteRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NoteService {

    private static final String BOARD_FULL = "board-full" ;

    private final NoteRepo noteRepo ;
    private final NoteSettings settings ;
    private final Alerts alerts ;

    public List<Note> getNotes() {
        return noteRepo.findAllByOrderByDoneAscIdDesc() ;
    }

    @Transactional
    public Note addNote( String text, String author ) {
        if( noteRepo.countByDoneFalse() >= settings.getMaxOpenNotes() ) {
            alerts.raise( Alert.of( Severity.WARNING, BOARD_FULL, "The board is full" )
                               .withDetail( "Somebody couldn't add a note. Finish some, or raise the limit." )
                               .withLink( "board/" ).withRole( "operator" ) ) ;
            throw new ConflictException( "The limit for open notes is " + settings.getMaxOpenNotes() +
                                         ". Finish one first." ) ;
        }
        Note note = new Note() ;
        note.setText( text.strip() ) ;
        note.setAuthor( author ) ;
        note.setCreatedAt( Instant.now() ) ;
        return noteRepo.save( note ) ;
    }

    /** Does nothing if the note is already done. */
    @Transactional
    public Note markDone( int id ) {
        Note note = noteRepo.findById( id ).orElseThrow(
                () -> new NotFoundException( "Note " + id + " not found" ) ) ;
        if( !note.isDone() ) {
            note.setDone( true ) ;
            note.setDoneAt( Instant.now() ) ;
            alerts.resolve( BOARD_FULL ) ;
        }
        return note ;
    }

    /** @return How many notes were deleted */
    @Transactional
    public int deleteOldNotes() {
        return noteRepo.deleteDoneBefore(
                Instant.now().minus( Duration.ofDays( settings.getKeepDoneDays() ) ) ) ;
    }
}
