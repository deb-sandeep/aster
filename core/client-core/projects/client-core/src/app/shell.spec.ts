import { TestBed } from '@angular/core/testing' ;
import { HttpClient } from '@angular/common/http' ;
import { HttpTestingController } from '@angular/common/http/testing' ;
import { Title } from '@angular/platform-browser' ;
import { Component } from '@angular/core' ;
import { Router, RouterOutlet } from '@angular/router' ;
import { RouterTestingHarness } from '@angular/router/testing' ;
import { PageTitleComponent } from '../components/page-title/page-title.component' ;
import { PageTitleService } from '../components/page-title/page-title.service' ;
import { SessionService } from '../session/session.service' ;
import { ok, PageComponent, settle, startTestApp, USER } from '../testing' ;
import { AppShellComponent } from './app-shell.component' ;

const LOGIN = '/login?returnTo=%2Fapps%2Ftest-app%2Fboard%2Fnotes%3Fq%3D1' ;

const refuse = async ( http:HttpTestingController, url = '/api/test-app/Note' ) => {
  TestBed.inject( HttpClient ).get( url ).subscribe( { error: () => {} } ) ;
  http.expectOne( url ).flush( null, { status: 401, statusText: 'x' } ) ;
  await settle() ;
} ;

describe( 'alerts', () => {

  const COUNT = '/api/gateway/Alert/Count' ;

  const bell = async ( data:unknown ) => {
    const { http } = await startTestApp( USER ) ;
    const fixture = TestBed.createComponent( AppShellComponent ) ;
    fixture.detectChanges() ;
    http.expectOne( COUNT ).flush( ok( data ) ) ;
    await settle() ;
    fixture.detectChanges() ;
    const link = fixture.nativeElement.querySelector( '.alerts-link' ) as HTMLElement | null ;
    fixture.destroy() ;
    return link ;
  } ;

  it( 'shows how many are unread, and whether it is urgent', async () => {
    const link = await bell( { unread: 3, urgent: true } ) ;
    expect( link?.getAttribute( 'href' ) ).toBe( '/alerts' ) ;
    expect( link?.querySelector( '.alert-count.urgent' )?.textContent ).toBe( '3' ) ;
  } ) ;

  it( 'shows no number if all are read', async () => {
    const link = await bell( { unread: 0, urgent: false } ) ;
    expect( link ).not.toBeNull() ;
    expect( link?.querySelector( '.alert-count' ) ).toBeNull() ;
  } ) ;

  it( 'shows no bell if there is no answer, and does not ask for a guest', async () => {
    expect( await bell( null ) ).toBeNull() ;
    TestBed.resetTestingModule() ;
    const { http } = await startTestApp( null ) ;
    TestBed.createComponent( AppShellComponent ).detectChanges() ;
    http.expectNone( COUNT ) ;
  } ) ;
} ) ;

describe( 'session', () => {

  it( 'leads from the name to the account', async () => {
    await startTestApp( USER ) ;
    const fixture = TestBed.createComponent( AppShellComponent ) ;
    fixture.detectChanges() ;
    const link = fixture.nativeElement.querySelector( '.account-link' ) as HTMLAnchorElement ;
    expect( link.textContent?.trim() ).toBe( 'Ann' ) ;
    expect( link.getAttribute( 'href' ) ).toBe( '/account' ) ;
  } ) ;

  it( 'does not leave the login page for the login page', async () => {
    const { page } = await startTestApp( null ) ;
    const session = TestBed.inject( SessionService ) ;
    page.current = '/login?returnTo=%2Fx' ;
    session.login() ;
    expect( page.visited ).toEqual( [] ) ;
  } ) ;

  it( 'knows the user and their roles', async () => {
    await startTestApp( USER ) ;
    const session = TestBed.inject( SessionService ) ;
    expect( session.user()?.displayName ).toBe( 'Ann' ) ;
    expect( session.hasRole( 'operator' ) ).toBe( true ) ;
    expect( session.hasRole( 'viewer' ) ).toBe( false ) ;
  } ) ;

  it( 'goes to the login page once, and comes back', async () => {
    const { http, page } = await startTestApp( null ) ;
    await refuse( http ) ;
    await refuse( http ) ;
    expect( page.visited ).toEqual( [ LOGIN ] ) ;
  } ) ;

  it( 'keeps the page while there is unsaved work', async () => {
    const { http, page } = await startTestApp( USER ) ;
    const session = TestBed.inject( SessionService ) ;
    const remove = session.addUnsavedCheck( () => true ) ;
    await refuse( http ) ;
    expect( session.isExpired() ).toBe( true ) ;
    expect( page.visited ).toEqual( [] ) ;

    session.dismissExpired() ;
    remove() ;
    await refuse( http ) ;
    expect( page.visited ).toEqual( [ LOGIN ] ) ;
  } ) ;

  it( 'ignores refusals from elsewhere', async () => {
    const { http, page } = await startTestApp( USER ) ;
    await refuse( http, 'https://example.org/api/x' ) ;
    expect( page.visited ).toEqual( [] ) ;
  } ) ;

  it( 'logs out to the launchpad, but not if that failed', async () => {
    const { http, page } = await startTestApp( USER ) ;
    const session = TestBed.inject( SessionService ) ;
    const failed = session.logout().then( () => 'ok', e => String( e ) ) ;
    http.expectOne( '/api/gateway/Session/Logout' ).flush( null, { status: 503, statusText: 'x' } ) ;
    expect( await failed ).toBe( 'The application is down.' ) ;
    expect( page.visited ).toEqual( [] ) ;

    const done = session.logout() ;
    http.expectOne( '/api/gateway/Session/Logout' ).flush( ok( null ) ) ;
    await done ;
    expect( page.visited ).toEqual( [ '/' ] ) ;
  } ) ;
} ) ;

