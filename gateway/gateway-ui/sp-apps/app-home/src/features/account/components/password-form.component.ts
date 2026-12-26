import { Component, inject, input, linkedSignal, output, signal } from '@angular/core' ;
import { AccountApiService } from '../api/account-api.service' ;

// As in the server
const MIN_LENGTH = 4 ;

@Component( {
  selector: 'password-form',
  templateUrl: './password-form.component.html',
  styleUrl: './form.css'
} )
export class PasswordFormComponent {

  // For the browser's password manager
  loginName = input.required<string>() ;
  // Known right after a login. Asked for otherwise.
  knownPassword = input( '' ) ;
  changed = output<void>() ;

  private api = inject( AccountApiService ) ;

  protected minLength = MIN_LENGTH ;
  protected current = linkedSignal( () => this.knownPassword() ) ;
  protected next = signal( '' ) ;
  protected repeated = signal( '' ) ;
  protected error = signal<string | null>( null ) ;

  protected async submit( event:Event ) {
    event.preventDefault() ;
    if( this.next() !== this.repeated() ) {
      this.error.set( 'The two new passwords are different' ) ;
      return ;
    }

    this.error.set( null ) ;
    try {
      await this.api.changePassword( this.current(), this.next() ) ;
      this.current.set( '' ) ;
      this.next.set( '' ) ;
      this.repeated.set( '' ) ;
      this.changed.emit() ;
    }
    catch( e ) {
      this.error.set( String( e ) ) ;
    }
  }

  protected valueOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }
}
