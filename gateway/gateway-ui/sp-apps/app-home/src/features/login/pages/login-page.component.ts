import { Component, inject, OnInit } from '@angular/core' ;
import { ActivatedRoute } from '@angular/router' ;
import { PasswordFormComponent } from '../../account/components/password-form.component' ;
import { LoginStore } from '../state/login.store' ;

@Component( {
  selector: 'login-page',
  imports: [ PasswordFormComponent ],
  templateUrl: './login-page.component.html',
  styleUrls: [ '../../account/components/form.css', './login-page.component.css' ]
} )
export class LoginPageComponent implements OnInit {

  protected store = inject( LoginStore ) ;
  private route = inject( ActivatedRoute ) ;

  ngOnInit() {
    this.store.open( this.route.snapshot.queryParamMap.get( 'returnTo' ) ) ;
  }

  protected submit( event:Event ) {
    event.preventDefault() ;
    this.store.login() ;
  }

  protected valueOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }
}