@Component( {
  imports: [ PageTitleComponent, RouterOutlet ],
  template: '<page-title></page-title><router-outlet></router-outlet>'
} )
class FeatureComponent {}

it( 'the page title follows the pages inside a feature', async () => {
  await startTestApp( USER, {
    routes: [ {
      path: 'f',
      title: 'Feature',
      component: FeatureComponent,
      children: [
        { path: 'a', title: 'Page A', component: PageComponent },
        { path: 'b', title: 'Page B', component: PageComponent },
      ]
    } ]
  } ) ;
  const harness = await RouterTestingHarness.create( '/f/a' ) ;
  const title = () => harness.fixture.nativeElement
                             .querySelector( '.page-title-label' ).textContent.trim() ;
  expect( title() ).toBe( 'Page A' ) ;
  TestBed.inject( PageTitleService ).setTitle( ' - more' ) ;
  await harness.fixture.whenStable() ;
  expect( title() ).toBe( 'Page A - more' ) ;
  await harness.navigateByUrl( '/f/b' ) ;
  expect( title() ).toBe( 'Page B' ) ;
  await harness.navigateByUrl( '/f' ) ;
  expect( title() ).toBe( 'Feature' ) ;
} ) ;

describe( 'shell', () => {

  const config = {
    title: 'Sample > Board',
    menu: [
      { routePath: '/notes', iconName: 'journals', label: 'Notes' },
      { routePath: '/archive', iconName: 'archive', label: 'Archive' },
      { routePath: '/control', iconName: 'sliders', label: 'Control', role: 'operator' },
      { routePath: '/admin', iconName: 'gear', label: 'Admin', role: 'admin' },
    ],
    routes: [ { path: '**', component: PageComponent } ],
  } ;

  it( 'has no menubar without a menu', async () => {
    await startTestApp( null ) ;
    const fixture = TestBed.createComponent( AppShellComponent ) ;
    await fixture.whenStable() ;
    const el:HTMLElement = fixture.nativeElement ;
    expect( el.querySelector( '.feature-menu-bar' ) ).toBeNull() ;
    expect( el.querySelector( '.feature-page-body.without-menubar' ) ).not.toBeNull() ;
  } ) ;

  it( 'shows the title, the user and the menu their roles allow', async () => {
    await startTestApp( USER, config ) ;
    const fixture = TestBed.createComponent( AppShellComponent ) ;
    await TestBed.inject( Router ).navigateByUrl( '/archive/2026?x=1' ) ;
    await fixture.whenStable() ;
    const el:HTMLElement = fixture.nativeElement ;
    expect( TestBed.inject( Title ).getTitle() ).toBe( 'Sample > Board' ) ;
    expect( el.querySelector( '.header-title' )!.textContent ).toContain( 'Sample > Board' ) ;
    expect( el.querySelector( '.user-area' )!.textContent ).toContain( 'Ann' ) ;
    expect( el.querySelector( '.feature-page-body' )!.textContent ).toContain( 'page' ) ;

    const links = Array.from( el.querySelectorAll<HTMLElement>( '.feature-menu-bar a' ) ) ;
    expect( links.map( a => a.title ) ).toEqual( [ 'Notes', 'Archive', 'Control' ] ) ;
    expect( links.filter( a => a.classList.contains( 'active' ) ).map( a => a.title ) )
      .toEqual( [ 'Archive' ] ) ;

    await TestBed.inject( Router ).navigateByUrl( '/notes' ) ;
    await fixture.whenStable() ;
    expect( links[ 0 ].getAttribute( 'aria-current' ) ).toBe( 'page' ) ;
    expect( links[ 1 ].classList.contains( 'active' ) ).toBe( false ) ;
  } ) ;

  it( 'offers a guest the login', async () => {
    const { page } = await startTestApp( null, config ) ;
    const fixture = TestBed.createComponent( AppShellComponent ) ;
    await fixture.whenStable() ;
    const el:HTMLElement = fixture.nativeElement ;
    expect( el.querySelectorAll( '.feature-menu-bar a' ).length ).toBe( 2 ) ;
    el.querySelector<HTMLElement>( '.user-area button' )!.click() ;
    expect( page.visited ).toEqual( [ LOGIN ] ) ;
  } ) ;

  it( 'explains an expired session', async () => {
    const { http, page } = await startTestApp( USER, config ) ;
    const fixture = TestBed.createComponent( AppShellComponent ) ;
    TestBed.inject( SessionService ).addUnsavedCheck( () => true ) ;
    await refuse( http ) ;
    await fixture.whenStable() ;
    const el:HTMLElement = fixture.nativeElement ;
    expect( el.querySelector( '[role=dialog]' )!.textContent ).toContain( 'unsaved changes' ) ;
    el.querySelector<HTMLElement>( '.dialog-footer .btn-info' )!.click() ;
    expect( page.visited ).toEqual( [ LOGIN ] ) ;
  } ) ;
} ) ;
