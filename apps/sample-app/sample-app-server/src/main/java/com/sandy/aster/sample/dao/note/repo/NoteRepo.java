package com.sandy.aster.sample.dao.note.repo;

import com.sandy.aster.sample.dao.note.Note;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface NoteRepo extends JpaRepository<Note, Integer> {

    /** Open notes first, and the newest first in each part. */
    List<Note> findAllByOrderByDoneAscIdDesc() ;

    long countByDoneFalse() ;

    @Modifying
    @Query( "DELETE FROM Note n WHERE n.done = true AND n.doneAt < :time" )
    int deleteDoneBefore( Instant time ) ;
}
