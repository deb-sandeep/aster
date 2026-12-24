import { Injectable } from '@angular/core' ;
import { TestBed } from '@angular/core/testing' ;
import { ModalWaitService } from '../components/modal-wait/modal-wait.service' ;
import { ok, refusal, settle, startTestApp, USER } from '../testing' ;
import { ClientDataStoreService } from './client-data-store.service' ;
import { ClientDataTree, clustersIn, defineClusters } from './client-data-tree' ;
import { DownloadService, parseFilename } from './download.service' ;
import { RemoteError } from './remote-error' ;
import { RemoteService } from './remote-service' ;

@Injectable( { providedIn: 'root' } )
class NoteApi extends RemoteService {
  notes( wait = false ) { return this.getPromise<string[]>( '/Note', wait ) ; }
  name( text:string ) { return this.putJsonPromise( '/Name', text ) ; }
}

const failure = ( p:Promise<unknown> ) =>
  p.then( () => { throw new Error( 'Should have failed' ) ; }, e => e as RemoteError ) ;

describe( 'RemoteService', () => {

  it( 'calls the application and unwraps the data', async () => {
    const { http } = await startTestApp( USER ) ;
    const notes = TestBed.inject( NoteApi ).notes() ;
    http.expectOne( '/api/test-app/Note' ).flush( ok( [ 'a' ] ) ) ;
    expect( await notes ).toEqual( [ 'a' ] ) ;

    TestBed.inject( NoteApi ).name( 'x' ) ;
    const req = http.expectOne( '/api/test-app/Name' ).request ;
    expect( req.body ).toBe( '"x"' ) ;
    expect( req.headers.get( 'Content-Type' ) ).toBe( 'application/json' ) ;
  } ) ;

  it( 'rejects with the server\'s message and details', async () => {
    const { http } = await startTestApp( USER ) ;
    const error = failure( TestBed.inject( NoteApi ).notes() ) ;
    http.expectOne( '/api/test-app/Note' )
        .flush( refusal( 'Too many notes', 'e9', [ 5 ] ), { status: 409, statusText: 'x' } ) ;
    const e = await error ;
    expect( e ).toBeInstanceOf( RemoteError ) ;
    expect( String( e ) ).toBe( 'Too many notes' ) ;
    expect( [ e.status, e.errorId, e.data ] ).toEqual( [ 409, 'e9', [ 5 ] ] ) ;
  } ) ;

  it( 'has a message for every kind of failure', async () => {
    const { http } = await startTestApp( USER ) ;
    const messageFor = async ( status:number, body:any ) => {
      const error = failure( TestBed.inject( NoteApi ).notes() ) ;
      const req = http.expectOne( '/api/test-app/Note' ) ;
      if( status === 0 ) req.error( new ProgressEvent( 'error' ) ) ;
      else req.flush( body, { status, statusText: 'x' } ) ;
      return String( await error ) ;
    } ;
    expect( await messageFor( 0, null ) ).toBe( 'The server can\'t be reached.' ) ;
    expect( await messageFor( 503, 'plain' ) ).toBe( 'The application is down.' ) ;
    expect( await messageFor( 500, refusal( 'System error', 'e5' ) ) )
      .toBe( 'System error (error ID e5)' ) ;
    expect( await messageFor( 404, null ) ).toBe( 'System error. Check logs for details.' ) ;
  } ) ;

  it( 'keeps the wait dialog until the last call ends', async () => {
    const { http } = await startTestApp( USER ) ;
    const wait = TestBed.inject( ModalWaitService ) ;
    const first = TestBed.inject( NoteApi ).notes( true ) ;
    const second = failure( TestBed.inject( NoteApi ).notes( true ) ) ;
    const [ a, b ] = http.match( '/api/test-app/Note' ) ;
    expect( wait.isWaiting() ).toBe( true ) ;
    a.flush( ok( [] ) ) ;
    await first ;
    expect( wait.isWaiting() ).toBe( true ) ;
    b.flush( null, { status: 500, statusText: 'x' } ) ;
    await second ;
    expect( wait.isWaiting() ).toBe( false ) ;
  } ) ;
} ) ;

