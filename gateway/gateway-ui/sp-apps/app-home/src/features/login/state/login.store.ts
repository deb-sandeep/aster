import { computed, inject, Injectable, signal } from '@angular/core' ;
import { BrowserPage, SessionService } from '@aster/client-core' ;
import { AccountApiService } from '../../account/api/account-api.service' ;
import { localAddress } from './local-address' ;

@Injectable()
export class LoginStore {

  private api = inject( AccountApiService ) ;
  private session = inject( SessionService ) ;
  private page = inject( BrowserPage ) ;

  private returnTo = '/' ;
  private isLoggedIn = signal( false ) ;

  readonly loginName = signal( this.session.user()?.loginName ?? '' ) ;
  // Kept for the change that follows a first login
  readonly password = signal( '' ) ;
  readonly mustChangePassword = signal( this.session.user()?.mustChangePassword ?? false ) ;
  readonly error = signal<string | null>( null ) ;
  readonly knownPassword = computed( () => this.isLoggedIn() ? this.password() : '' ) ;

  open( returnTo:string | null ) {
    this.returnTo = localAddress( returnTo ) ;
    if( this.session.user() && !this.mustChangePassword() ) {
      this.leave() ;
    }
  }

  async login():Promise<void> {
    this.error.set( null ) ;
    try {
      const user = await this.api.login( this.loginName().trim(), this.password() ) ;
      this.isLoggedIn.set( true ) ;
      if( user.mustChangePassword ) {
        this.mustChangePassword.set( true ) ;
      }
      else {
        this.leave() ;
      }
    }
    catch( e ) {
      this.error.set( String( e ) ) ;
    }
  }

  /** Loads the page anew, so that everything on it knows the user. */
  leave() {
    this.page.goTo( this.returnTo ) ;
  }
}
