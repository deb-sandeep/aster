import { Component, inject, OnInit, signal } from '@angular/core' ;
import { Router, RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, choiceColumn, ColumnHeaderComponent, numberColumn,
         PageTitleComponent, TableView, textColumn } from '@aster/client-core' ;
import { Field, FormDialogComponent, FormValue } from '../../../shared/components/form-dialog.component' ;
import { Application } from '../../../shared/entities/hub' ;
import { dollars, TIER_NAMES } from '../../../shared/entities/words' ;
import { BOUNDS_FIELDS, boundsToForm, formToBounds, NEW_APPLICATION, NEW_BOUNDS } from '../entities' ;
import { ApplicationsStore } from '../state/applications.store' ;

/** Who may use the hub. */
@Component( {
  selector: 'applications-page',
  imports: [ AlertsDisplayComponent, ColumnHeaderComponent, FormDialogComponent, PageTitleComponent, RouterLink ],
  templateUrl: './applications-page.component.html'
} )
export class ApplicationsPageComponent implements OnInit {

  protected store = inject( ApplicationsStore ) ;
  private router = inject( Router ) ;

  protected isAdding = signal( false ) ;
  protected table = new TableView<Application>( () => this.store.apps(), {
    name: textColumn( a => a.name ),
    state: choiceColumn( a => a.problems.length > 0 ? 'Problems' : a.enabled ? 'In use' : 'Off' ),
    tiers: textColumn( a => this.tiersOf( a ) ),
    roots: textColumn( a => this.rootsOf( a ) ),
    today: numberColumn( a => a.budget.spentToday, 'dollars' ),
    month: numberColumn( a => a.budget.spentThisMonth, 'dollars' ),
  } ) ;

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

  protected rootsOf( app:Application ):string {
    return Object.keys( app.setup.roots ).sort().join( ', ' ) ;
  }

  protected add = async( value:FormValue ) => {
    const id = await this.store.add( String( value[ 'name' ] ), formToBounds( value, null ) ) ;
    // Not awaited, so that the dialog closes before its page is gone
    void this.router.navigate( [ '/applications', id ], { info: NEW_APPLICATION } ) ;
  } ;
}
