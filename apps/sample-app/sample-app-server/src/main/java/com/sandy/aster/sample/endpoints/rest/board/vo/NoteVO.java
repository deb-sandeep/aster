package com.sandy.aster.sample.endpoints.rest.board.vo;

import com.sandy.aster.sample.dao.note.Note;

import java.time.Instant;

/** @param doneAt Null until the note is done */
public record NoteVO( int id, String text, String author, boolean done,
                      Instant createdAt, Instant doneAt ) {

    public NoteVO( Note note ) {
        this( note.getId(), note.getText(), note.getAuthor(), note.isDone(),
              note.getCreatedAt(), note.getDoneAt() ) ;
    }
}
