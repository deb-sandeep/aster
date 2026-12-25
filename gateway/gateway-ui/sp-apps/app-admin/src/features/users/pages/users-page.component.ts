import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit, signal } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, ModalDialogComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { OneTimePasswordComponent } from '../components/one-time-password.component' ;
import { UsersStore } from '../state/users.store' ;

@Component( {
  selector: 'users-page',
  imports: [ AlertsDisplayComponent, DatePipe, ModalDialogComponent, OneTimePasswordComponent,
             PageTitleComponent, PageToolbarComponent, RouterLink, ToolbarActionComponent ],
  templateUrl: './users-page.component.html',
  styleUrl: './users-page.component.css'
} )
export class UsersPageComponent implements OnInit {

  protected store = inject( UsersStore ) ;

  protected creating = signal( false ) ;
  protected loginName = signal( '' ) ;
  protected displayName = signal( '' ) ;
  protected isAdmin = signal( false ) ;
  protected messages = signal<string[]>( [] ) ;
  protected password = signal<string | null>( null ) ;

  ngOnInit() {
    this.store.load() ;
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
