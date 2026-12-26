import { Component, inject, OnInit, signal } from '@angular/core' ;
import { Router, RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent } from '@aster/client-core' ;
import { daysOf, doseText } from '../../../shared/entities/dose' ;
import { Person, Regimen } from '../../../shared/entities/meds' ;
import { PeopleStore } from '../state/people.store' ;

@Component( {
  selector: 'people-page',
  imports: [ AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent, RouterLink ],
  templateUrl: './people-page.component.html',
  styleUrl: './people.css'
} )
export class PeoplePageComponent implements OnInit {

  protected store = inject( PeopleStore ) ;
  private router = inject( Router ) ;

  protected newName = signal( '' ) ;

  protected readonly doseText = doseText ;
  protected readonly daysOf = daysOf ;

  ngOnInit() {
    this.store.load() ;
  }

  protected current( person:Person ):Regimen[] {
    return person.regimens.filter( r => r.current ) ;
  }

  protected async add( event:Event ) {
    // The browser would send the form itself
    event.preventDefault() ;
    if( !this.newName().trim() ) return ;
    const person = await this.store.add( this.newName() ) ;
    if( person ) {
      this.router.navigate( [ '/people', person.id ] ) ;
    }
  }

  protected textOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }
}
