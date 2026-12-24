import { InjectionToken, Provider, EnvironmentProviders } from '@angular/core' ;
import { Routes } from '@angular/router' ;

export interface MenuItem {
  routePath:string ;
  // A Bootstrap icon, without the 'bi-'
  iconName:string ;
  // Tooltip, and name for screen readers
  label:string ;
  // Hidden from users without this role. Only a convenience: the rules in
  // app.json do the protecting.
  role?:string ;
  newTab?:boolean ;
}

export interface AsterAppConfig {
  // As in app.json
  appId:string ;
  title:string ;
  // Leave it out for an application with a single page: there is no menubar then
  menu?:MenuItem[] ;
  routes:Routes ;
  providers?:( Provider | EnvironmentProviders )[] ;
}

export const ASTER_APP = new InjectionToken<AsterAppConfig>( 'ASTER_APP' ) ;
