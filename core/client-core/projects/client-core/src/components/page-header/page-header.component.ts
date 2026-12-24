import { Component, inject, input, signal } from '@angular/core' ;
import { SessionService } from '../../session/session.service' ;

@Component( {
  selector: 'page-header',
  templateUrl: './page-header.component.html',
  styleUrl: './page-header.component.css'
} )
export class PageHeaderComponent {

  title = input( '' ) ;

  protected session = inject( SessionService ) ;
  protected logoutFailed = signal( false ) ;

  protected async logout() {
    this.logoutFailed.set( false ) ;
    try {
      await this.session.logout() ;
    }
    catch {
      this.logoutFailed.set( true ) ;
    }
  }
}
