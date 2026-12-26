package com.sandy.aster.meds.service.person;

import com.sandy.aster.core.api.ConflictException;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.meds.dao.person.Person;
import com.sandy.aster.meds.dao.person.repo.PersonRepo;
import com.sandy.aster.meds.dao.regimen.Regimen;
import com.sandy.aster.meds.dao.regimen.repo.RegimenRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PersonService {

    private final PersonRepo personRepo ;
    private final RegimenRepo regimenRepo ;
    private final Clock clock ;

    public List<Person> getAll() {
        return personRepo.findByArchivedAtIsNullOrderByName() ;
    }

    public Person get( long id ) {
        return personRepo.findById( id ).filter( p -> p.getArchivedAt() == null )
                .orElseThrow( () -> new NotFoundException( "Person " + id + " not found" ) ) ;
    }

    /** Also removed ones. */
    public Map<Long, String> getNames() {
        return personRepo.findAll().stream().collect( Collectors.toMap( Person::getId, Person::getName ) ) ;
    }

    @Transactional
    public Person add( String name ) {
        return save( new Person(), name ) ;
    }

    @Transactional
    public Person rename( long id, String name ) {
        return save( get( id ), name ) ;
    }

    private Person save( Person person, String name ) {
        String clean = name.strip() ;
        if( getAll().stream().anyMatch( p -> !p.getId().equals( person.getId() ) && p.getName().equalsIgnoreCase( clean ) ) ) {
            throw new ConflictException( clean + " is already there" ) ;
        }
        person.setName( clean ) ;
        return personRepo.save( person ) ;
    }

    @Transactional
    public void remove( long id ) {
        Person person = get( id ) ;
        List<Regimen> regimens = regimenRepo.findByPersonIdOrderByStartDateDesc( id ) ;
        LocalDate today = LocalDate.now( clock ) ;
        if( regimens.stream().anyMatch( r -> r.isCurrentOrLater( today ) ) ) {
            throw new ConflictException( person.getName() + " still takes medicines. Stop them first." ) ;
        }
        if( regimens.isEmpty() ) personRepo.delete( person ) ;
        else person.setArchivedAt( clock.instant() ) ;
    }
}
