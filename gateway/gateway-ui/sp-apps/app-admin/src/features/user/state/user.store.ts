import { computed, inject, Injectable, signal } from '@angular/core' ;
import { Alert } from '@aster/client-core' ;
import { AppRoles, User, UserApiService,
         UserDetails, UserSession } from '../api/user-api.service' ;

export interface RoleChoice {
  role:string ;
  held:boolean ;
}

export interface AppChoices {
  appId:string ;
  name:string ;
  isDeployed:boolean ;
  roles:RoleChoice[] ;
}

@Injectable()
export class UserStore {

  private api = inject( UserApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  readonly user = signal<User | null>( null ) ;
  readonly sessions = signal<UserSession[]>( [] ) ;
  private appRoles = signal<AppRoles[]>( [] ) ;

  /** What can be granted, and what is held without being declared any more. */
  readonly choices = computed<AppChoices[]>( () => {
    const held = this.user()?.roles ?? {} ;
    const apps = this.appRoles().map( a => toChoices( a, true, held[ a.appId ] ) ) ;
    const gone = Object.keys( held )
      .filter( id => !apps.some( a => a.appId === id ) )
      .map( id => toChoices( { appId: id, name: id, roles: [] }, false, held[ id ] ) ) ;
    return [ ...apps, ...gone ] ;
  } ) ;

  async load( id:number ):Promise<void> {
    await this.attempt( async () => {
      const [ user, sessions, appRoles ] = await Promise.all( [
        this.api.getUser( id ),
        this.api.getSessions( id ),
        this.api.getAppRoles(),
      ] ) ;
      this.user.set( user ) ;
      this.sessions.set( sessions ) ;
      this.appRoles.set( appRoles ) ;
    } ) ;
  }

  save( user:User, details:UserDetails ):Promise<boolean> {
    return this.attempt( async () => {
      this.user.set( await this.api.updateUser( user.id, details ) ) ;
      // Disabling has ended them
      this.sessions.set( await this.api.getSessions( user.id ) ) ;
      this.alerts.success( 'Saved' ) ;
    } ) ;
  }

  /** Applies at once: there is nothing to save afterwards. */
  toggleRole( user:User, app:AppChoices, choice:RoleChoice ):Promise<boolean> {
    const roles = app.roles.filter( r => r.role === choice.role ? !r.held : r.held )
                           .map( r => r.role ) ;
    return this.attempt( async () => {
      this.user.set( await this.api.setRoles( user.id, app.appId, roles ) ) ;
    } ) ;
  }

  /** @return The one-time password, or null if it failed */
  async resetPassword( user:User ):Promise<string | null> {
    let password:string | null = null ;
    await this.attempt( async () => {
      password = ( await this.api.resetPassword( user.id ) ).oneTimePassword ;
      await this.load( user.id ) ;
    } ) ;
    return password ;
  }

  endSessions( user:User ):Promise<boolean> {
    return this.attempt( async () => {
      await this.api.endSessions( user.id ) ;
      this.sessions.set( [] ) ;
    } ) ;
  }

  delete( user:User ):Promise<boolean> {
    return this.attempt( () => this.api.deleteUser( user.id ) ) ;
  }

  /** @return False if it failed. The user has been told. */
  private async attempt( action:() => Promise<void> ):Promise<boolean> {
    try {
      await action() ;
      return true ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
      return false ;
    }
  }
}

function toChoices( app:AppRoles, isDeployed:boolean, held:string[] = [] ):AppChoices {
  const names = [ ...new Set( [ ...app.roles, ...held ] ) ] ;
  return {
    appId: app.appId,
    name: app.name,
    isDeployed,
    roles: names.map( role => ( { role, held: held.includes( role ) } ) ),
  } ;
}
