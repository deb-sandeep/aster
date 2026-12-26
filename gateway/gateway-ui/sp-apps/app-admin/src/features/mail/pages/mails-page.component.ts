import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit, signal } from '@angular/core' ;
import { Router, RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, ModalDialogComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { MailStateComponent } from '../components/mail-state.component' ;
import { SizePipe } from '../components/size.pipe' ;
import { MailsStore, NO_FILTER } from '../state/mails.store' ;

@Component( {
  selector: 'mails-page',
  imports: [ AlertsDisplayComponent, DatePipe, MailStateComponent, ModalDialogComponent,
             PageTitleComponent, PageToolbarComponent, RouterLink, SizePipe,
             ToolbarActionComponent ],
  templateUrl: './mails-page.component.html',
  styleUrl: './mails-page.component.css'
} )
export class MailsPageComponent implements OnInit {

  protected store = inject( MailsStore ) ;
  private router = inject( Router ) ;

  protected isDeleting = signal( false ) ;

  ngOnInit() {
    this.store.load( 0 ) ;
  }

  protected open( page:'settings' | 'keys' ) {
    this.router.navigate( [ '/mail', page ] ) ;
  }

  protected showAll() {
    this.store.change( NO_FILTER ) ;
  }

  protected delete() {
    this.isDeleting.set( false ) ;
    this.store.delete() ;
  }

  protected valueOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }
}
