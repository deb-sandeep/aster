import { Component, inject, OnInit } from '@angular/core' ;
import { Router } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { MailSecurity } from '../api/mail-api.service' ;
import { MailSettingsStore } from '../state/mail-settings.store' ;

@Component( {
  selector: 'mail-settings-page',
  imports: [ AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
             ToolbarActionComponent ],
  templateUrl: './mail-settings-page.component.html',
  styleUrl: './mail-settings-page.component.css'
} )
export class MailSettingsPageComponent implements OnInit {

  protected store = inject( MailSettingsStore ) ;
  private router = inject( Router ) ;

  ngOnInit() {
    this.store.load() ;
  }

  protected back() {
    this.router.navigate( [ '/mail' ] ) ;
  }

  /** The usual port comes with it. */
  protected setSecurity( event:Event ) {
    const security = this.valueOf( event ) as MailSecurity ;
    this.store.change( {
      security,
      port: security === 'TLS' ? 465 : 587,
    } ) ;
  }

  protected valueOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }

  protected numberOf( event:Event ):number {
    return Number( this.valueOf( event ) ) || 0 ;
  }

  protected isChecked( event:Event ):boolean {
    return ( event.target as HTMLInputElement ).checked ;
  }
}
