import { computed, Signal, signal } from '@angular/core' ;

export type CellValue = string | number | null | undefined ;

export interface ColumnChoice {
  id:string ;
  label:string ;
}

/** How a column is sorted and filtered. Make it with one of the functions below. */
export interface Column<T> {
  kind:'text' | 'choice' | 'number' | 'date' ;
  value:( row:T ) => CellValue ;
  // What a text filter searches, if that isn't the value
  text?:( row:T ) => string ;
  labelOf?:( value:string ) => string ;
  // What is typed times this is the value, such as 1000 for seconds
  scale?:number ;
  unit?:string ;
}

export type Columns<T> = Record<string, Column<T>> ;

export interface ColumnSort {
  column:string ;
  descending:boolean ;
}

/** What was entered for a column. Only the fields of its kind are used. */
export interface ColumnFilter {
  text?:string ;
  choices?:string[] ;
  from?:string ;
  to?:string ;
}

/** For texts. The filter finds any part of them. */
export function textColumn<T>( value:( row:T ) => CellValue, searched?:( row:T ) => string ):Column<T> {
  return {
    kind: 'text',
    value,
    text: searched,
  } ;
}

/** For a few different values, which the filter lists. */
export function choiceColumn<T>( value:( row:T ) => CellValue, labelOf?:( value:string ) => string ):Column<T> {
  return {
    kind: 'choice',
    value,
    labelOf,
  } ;
}

export function numberColumn<T>( value:( row:T ) => CellValue, unit = '', scale = 1 ):Column<T> {
  return {
    kind: 'number',
    value,
    unit,
    scale,
  } ;
}

/** For ISO times. The filter takes days of the browser. */
export function dateColumn<T>( value:( row:T ) => CellValue ):Column<T> {
  return {
    kind: 'date',
    value,
  } ;
}

export function numberOf( entered:string | undefined, scale = 1 ):number | null {
  return entered ? Number( entered ) * scale : null ;
}

/** The first moment of a day, or of the one after it. */
export function startOf( day:string | undefined, daysLater = 0 ):Date | null {
  if( !day ) return null ;
  const start = new Date( `${day}T00:00:00` ) ;
  start.setDate( start.getDate() + daysLater ) ;
  return start ;
}

/** What the headers of a table show and change. */
export abstract class TableHead<T> {

  readonly sort = signal<ColumnSort | null>( null ) ;
  readonly filters = signal<Record<string, ColumnFilter>>( {} ) ;
  readonly isFiltered = computed( () => Object.keys( this.filters() ).length > 0 ) ;

  protected constructor( readonly columns:Columns<T> ) {}

  abstract choicesOf( column:string ):ColumnChoice[] ;

  /** Ascending, then descending, then the original order. */
  toggleSort( column:string ) {
    this.sort.update( s => {
      if( s?.column !== column ) return { column, descending: false } ;
      return s.descending ? null : { column, descending: true } ;
    } ) ;
    this.changed() ;
  }

  setFilter( column:string, filter:ColumnFilter ) {
    const isEmpty = !filter.text?.trim() && !filter.choices?.length && !filter.from && !filter.to ;
    this.filters.update( ( { [ column ]: _, ...others } ) => isEmpty ? others : { ...others, [ column ]: filter } ) ;
    this.changed() ;
  }

  clearFilters() {
    this.filters.set( {} ) ;
    this.changed() ;
  }

  protected changed() {}
}

const SEARCH_DELAY_MS = 300 ;

/** For rows that come in pages: the server has to sort and filter them. */
export class SearchHead<T> extends TableHead<T> {

  private timer?:ReturnType<typeof setTimeout> ;

  /**
   * @param choices What the filters list, for each column of the kind 'choice'
   * @param search  Loads the first page, soon after the last change
   */
  constructor( columns:Columns<T>,
               private choices:Record<string, () => ColumnChoice[]>,
               private search:() => void ) {
    super( columns ) ;
  }

  choicesOf( column:string ):ColumnChoice[] {
    return this.choices[ column ]?.() ?? [] ;
  }

  /** A search that is waiting isn't made. */
  close() {
    clearTimeout( this.timer ) ;
  }

  protected override changed() {
    clearTimeout( this.timer ) ;
    this.timer = setTimeout( () => this.search(), SEARCH_DELAY_MS ) ;
  }
}

/** Sorts and filters rows that are all in the browser. */
export class TableView<T> extends TableHead<T> {

  readonly rows:Signal<T[]> = computed( () => {
    const filters = Object.entries( this.filters() ) ;
    const rows = this.source().filter( row => filters.every( ( [ c, f ] ) => matches( this.columns[ c ], f, row ) ) ) ;
    const sort = this.sort() ;
    if( sort === null ) return rows ;
    const { value } = this.columns[ sort.column ] ;
    return rows.sort( ( a, b ) => compare( value( a ), value( b ), sort.descending ) ) ;
  } ) ;

  constructor( private source:() => T[], columns:Columns<T> ) {
    super( columns ) ;
  }

  choicesOf( column:string ):ColumnChoice[] {
    const { value, labelOf } = this.columns[ column ] ;
    const values = this.source().map( value ).filter( v => !isEmpty( v ) ).map( String ) ;
    // One that is chosen stays, so that it can be cleared
    const chosen = this.filters()[ column ]?.choices ?? [] ;
    return [ ...new Set( [ ...values, ...chosen ] ) ]
      .map( id => ( {
        id,
        label: labelOf?.( id ) ?? id,
      } ) )
      .sort( ( a, b ) => compareTexts( a.label, b.label ) ) ;
  }
}

function isEmpty( value:CellValue ):value is null | undefined | '' {
  return value === null || value === undefined || value === '' ;
}

function compareTexts( a:string, b:string ):number {
  return a.localeCompare( b, 'en', { numeric: true, sensitivity: 'base' } ) ;
}

// Empty ones come last in both directions
function compare( a:CellValue, b:CellValue, descending:boolean ):number {
  if( isEmpty( a ) || isEmpty( b ) ) return Number( isEmpty( a ) ) - Number( isEmpty( b ) ) ;
  const order = typeof a === 'number' && typeof b === 'number' ? a - b : compareTexts( String( a ), String( b ) ) ;
  return descending ? -order : order ;
}

function matches<T>( column:Column<T>, filter:ColumnFilter, row:T ):boolean {
  const value = column.value( row ) ;
  switch( column.kind ) {
    case 'text': {
      const searched = column.text?.( row ) ?? String( value ?? '' ) ;
      return searched.toLowerCase().includes( ( filter.text ?? '' ).trim().toLowerCase() ) ;
    }
    case 'choice':
      return filter.choices!.includes( String( value ) ) ;
    case 'number':
      return isWithin( value as number | null, numberOf( filter.from, column.scale ), numberOf( filter.to, column.scale ) ) ;
    case 'date': {
      const end = startOf( filter.to, 1 ) ;
      return isWithin( isEmpty( value ) ? null : Date.parse( String( value ) ),
                       startOf( filter.from )?.getTime() ?? null, end ? end.getTime() - 1 : null ) ;
    }
  }
}

function isWithin( value:number | null | undefined, from:number | null, to:number | null ):boolean {
  return value !== null && value !== undefined && ( from === null || value >= from ) && ( to === null || value <= to ) ;
}
