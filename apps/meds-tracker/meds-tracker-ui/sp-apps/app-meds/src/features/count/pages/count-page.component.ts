import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit } from '@angular/core' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { amountText, infoOf, packName } from '../../../shared/entities/form' ;
import { Medicine } from '../../../shared/entities/meds' ;
import { CountRow, CountStore } from '../state/count.store' ;

@Component( {
  selector: 'count-page',
  imports: [ AlertsDisplayComponent, DatePipe, PageTitleComponent, PageToolbarComponent,
             ToolbarActionComponent ],
  templateUrl: './count-page.component.html',
  styleUrl: './count-page.component.css'
} )
export class CountPageComponent implements OnInit {

  protected store = inject( CountStore ) ;

  protected readonly today = new Date() ;
  protected readonly amountText = amountText ;
  protected readonly infoOf = infoOf ;
  protected readonly packName = packName ;
  protected readonly parts = [
    { label: '¼', part: 0.25 },
    { label: '½', part: 0.5 },
    { label: '¾', part: 0.75 },
  ] ;

  ngOnInit() {
    this.store.load() ;
  }

  protected fill( medicine:Medicine, part:number ) {
    this.store.set( medicine, { open: String( medicine.packSize * part ) } ) ;
  }

  /** What the count changes. */
  protected difference( row:CountRow ):string {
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
