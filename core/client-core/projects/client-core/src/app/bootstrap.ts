import { provideHttpClient, withInterceptors } from '@angular/common/http' ;
import { ApplicationConfig, ApplicationRef, inject, Injectable, provideAppInitializer,
         provideBrowserGlobalErrorListeners } from '@angular/core' ;
import { bootstrapApplication, Title } from '@angular/platform-browser' ;
import { provideRouter, RouterStateSnapshot, TitleStrategy } from '@angular/router' ;
import { sessionInterceptor } from '../session/session.interceptor' ;
import { SessionService } from '../session/session.service' ;
import { ASTER_APP, AsterAppConfig } from './app-config' ;
import { AppShellComponent } from './app-shell.component' ;

/** Browser tab: the page's title, then the application's. */
@Injectable()
class AppTitleStrategy extends TitleStrategy {

  private title = inject( Title ) ;
  private appTitle = inject( ASTER_APP ).title ;

  override updateTitle( state:RouterStateSnapshot ) {
    const page = this.buildTitle( state ) ;
    this.title.setTitle( page ? `${page} | ${this.appTitle}` : this.appTitle ) ;
  }
}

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
      { provide: TitleStrategy, useClass: AppTitleStrategy },
      provideAppInitializer( () => inject( SessionService ).load() ),
      config.providers ?? [],
    ]
  } ;
}
