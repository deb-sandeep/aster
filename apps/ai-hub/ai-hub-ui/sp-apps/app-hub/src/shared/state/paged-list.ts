import { computed, signal } from '@angular/core' ;
import { ColumnChoice, Columns, SearchHead } from '@aster/client-core' ;
import { Found } from '../entities/hub' ;

const PAGE = 50 ;
const SEARCH_DELAY_MS = 300 ;

/** What the server is asked. Each list adds the filters of its columns. */
export interface ListQuery {
  search?:string ;
  sort?:string ;
  descending?:boolean ;
  offset:number ;
  count:number ;
}

interface ListOptions<T> {
  columns:Columns<T> ;
  choices:Record<string, () => ColumnChoice[]> ;
  // Null if it failed
  fetch:( query:ListQuery ) => Promise<Found<T> | null> ;
  canDelete?:( row:T ) => boolean ;
}

/** A list that the server searches, sorts and sends in pages. Rows can be selected on the page that is shown. */
export class PagedList<T extends { id:number }> {

  readonly table:SearchHead<T> ;
  readonly search = signal( '' ) ;
  readonly page = signal( 0 ) ;
  readonly isLoading = signal( false ) ;
  readonly selected = signal<ReadonlySet<number>>( new Set() ) ;
  private found = signal<Found<T>>( { rows: [], total: 0, lastId: 0 } ) ;

  readonly rows = computed( () => this.found().rows ) ;
  readonly total = computed( () => this.found().total ) ;
  readonly lastId = computed( () => this.found().lastId ) ;
  readonly pages = computed( () => Math.max( 1, Math.ceil( this.total() / PAGE ) ) ) ;
  readonly firstRow = computed( () => this.page() * PAGE + 1 ) ;
  readonly lastRow = computed( () => this.page() * PAGE + this.rows().length ) ;
  readonly isFiltered = computed( () => this.search().trim() !== '' || this.table.isFiltered() ) ;

  private deletable = computed( () => this.rows().filter( r => this.canDelete( r ) ).map( r => r.id ) ) ;
  readonly canSelect = computed( () => this.deletable().length > 0 ) ;
  readonly allSelected = computed( () => this.canSelect() && this.deletable().every( id => this.selected().has( id ) ) ) ;

  private latest = 0 ;
  private timer:ReturnType<typeof setTimeout> | undefined ;

  constructor( private options:ListOptions<T> ) {
    this.table = new SearchHead( options.columns, options.choices, () => this.load( 0 ) ) ;
  }

  canDelete( row:T ):boolean {
    return this.options.canDelete?.( row ) ?? true ;
  }

  async load( page = this.page() ):Promise<void> {
    const request = ++this.latest ;
    this.isLoading.set( true ) ;
    const found = await this.options.fetch( {
      search: this.search().trim(),
      sort: this.table.sort()?.column.toUpperCase(),
      descending: this.table.sort()?.descending,
      offset: page * PAGE,
      count: PAGE,
    } ) ;
    // Something else was asked for in the meantime
    if( request !== this.latest ) return ;
    this.isLoading.set( false ) ;
    if( found === null ) return ;
    // The last page is gone, such as after deleting
    if( found.rows.length === 0 && found.total > 0 ) return this.load( Math.ceil( found.total / PAGE ) - 1 ) ;
    this.page.set( page ) ;
    this.found.set( found ) ;
    this.selected.set( new Set() ) ;
  }

  /** Searches soon after the last key. */
  setSearch( text:string ) {
    this.search.set( text ) ;
    clearTimeout( this.timer ) ;
    this.timer = setTimeout( () => this.load( 0 ), SEARCH_DELAY_MS ) ;
  }

  showAll() {
    this.search.set( '' ) ;
    this.table.clearFilters() ;
  }

  toggle( id:number ) {
    this.selected.update( s => {
      const changed = new Set( s ) ;
      if( !changed.delete( id ) ) {
        changed.add( id ) ;
      }
      return changed ;
    } ) ;
  }

  toggleAll() {
    this.selected.set( new Set( this.allSelected() ? [] : this.deletable() ) ) ;
  }

  close() {
    clearTimeout( this.timer ) ;
    this.table.close() ;
  }
}
