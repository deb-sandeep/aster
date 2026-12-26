package com.sandy.aster.meds.dao.person.repo;

import com.sandy.aster.meds.dao.person.Person;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PersonRepo extends JpaRepository<Person, Long> {

    List<Person> findByArchivedAtIsNullOrderByName() ;
}
