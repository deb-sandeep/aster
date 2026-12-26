import { DatePipe } from '@angular/common' ;
import { Component, computed, inject, OnInit, signal } from '@angular/core' ;
import { DomSanitizer } from '@angular/platform-browser' ;
import { ActivatedRoute, Router } from '@angular/router' ;
import { AlertsDisplayComponent, ModalDialogComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { MailStateComponent } from '../components/mail-state.component' ;
import { SizePipe } from '../components/size.pipe' ;
import { MailStore } from '../state/mail.store' ;

@Component( {
  selector: 'mail-page',
  imports: [ AlertsDisplayComponent, DatePipe, MailStateComponent, ModalDialogComponent,
             PageTitleComponent, PageToolbarComponent, SizePipe, ToolbarActionComponent ],
  templateUrl: './mail-page.component.html',
  styleUrl: './mail-page.component.css'
} )
export class MailPageComponent implements OnInit {

  protected store = inject( MailStore ) ;
  private router = inject( Router ) ;
  private sanitizer = inject( DomSanitizer ) ;
  private id = Number( inject( ActivatedRoute ).snapshot.paramMap.get( 'id' ) ) ;

  // Our own address, with a number in it. The frame and the server keep what it shows from doing anything
  protected frameUrl = computed( () =>
    this.sanitizer.bypassSecurityTrustResourceUrl( this.store.htmlUrl( this.id ) ) ) ;

  protected isDeleting = signal( false ) ;

  ngOnInit() {
    this.store.load( this.id ) ;
  }

  protected back() {
    this.router.navigate( [ '/mail' ] ) ;
  }

  protected resend() {
    this.store.resend( this.id ) ;
  }

  protected async delete() {
    this.isDeleting.set( false ) ;
    if( await this.store.delete( this.id ) ) {
      this.back() ;
    }
  }
}
