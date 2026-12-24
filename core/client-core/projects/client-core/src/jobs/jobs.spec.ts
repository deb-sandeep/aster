import { TestBed } from '@angular/core/testing' ;
import { HttpTestingController } from '@angular/common/http/testing' ;
import { RouterTestingHarness } from '@angular/router/testing' ;
import { ok, refusal, settle, startTestApp, USER } from '../testing' ;
import { jobsRoute } from './jobs-page.component' ;

const run = ( id:number, result = 'SUCCESS', more = {} ) => ( {
  id,
  jobName: 'tidy',
  trigger: 'MANUAL',
  triggeredBy: 'ann',
  startedAt: '2026-12-24T02:00:00Z',
  endedAt: result === 'RUNNING' ? null : '2026-12-24T02:01:05Z',
  result,
  remarks: 'first\nsecond',
  stackTrace: null,
  requestId: 'r1',
  ...more,
} ) ;

it( 'lets only the given role run jobs and delete history', async () => {
  const { http } = await startTestApp( USER, { routes: [ jobsRoute( 'jobs', 'admin' ) ] } ) ;
  const harness = await RouterTestingHarness.create( '/jobs' ) ;
  http.expectOne( '/api/test-app/Job' ).flush( ok( [ {
    name: 'tidy',
    active: true,
    lastRun: run( 1 ),
  } ] ) ) ;
  http.expectOne( r => r.url.includes( '/Job/Run?' ) )
      .flush( ok( { runs: [ run( 1 ) ], page: 0, totalPages: 1, totalRuns: 1 } ) ) ;
  await settle() ;
  await harness.fixture.whenStable() ;

  const buttons = harness.fixture.nativeElement
                         .querySelectorAll( '.jobs button, page-toolbar .btn-danger' ) ;
  expect( buttons.length ).toBe( 3 ) ;
  expect( Array.from<HTMLButtonElement>( buttons ).every( b => b.disabled ) ).toBe( true ) ;
} ) ;

