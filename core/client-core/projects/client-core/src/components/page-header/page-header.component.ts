import { Component, inject, input, OnDestroy, OnInit, signal } from '@angular/core' ;
import { AlertCountService } from '../../alerts/alert-count.service' ;
import { SessionService } from '../../session/session.service' ;

@Component( {
  selector: 'page-header',
  templateUrl: './page-header.component.html',
  styleUrl: './page-header.component.css'
} )
export class PageHeaderComponent implements OnInit, OnDestroy {

  title = input( '' ) ;

  protected session = inject( SessionService ) ;
  protected alerts = inject( AlertCountService ) ;
  protected logoutFailed = signal( false ) ;

  ngOnInit() {
    this.alerts.start() ;
  }

  ngOnDestroy() {
    this.alerts.stop() ;
  }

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
