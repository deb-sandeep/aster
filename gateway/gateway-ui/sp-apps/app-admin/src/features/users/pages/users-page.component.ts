import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit, signal } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, choiceColumn, ColumnHeaderComponent, dateColumn,
         ModalDialogComponent, PageTitleComponent, PageToolbarComponent, TableView,
         textColumn, ToolbarActionComponent } from '@aster/client-core' ;
import { User } from '../api/user-api.service' ;
import { OneTimePasswordComponent } from '../components/one-time-password.component' ;
import { UsersStore } from '../state/users.store' ;

@Component( {
  selector: 'users-page',
  imports: [ AlertsDisplayComponent, ColumnHeaderComponent, DatePipe,
             ModalDialogComponent, OneTimePasswordComponent, PageTitleComponent,
             PageToolbarComponent, RouterLink, ToolbarActionComponent ],
  templateUrl: './users-page.component.html',
  styleUrl: './users-page.component.css'
} )
export class UsersPageComponent implements OnInit {

  protected store = inject( UsersStore ) ;

  protected table = new TableView<User>( () => this.store.users(), {
    login: textColumn( u => u.loginName ),
    name: textColumn( u => u.displayName ),
    role: choiceColumn( u => this.roleOf( u ) ),
    state: choiceColumn( u => this.stateOf( u ) ),
    lastLogin: dateColumn( u => u.lastLoginAt ),
  } ) ;

  protected creating = signal( false ) ;
  protected loginName = signal( '' ) ;
  protected displayName = signal( '' ) ;
  protected isAdmin = signal( false ) ;
  protected messages = signal<string[]>( [] ) ;
  protected password = signal<string | null>( null ) ;

  ngOnInit() {
    this.store.load() ;
  }

  protected roleOf( user:User ):string {
    return user.gatewayRole === 'ADMIN' ? 'Admin' : 'User' ;
  }

  protected stateOf( user:User ):string {
    if( !user.enabled ) return 'Disabled' ;
    return user.mustChangePassword ? 'Must change password' : 'Active' ;
  }

  protected openNew() {
    this.loginName.set( '' ) ;
    this.displayName.set( '' ) ;
    this.isAdmin.set( false ) ;
    this.messages.set( [] ) ;
    this.creating.set( true ) ;
  }

  protected async create() {
    try {
      const role = this.isAdmin() ? 'ADMIN' : 'USER' ;
      this.password.set( await this.store.create( this.loginName(), this.displayName(), role ) ) ;
      this.creating.set( false ) ;
    }
    catch( e ) {
      this.messages.set( [ `ERROR: ${e}` ] ) ;
    }
  }

  protected valueOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }
}
