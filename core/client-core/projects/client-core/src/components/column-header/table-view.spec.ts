import { signal } from '@angular/core' ;
import { choiceColumn, dateColumn, numberColumn, TableView, textColumn } from './table-view' ;

interface Row {
  name:string ;
  state:string | null ;
  took:number | null ;
  at:string | null ;
}

const row = ( name:string, state:string | null, took:number | null, at:string | null ):Row => ( {
  name,
  state,
  took,
  at,
} ) ;

describe( 'table view', () => {

  const rows = signal<Row[]>( [] ) ;
  let table:TableView<Row> ;
  const names = () => table.rows().map( r => r.name ).join( ' ' ) ;

  beforeEach( () => {
    rows.set( [ row( 'b10', 'OK', 5000, new Date( 2026, 11, 31, 23, 59 ).toISOString() ),
                row( 'B2', null, null, null ),
                row( 'a', 'BAD', 90000, new Date( 2027, 0, 1 ).toISOString() ) ] ) ;
    table = new TableView<Row>( () => rows(), {
      name: textColumn( r => r.name ),
      state: choiceColumn( r => r.state, s => s.toLowerCase() ),
      took: numberColumn( r => r.took, 'seconds', 1000 ),
      at: dateColumn( r => r.at ),
    } ) ;
  } ) ;

  it( 'sorts up, down and not at all, with empty values last', () => {
    table.toggleSort( 'name' ) ;
    expect( names() ).toBe( 'a B2 b10' ) ;
    table.toggleSort( 'took' ) ;
    expect( names() ).toBe( 'b10 a B2' ) ;
    table.toggleSort( 'took' ) ;
    expect( names() ).toBe( 'a b10 B2' ) ;
    table.toggleSort( 'took' ) ;
    expect( names() ).toBe( 'b10 B2 a' ) ;
    expect( rows()[ 0 ].name ).toBe( 'b10' ) ;
  } ) ;

  it( 'filters by text, choices, numbers and days', () => {
    table.setFilter( 'name', { text: ' B ' } ) ;
    expect( names() ).toBe( 'b10 B2' ) ;
    table.setFilter( 'state', { choices: [ 'OK', 'BAD' ] } ) ;
    expect( names() ).toBe( 'b10' ) ;
    table.clearFilters() ;
    expect( table.isFiltered() ).toBe( false ) ;

    table.setFilter( 'took', { from: '6' } ) ;
    expect( names() ).toBe( 'a' ) ;
    table.setFilter( 'took', { from: '' } ) ;
    expect( names() ).toBe( 'b10 B2 a' ) ;
    table.setFilter( 'at', { to: '2026-12-31' } ) ;
    expect( names() ).toBe( 'b10' ) ;
  } ) ;

  it( 'lists the values that occur, and those that are chosen', () => {
    table.setFilter( 'state', { choices: [ 'OK' ] } ) ;
    rows.set( [ row( 'a', 'BAD', 1, null ) ] ) ;
    expect( table.choicesOf( 'state' ) ).toEqual( [ {
      id: 'BAD',
      label: 'bad',
    }, {
      id: 'OK',
      label: 'ok',
    } ] ) ;
  } ) ;
} ) ;
