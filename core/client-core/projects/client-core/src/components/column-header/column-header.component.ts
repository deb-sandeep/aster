import { Component, computed, ElementRef, HostListener, input, viewChild } from '@angular/core' ;
import { ColumnFilter, TableHead } from './table-view' ;

const PANEL_WIDTH = 240 ;
const MARGIN = 8 ;
// Opens upwards if there is less room than this below it
const MIN_ROOM = 260 ;

let lastId = 0 ;

/** The header of a column that can be sorted and filtered: th column="name" label="Name" [table]="table". */
@Component( {
  selector: 'th[column]',
  templateUrl: './column-header.component.html',
  styleUrl: './column-header.component.css',
  host: {
    '[attr.aria-sort]': 'ariaSort()',
  }
} )
export class ColumnHeaderComponent {

  column = input.required<string>() ;
  // Only its columns depend on the type of the rows
  table = input.required<TableHead<any>>() ;
  label = input.required<string>() ;

  protected readonly id = `column-filter-${++lastId}` ;

  protected definition = computed( () => this.table().columns[ this.column() ] ) ;
  protected filter = computed<ColumnFilter>( () => this.table().filters()[ this.column() ] ?? {} ) ;
  protected isFiltered = computed( () => this.column() in this.table().filters() ) ;
  protected direction = computed( () => {
    const sort = this.table().sort() ;
    return sort?.column !== this.column() ? null : sort.descending ? 'descending' : 'ascending' ;
  } ) ;
  protected ariaSort = computed( () => this.direction() ?? 'none' ) ;

  private opener = viewChild.required<ElementRef<HTMLElement>>( 'opener' ) ;
  private panel = viewChild.required<ElementRef<HTMLElement>>( 'panel' ) ;

  // It is above everything, and so doesn't follow the table
  @HostListener( 'window:resize' )
  protected close() {
    this.panel().nativeElement.hidePopover() ;
  }

  protected place( event:Event ) {
    if( ( event as ToggleEvent ).newState !== 'open' ) return ;
    const at = this.opener().nativeElement.getBoundingClientRect() ;
    const style = this.panel().nativeElement.style ;
    const isBelow = innerHeight - at.bottom >= MIN_ROOM || at.top < innerHeight - at.bottom ;
    style.left = `${Math.max( MARGIN, Math.min( at.left, innerWidth - PANEL_WIDTH - MARGIN ) )}px` ;
    style.top = isBelow ? `${at.bottom + 4}px` : 'auto' ;
    style.bottom = isBelow ? 'auto' : `${innerHeight - at.top + 4}px` ;
    style.maxHeight = `${( isBelow ? innerHeight - at.bottom : at.top ) - MARGIN - 4}px` ;
  }

  protected focusFirst( event:Event ) {
    if( ( event as ToggleEvent ).newState !== 'open' ) return ;
    this.panel().nativeElement.querySelector<HTMLElement>( 'input' )?.focus() ;
  }

  protected change( values:ColumnFilter ) {
    this.table().setFilter( this.column(), { ...this.filter(), ...values } ) ;
  }

  protected choose( id:string, isChosen:boolean ) {
    const others = ( this.filter().choices ?? [] ).filter( c => c !== id ) ;
    this.change( { choices: isChosen ? [ ...others, id ] : others } ) ;
  }

  // On a button, Enter has to press it
  protected closeFromInput( event:Event ) {
    if( !( event.target instanceof HTMLInputElement ) ) return ;
    // The focus goes back to the opener, which the same key would press
    event.preventDefault() ;
    this.close() ;
  }

  protected textOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }

  protected isChecked( event:Event ):boolean {
    return ( event.target as HTMLInputElement ).checked ;
  }

  protected clear() {
    this.table().setFilter( this.column(), {} ) ;
    this.close() ;
  }
}
