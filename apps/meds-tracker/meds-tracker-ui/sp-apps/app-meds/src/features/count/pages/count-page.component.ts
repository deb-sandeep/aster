import { DatePipe } from '@angular/common' ;
import { Component, effect, inject, signal } from '@angular/core' ;
import { takeUntilDestroyed } from '@angular/core/rxjs-interop' ;
import { ActivatedRoute, Router, RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { today } from '../../../shared/entities/day' ;
import { BOTTLE_PARTS, infoOf, packName, packText, stockText } from '../../../shared/entities/form' ;
import { Medicine } from '../../../shared/entities/meds' ;
import { CountMode, CountRow, CountStore } from '../state/count.store' ;

/** What is there, or what came: by itself, or with the order in the address. */
@Component( {
  selector: 'count-page',
  imports: [ AlertsDisplayComponent, DatePipe, PageTitleComponent, PageToolbarComponent,
             RouterLink, ToolbarActionComponent ],
  templateUrl: './count-page.component.html',
  styleUrl: './count-page.component.css'
} )
export class CountPageComponent {

  protected store = inject( CountStore ) ;

  private router = inject( Router ) ;

  // Null for a normal count
  protected orderId = signal<number | null>( null ) ;
  protected cameOn = signal( today() ) ;
  protected isSaving = signal( false ) ;

  protected readonly today = today() ;
  protected readonly modes:{ id:CountMode ; label:string }[] = [
    { id: 'ADD', label: 'Add to what is there' },
    { id: 'SET', label: 'Set what is there' },
  ] ;
  protected readonly infoOf = infoOf ;
  protected readonly packName = packName ;
  protected readonly packText = packText ;
  protected readonly stockText = stockText ;
  protected readonly parts = BOTTLE_PARTS ;

  constructor() {
    // The menu leads from an order to the normal count without leaving the page
    inject( ActivatedRoute ).queryParamMap.pipe( takeUntilDestroyed() ).subscribe( params => {
      this.orderId.set( Number( params.get( 'order' ) ) || null ) ;
      this.cameOn.set( today() ) ;
      this.store.load( this.orderId() ) ;
    } ) ;
    effect( () => {
      const order = this.store.order() ;
      // Such as after going back from the page that follows
      if( order && order.state !== 'PLACED' ) {
        this.showOrder() ;
      }
    } ) ;
  }

  protected showOrder() {
    this.router.navigate( [ '/orders' ], {
      queryParams: { order: this.orderId() },
      replaceUrl: true,
    } ) ;
  }

  protected async receive() {
    // A second click would be refused, although the first one worked
    this.isSaving.set( true ) ;
    if( await this.store.receive( this.cameOn() ) ) {
      this.showOrder() ;
    }
    this.isSaving.set( false ) ;
  }

  protected fill( medicine:Medicine, part:number ) {
    this.store.set( medicine, { open: String( medicine.packSize * part ) } ) ;
  }

  /** What the count changes. */
  protected difference( row:CountRow ):string {
    if( this.store.mode() === 'ADD' ) {
      return row.total === null ? 'Nothing added' : 'after adding' ;
    }
    if( row.total === null ) return 'Not counted' ;
    if( !row.medicine.counted ) return 'First count' ;
    const difference = Math.round( ( row.total - row.medicine.left ) * 100 ) / 100 ;
    if( difference === 0 ) return 'As expected' ;
    return Math.abs( difference ) + ( difference > 0 ? ' more' : ' fewer' ) ;
  }

  protected textOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }
}
