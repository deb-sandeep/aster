import { Component, computed, ElementRef, input, signal, viewChild } from '@angular/core' ;
import { TableView } from '../state/table-view' ;

/** The heading of a column: a click sorts by it, and the funnel opens its filter. */
@Component( {
  selector: 'th[column]',
  templateUrl: './column-head.component.html',
  styleUrl: './column-head.component.css',
  host: {
    '[attr.aria-sort]': 'direction()',
  }
} )
export class ColumnHeadComponent {

  // Its rows don't matter here
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  table = input.required<TableView<any>>() ;
  column = input.required<string>() ;
  label = input.required<string>() ;

  private field = viewChild<ElementRef<HTMLInputElement>>( 'field' ) ;

  protected isOpen = signal( false ) ;
  protected filter = computed( () => this.table().filters()[ this.column() ] ?? '' ) ;

  protected direction = computed( () => {
    const sorting = this.table().sorting() ;
    if( sorting?.column !== this.column() ) return null ;
    return sorting.isDown ? 'descending' : 'ascending' ;
  } ) ;

  // Closing it also takes the filter away, so that none is forgotten
  protected toggleFilter() {
    this.table().setFilter( this.column(), '' ) ;
    this.isOpen.update( o => !o ) ;
    if( this.isOpen() ) {
      setTimeout( () => this.field()?.nativeElement.focus() ) ;
    }
  }

  protected setFilter( event:Event ) {
    this.table().setFilter( this.column(), ( event.target as HTMLInputElement ).value ) ;
  }
}