describe( 'DownloadService', () => {

  it( 'reads the refusal out of a failed download', async () => {
    const { http } = await startTestApp( USER ) ;
    const error = failure( TestBed.inject( DownloadService ).postForDownload( '/Export', {} ) ) ;
    http.expectOne( '/api/test-app/Export' )
        .flush( new Blob( [ JSON.stringify( refusal( 'Nothing to export' ) ) ] ),
                { status: 400, statusText: 'x' } ) ;
    expect( String( await error ) ).toBe( 'Nothing to export' ) ;
  } ) ;

  it( 'finds the file name', () => {
    expect( parseFilename( 'attachment; filename="a b.csv"; size=3' ) ).toBe( 'a b.csv' ) ;
    expect( parseFilename( 'attachment; filename*=UTF-8\'\'a%20b.csv' ) ).toBe( 'a b.csv' ) ;
    expect( parseFilename( 'inline' ) ).toBeNull() ;
  } ) ;
} ) ;

describe( 'ClientDataTree', () => {

  const TREE = defineClusters( 'board', 'personal', {
    name: 'Board',
    children: { list: { name: 'List' } },
  } ) ;
  const SHARED = defineClusters( 'board', 'shared', { name: 'Board' } ) ;
  const entry = ( clusterName:string, key:string, value:unknown ) => ( { clusterName, key, value } ) ;

  it( 'gives the whole tree one scope and refuses bad names', () => {
    expect( clustersIn( TREE ).map( c => [ c.path, c.scope ] ) )
      .toEqual( [ [ 'board', 'personal' ], [ 'board.list', 'personal' ] ] ) ;
    expect( () => defineClusters( 'Board', 'shared', { name: 'x' } ) ).toThrow() ;
    expect( () => defineClusters( 'b', 'shared', {
      name: 'x',
      children: { scope: { name: 'y' } },
    } ) ).toThrow( /Reserved/ ) ;
  } ) ;

  it( 'loads settings, writes missing names and reports unknown clusters', async () => {
    const { http } = await startTestApp( USER ) ;
    const warn = vi.spyOn( console, 'warn' ).mockImplementation( () => {} ) ;
    const tree = new ClientDataTree( TestBed.inject( ClientDataStoreService ), TREE ) ;
    const values = tree.load() ;
    http.expectOne( '/api/test-app/ClientDataStore/Personal/SuperCluster/board' ).flush( ok( [
      entry( 'board', '_name', 'Board' ),
      entry( 'Board.List', 'sort', 'date' ),
      entry( 'board.gone', 'x', 1 ),
    ] ) ) ;
    expect( await values ).toEqual( {
      'board.list': { sort: 'date' },
      'board.gone': { x: 1 },
    } ) ;
    expect( warn.mock.calls[ 0 ][ 1 ] ).toEqual( [ 'board.gone' ] ) ;
    expect( http.expectOne( '/api/test-app/ClientDataStore/Personal/board.list/_name' )
                .request.body ).toBe( '"List"' ) ;

    tree.put( TREE.list, 'sort', 'name' ) ;
    http.expectOne( '/api/test-app/ClientDataStore/Personal/board.list/sort' ) ;
    await expect( tree.put( TREE, '_name', 'x' ) ).rejects.toThrow() ;
    warn.mockRestore() ;
  } ) ;

  it( 'never sends a guest to the login page just for loading', async () => {
    const { http } = await startTestApp( null ) ;
    const store = TestBed.inject( ClientDataStoreService ) ;
    expect( await new ClientDataTree( store, TREE ).load() ).toEqual( {} ) ;

    const shared = new ClientDataTree( store, SHARED ).load() ;
    http.expectOne( '/api/test-app/ClientDataStore/Shared/SuperCluster/board' )
        .flush( ok( [ entry( 'board', 'size', 3 ) ] ) ) ;
    expect( await shared ).toEqual( { board: { size: 3 } } ) ;
    await settle() ;
    http.verify() ;
  } ) ;
} ) ;
