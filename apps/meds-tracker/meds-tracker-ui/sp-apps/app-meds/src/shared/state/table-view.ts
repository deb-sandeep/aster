import { computed, signal, untracked } from '@angular/core' ;

export type CellValue = string | number | null ;

/** Sorted by its value, and filtered by its text or, with < or >, by its number. */
export interface Column<T> {
  value:( row:T ) => CellValue ;
  // As the page shows it. If it is left out, the value
  text?:( row:T ) => string ;
}

export interface Sorting {
  column:string ;
  isDown:boolean ;
}

// Nothing that is empty comes first, whatever the direction
function compare( a:CellValue, b:CellValue, isDown:boolean ):number {
  if( a === null || b === null ) return a === b ? 0 : a === null ? 1 : -1 ;
  const order = typeof a === 'number' && typeof b === 'number'
    ? a - b : String( a ).localeCompare( String( b ), 'en', { numeric: true } ) ;
  return isDown ? -order : order ;
}

function matches( value:CellValue, text:string, filter:string ):boolean {
  if( !/^[<>=]/.test( filter ) ) return text.toLowerCase().includes( filter.toLowerCase() ) ;
  const [ , operator, number ] = /^(<=|>=|<|>|=)\s*(\d+\.?\d*)$/.exec( filter ) ?? [] ;
  // Not typed to its end yet
  if( !operator ) return true ;
  if( typeof value !== 'number' ) return false ;
  switch( operator ) {
    case '<': return value < +number ;
    case '<=': return value <= +number ;
    case '>': return value > +number ;
    case '>=': return value >= +number ;
    default: return value === +number ;
  }
}

/**
 * The rows of a table as the user sorted and filtered them.
 *
 * Rows stay where they are while only their values change, or one would jump
 * away from under the button that changes it.
 */
export class TableView<T> {

  readonly sorting = signal<Sorting | null>( null ) ;
  readonly filters = signal<Record<string, string>>( {} ) ;

  readonly isFiltered = computed( () => Object.values( this.filters() ).some( f => f !== '' ) ) ;

  // Changes only if rows come, go or arrive in another order
  private ids = computed( () => this.source().map( this.idOf ).join() ) ;

  private shownIds = computed( () => {
    this.ids() ;
    const sorting = this.sorting() ;
    const filters = Object.entries( this.filters() ).filter( ( [ , f ] ) => f !== '' ) ;
    const condition = this.condition() ;
    return untracked( () => {
      const rows = this.source().filter( row => condition( row ) && filters.every( ( [ name, filter ] ) => {
        const value = this.columns[ name ].value( row ) ;
        return matches( value, this.columns[ name ].text?.( row ) ?? String( value ?? '' ), filter ) ;
      } ) ) ;
      if( sorting ) {
        const valueOf = this.columns[ sorting.column ].value ;
        rows.sort( ( a, b ) => compare( valueOf( a ), valueOf( b ), sorting.isDown ) ) ;
      }
      return rows.map( this.idOf ) ;
    } ) ;
  } ) ;

  readonly rows = computed<T[]>( () => {
    const byId = new Map( this.source().map( row => [ this.idOf( row ), row ] ) ) ;
    return this.shownIds().map( id => byId.get( id )! ) ;
  } ) ;

  constructor( private source:() => T[],
               private idOf:( row:T ) => number,
               private columns:Record<string, Column<T>>,
               // For an option of the page that hides rows, beside the filters. Returns
               // the test for a row, and may read signals to choose it
               private condition:() => ( row:T ) => boolean = () => () => true ) {}

  /** Up, then down, and then as it was. */
  toggleSort( column:string ) {
    this.sorting.update( s => {
      if( s?.column !== column ) {
        return {
          column,
          isDown: false,
        } ;
      }
      return s.isDown ? null : { ...s, isDown: true } ;
    } ) ;
  }

  setFilter( column:string, filter:string ) {
    this.filters.update( f => ( { ...f, [ column ]: filter.trim() } ) ) ;
  }
}
