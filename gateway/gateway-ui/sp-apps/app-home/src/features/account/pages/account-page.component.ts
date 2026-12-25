import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit } from '@angular/core' ;
import { AlertsDisplayComponent, PageTitleComponent, SessionService } from '@aster/client-core' ;
import { AccountStore } from '../state/account.store' ;
import { PasswordFormComponent } from '../components/password-form.component' ;

@Component( {
  selector: 'account-page',
  imports: [ AlertsDisplayComponent, DatePipe, PageTitleComponent, PasswordFormComponent ],
  templateUrl: './account-page.component.html',
  styleUrl: './account-page.component.css'
} )
export class AccountPageComponent implements OnInit {

  protected store = inject( AccountStore ) ;
  protected session = inject( SessionService ) ;

  ngOnInit() {
    const user = this.session.user() ;
    // The login page also asks for a new password if one is needed
    if( !user || user.mustChangePassword ) {
      this.session.login() ;
      return ;
    }
    this.store.load() ;
  }
}
