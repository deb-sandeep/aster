import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit, signal } from '@angular/core' ;
import { Router } from '@angular/router' ;
import { AlertsDisplayComponent, ColumnHeaderComponent, dateColumn,
         ModalDialogComponent, PageTitleComponent, PageToolbarComponent, TableView,
         textColumn, ToolbarActionComponent } from '@aster/client-core' ;
import { MailKey } from '../api/mail-api.service' ;
import { MailKeysStore } from '../state/mail-keys.store' ;

@Component( {
  selector: 'mail-keys-page',
  imports: [ AlertsDisplayComponent, ColumnHeaderComponent, DatePipe,
             ModalDialogComponent, PageTitleComponent, PageToolbarComponent,
             ToolbarActionComponent ],
  templateUrl: './mail-keys-page.component.html',
  styleUrl: './mail-keys-page.component.css'
} )
export class MailKeysPageComponent implements OnInit {

  protected store = inject( MailKeysStore ) ;
  private router = inject( Router ) ;

  protected table = new TableView<MailKey>( () => this.store.keys(), {
    name: textColumn( k => k.name ),
    created: dateColumn( k => k.createdAt ),
    used: dateColumn( k => k.lastUsedAt ),
    revoked: dateColumn( k => k.revokedAt ),
  } ) ;

  protected name = signal<string | null>( null ) ;
  protected messages = signal<string[]>( [] ) ;
  // Shown once
  protected newKey = signal<string | null>( null ) ;
  protected isCopied = signal( false ) ;
  protected revoking = signal<MailKey | null>( null ) ;

  protected example = `curl --cacert aster-ca.crt ${location.origin}/api/gateway/Mail \\
     -H "Authorization: Bearer $ASTER_MAIL_KEY" \\
     -F "subject=Disk check" \\
     -F "text=All disks are fine." \\
     -F "html=<report.html" \\
     -F "inline=@usage.png" \\
     -F "attachment=@report.pdf"` ;

  ngOnInit() {
    this.store.load() ;
  }

  protected back() {
    this.router.navigate( [ '/mail' ] ) ;
  }

  protected ask() {
    this.messages.set( [] ) ;
    this.name.set( '' ) ;
  }

  protected async create() {
    try {
      const key = await this.store.create( this.name() ?? '' ) ;
      this.name.set( null ) ;
      this.isCopied.set( false ) ;
      this.newKey.set( key ) ;
    }
    catch( e ) {
      this.messages.set( [ `ERROR: ${e}` ] ) ;
    }
  }

  protected async copy() {
    await navigator.clipboard.writeText( this.newKey() ?? '' ) ;
    this.isCopied.set( true ) ;
  }

  protected revoke( key:MailKey ) {
    this.revoking.set( null ) ;
    this.store.revoke( key ) ;
  }

  protected valueOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }
}
