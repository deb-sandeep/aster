import { DatePipe } from '@angular/common' ;
import { Component, inject, linkedSignal, OnInit, signal } from '@angular/core' ;
import { ActivatedRoute, Router } from '@angular/router' ;
import { AlertsDisplayComponent, ModalDialogComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { OneTimePasswordComponent } from '../components/one-time-password.component' ;
import { User } from '../api/user-api.service' ;
import { AppChoices, RoleChoice, UserStore } from '../state/user.store' ;

type Question = 'reset' | 'delete' ;

@Component( {
  selector: 'user-page',
  imports: [ AlertsDisplayComponent, DatePipe, ModalDialogComponent, OneTimePasswordComponent,
             PageTitleComponent, PageToolbarComponent, ToolbarActionComponent ],
  templateUrl: './user-page.component.html',
  styleUrl: './user-page.component.css'
} )
export class UserPageComponent implements OnInit {

  protected store = inject( UserStore ) ;
  private router = inject( Router ) ;
  private id = Number( inject( ActivatedRoute ).snapshot.paramMap.get( 'id' ) ) ;

  protected displayName = linkedSignal( () => this.store.user()?.displayName ?? '' ) ;
  protected isAdmin = linkedSignal( () => this.store.user()?.gatewayRole === 'ADMIN' ) ;
  protected enabled = linkedSignal( () => this.store.user()?.enabled ?? false ) ;

  protected question = signal<Question | null>( null ) ;
  protected typedName = signal( '' ) ;
  protected messages = signal<string[]>( [] ) ;
  protected password = signal<string | null>( null ) ;

  ngOnInit() {
    this.store.load( this.id ) ;
  }

  protected back() {
    this.router.navigate( [ '/users' ] ) ;
  }

  protected save( user:User ) {
    this.store.save( user, {
      displayName: this.displayName(),
      gatewayRole: this.isAdmin() ? 'ADMIN' : 'USER',
      enabled: this.enabled(),
    } ) ;
  }

  protected async toggleRole( event:Event, user:User, app:AppChoices, choice:RoleChoice ) {
    const box = event.target as HTMLInputElement ;
    if( !await this.store.toggleRole( user, app, choice ) ) {
      box.checked = choice.held ;
    }
  }

  protected ask( question:Question ) {
    this.typedName.set( '' ) ;
    this.messages.set( [] ) ;
    this.question.set( question ) ;
  }

  protected async reset( user:User ) {
    this.question.set( null ) ;
    this.password.set( await this.store.resetPassword( user ) ) ;
  }

  protected async delete( user:User ) {
    if( this.typedName() !== user.loginName ) {
      this.messages.set( [ 'ERROR: This is not the login name' ] ) ;
      return ;
    }
    this.question.set( null ) ;
    if( await this.store.delete( user ) ) {
      this.back() ;
    }
  }

  protected valueOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }
}