describe( 'jobs page', () => {

  let http:HttpTestingController ;
  let harness:RouterTestingHarness ;
  let el:HTMLElement ;

  const button = ( text:string ) =>
    Array.from( el.querySelectorAll( 'button' ) ).find( b => b.textContent!.trim() === text )! ;

  /** Answers one load, and returns the search that was made. */
  const answer = async ( runs:any[], lastRun:any = runs[ 0 ] ?? null, totalPages = 1 ) => {
    http.expectOne( '/api/test-app/Job' ).flush( ok( [ {
      name: 'tidy',
      description: 'Tidies',
      active: true,
      schedule: '0 0 2 * * ?',
      nextRun: null,
      lastRun,
    } ] ) ) ;
    const search = http.expectOne( r => r.method === 'GET' && r.url.includes( '/Job/Run?' ) ) ;
    search.flush( ok( { runs, page: 0, totalPages, totalRuns: runs.length } ) ) ;
    await settle() ;
    await harness.fixture.whenStable() ;
    return new URL( search.request.url, 'http://x' ).searchParams ;
  } ;

  beforeEach( async () => {
    http = ( await startTestApp( USER, { routes: [ jobsRoute() ] } ) ).http ;
    harness = await RouterTestingHarness.create( '/jobs' ) ;
    el = harness.fixture.nativeElement ;
  } ) ;

  it( 'shows jobs and runs, and the details of a run', async () => {
    await answer( [ run( 2, 'FAILURE', { stackTrace: 'at Tidy' } ), run( 1 ) ] ) ;
    expect( document.title ).toBe( 'Jobs | Test' ) ;
    expect( el.querySelector( '.page-title-label' )!.textContent!.trim() ).toBe( 'Jobs' ) ;
    expect( el.querySelectorAll( 'page-toolbar .btn-danger' ).length ).toBe( 2 ) ;
    expect( el.querySelector( '.jobs' )!.textContent ).toContain( 'Tidies' ) ;
    expect( el.querySelectorAll( '.runs tbody tr' ).length ).toBe( 2 ) ;
    expect( el.querySelector( '.runs' )!.textContent ).toContain( '01:05' ) ;

    button( 'first' ).click() ;
    await harness.fixture.whenStable() ;
    expect( el.querySelector( '.details' )!.textContent ).toContain( 'second' ) ;
    expect( el.querySelector( '.trace' )!.textContent ).toContain( 'at Tidy' ) ;
  } ) ;

  it( 'runs a job and follows it until it ends', async () => {
    await answer( [] ) ;
    vi.useFakeTimers( { toFake: [ 'setTimeout', 'clearTimeout' ], shouldAdvanceTime: true } ) ;
    try {
      button( 'Run now' ).click() ;
      http.expectOne( { method: 'POST', url: '/api/test-app/Job/tidy/Run' } ).flush( ok( 5 ) ) ;
      await vi.advanceTimersByTimeAsync( 1 ) ;
      await answer( [ run( 5, 'RUNNING' ) ] ) ;
      expect( button( 'Run now' ).disabled ).toBe( true ) ;

      await vi.advanceTimersByTimeAsync( 2000 ) ;
      await answer( [ run( 5 ) ] ) ;
      expect( button( 'Run now' ).disabled ).toBe( false ) ;
      await vi.advanceTimersByTimeAsync( 5000 ) ;
      http.verify() ;
    }
    finally {
      vi.useRealTimers() ;
    }
  } ) ;

  it( 'shows why a job was refused', async () => {
    await answer( [] ) ;
    button( 'Run now' ).click() ;
    http.expectOne( '/api/test-app/Job/tidy/Run' )
        .flush( refusal( 'Job tidy is already running' ), { status: 409, statusText: 'x' } ) ;
    await settle() ;
    await answer( [] ) ;
    expect( el.querySelector( 'ngb-alert' )!.textContent ).toContain( 'already running' ) ;
  } ) ;

  it( 'searches whole days in the browser\'s time zone', async () => {
    await answer( [ run( 1 ) ] ) ;
    const change = async ( selector:string, value:string ) => {
      const field = el.querySelector<HTMLInputElement>( selector )! ;
      field.value = value ;
      field.dispatchEvent( new Event( 'change' ) ) ;
      return answer( [ run( 1 ) ] ) ;
    } ;
    await change( '[aria-label=Result]', 'SUCCESS' ) ;
    const params = await change( '.filter label:last-of-type input', '2026-12-31' ) ;
    expect( params.get( 'result' ) ).toBe( 'SUCCESS' ) ;
    expect( params.get( 'to' ) ).toBe( new Date( 2027, 0, 1 ).toISOString() ) ;
    expect( params.has( 'from' ) ).toBe( false ) ;
  } ) ;

  it( 'deletes only the selected runs, after a question', async () => {
    await answer( [ run( 3, 'RUNNING' ), run( 2 ), run( 1 ) ], run( 2 ) ) ;
    el.querySelector<HTMLElement>( '.runs thead input' )!.click() ;
    await harness.fixture.whenStable() ;
    button( 'Delete selected' ) ;
    Array.from( el.querySelectorAll( 'button' ) )
         .find( b => b.textContent!.includes( 'Delete selected' ) )!.click() ;
    await harness.fixture.whenStable() ;
    expect( el.querySelector( '.question' )!.textContent ).toContain( 'the selected 2 runs' ) ;
    http.verify() ;

    button( 'Delete' ).click() ;
    http.expectOne( { method: 'DELETE', url: '/api/test-app/Job/Run?id=2&id=1' } ).flush( ok( 2 ) ) ;
    await settle() ;
    await answer( [] ) ;
    expect( el.querySelector( 'ngb-alert' )!.textContent ).toContain( '2 runs deleted' ) ;
  } ) ;
} ) ;
