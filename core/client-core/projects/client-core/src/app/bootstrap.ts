import { provideHttpClient, withInterceptors } from '@angular/common/http' ;
import { ApplicationConfig, ApplicationRef, inject, provideAppInitializer,
         provideBrowserGlobalErrorListeners } from '@angular/core' ;
import { bootstrapApplication, Title } from '@angular/platform-browser' ;
import { provideRouter } from '@angular/router' ;
import { sessionInterceptor } from '../session/session.interceptor' ;
import { SessionService } from '../session/session.service' ;
import { ASTER_APP, AsterAppConfig } from './app-config' ;
import { AppShellComponent } from './app-shell.component' ;

/** Starts an application inside the shell. index.html needs an <app-root>. */
export function bootstrapAsterApp( config:AsterAppConfig ):Promise<ApplicationRef> {
  return bootstrapApplication( AppShellComponent, asterAppConfig( config ) ) ;
}

/** What bootstrapAsterApp sets up, for an application's own tests. */
export function asterAppConfig( config:AsterAppConfig ):ApplicationConfig {
  return {
    providers: [
      { provide: ASTER_APP, useValue: config },
      provideBrowserGlobalErrorListeners(),
      provideRouter( config.routes ),
      // Adds the CSRF token to changes by itself
      provideHttpClient( withInterceptors( [ sessionInterceptor ] ) ),
      provideAppInitializer( () => {
        inject( Title ).setTitle( config.title ) ;
        return inject( SessionService ).load() ;
      } ),
      config.providers ?? [],
    ]
  } ;
}
