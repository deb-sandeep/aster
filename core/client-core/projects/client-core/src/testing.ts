import { ApplicationConfig, Component } from '@angular/core' ;
import { TestBed } from '@angular/core/testing' ;
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing' ;
import { AsterAppConfig } from './app/app-config' ;
import { asterAppConfig } from './app/bootstrap' ;
import { BrowserPage } from './session/browser-page' ;
import { SessionUser } from './session/session.service' ;

@Component( { template: 'page' } )
export class PageComponent {}

export const USER:SessionUser = {
  id: 7,
  loginName: 'ann',
  displayName: 'Ann',
  roles: [ 'operator' ],
  mustChangePassword: false,
} ;

export const ok = ( data:unknown ) => ( {
  data,
  executionResult: { status: 'OK', message: '', errorId: null },
} ) ;

export const refusal = ( message:string, errorId = 'e1', data:unknown = null ) => ( {
  data,
  executionResult: { status: 'ERROR', message, errorId },
} ) ;

export class FakePage extends BrowserPage {
  visited:string[] = [] ;
  current = '/apps/test-app/board/notes?q=1' ;
  override address() { return this.current ; }
  override goTo( address:string ) { this.visited.push( address ) ; }
}

/** The real setup of an application, with the network and the browser replaced. */
export async function startTestApp( user:SessionUser | null, config:Partial<AsterAppConfig> = {} ) {
  const app:ApplicationConfig = asterAppConfig( {
    appId: 'test-app',
    title: 'Test',
    routes: [ { path: '**', component: PageComponent } ],
    ...config,
  } ) ;
  const page = new FakePage() ;
  TestBed.configureTestingModule( {
    providers: [ ...app.providers,
                 provideHttpClientTesting(),
                 { provide: BrowserPage, useValue: page } ]
  } ) ;
  const http = TestBed.inject( HttpTestingController ) ;
  http.expectOne( '/api/gateway/Session/Me?app=test-app' ).flush( ok( user ) ) ;
  await settle() ;
  return { http, page } ;
}

/** Lets promises that are already resolved run their callbacks. */
export const settle = () => new Promise( resolve => setTimeout( resolve ) ) ;
