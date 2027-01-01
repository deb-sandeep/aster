import { KeyValuePipe } from '@angular/common' ;
import { Component, inject, OnInit, signal } from '@angular/core' ;
import { Router, RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent } from '@aster/client-core' ;
import { Field, FormDialogComponent, FormValue } from '../../../shared/components/form-dialog.component' ;
import { Application } from '../../../shared/entities/hub' ;
import { dollars, TIER_NAMES } from '../../../shared/entities/words' ;
import { BOUNDS_FIELDS, boundsToForm, formToBounds, NEW_BOUNDS } from '../entities' ;
import { ApplicationsStore } from '../state/applications.store' ;

/** Who may use the hub. */
@Component( {
  selector: 'applications-page',
  imports: [ AlertsDisplayComponent, FormDialogComponent, KeyValuePipe, PageTitleComponent, RouterLink ],
  templateUrl: './applications-page.component.html'
} )
export class ApplicationsPageComponent implements OnInit {

  protected store = inject( ApplicationsStore ) ;
  private router = inject( Router ) ;

  protected isAdding = signal( false ) ;

  protected readonly dollars = dollars ;
  protected readonly newValue = boundsToForm( NEW_BOUNDS ) ;
  protected readonly fields:Field[] = [
    {
      name: 'name',
      label: 'Name',
      type: 'text',
      required: true,
    },
    ...BOUNDS_FIELDS,
  ] ;

  ngOnInit() {
    this.store.load() ;
  }

  protected tiersOf( app:Application ):string {
    return app.bounds.tiers.map( t => TIER_NAMES[ t ] ).join( ', ' ) ;
  }

  protected add = async( value:FormValue ) => {
    const id = await this.store.add( String( value[ 'name' ] ), formToBounds( value, null ) ) ;
    await this.router.navigate( [ '/applications', id ] ) ;
  } ;
}
