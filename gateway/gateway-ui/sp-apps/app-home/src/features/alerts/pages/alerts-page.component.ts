import { DatePipe } from '@angular/common' ;
import { Component, inject, OnDestroy, OnInit } from '@angular/core' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent, SessionService,
         ToolbarActionComponent } from '@aster/client-core' ;
import { AlertSeverity, AlertView } from '../api/alert-api.service' ;
import { AlertsStore } from '../state/alerts.store' ;

const SEVERITIES:Record<AlertSeverity, { text:string ; icon:string }> = {
  CRITICAL: { text: 'Critical', icon: 'exclamation-octagon-fill' },
  ERROR: { text: 'Error', icon: 'x-circle-fill' },
  WARNING: { text: 'Warning', icon: 'exclamation-triangle-fill' },
  INFO: { text: 'Info', icon: 'info-circle-fill' },
} ;

@Component( {
  selector: 'alerts-page',
  imports: [ AlertsDisplayComponent, DatePipe, PageTitleComponent, PageToolbarComponent,
             ToolbarActionComponent ],
  templateUrl: './alerts-page.component.html',
  styleUrl: './alerts-page.component.css'
} )
export class AlertsPageComponent implements OnInit, OnDestroy {

  protected store = inject( AlertsStore ) ;
  protected session = inject( SessionService ) ;

  protected readonly views:{ id:AlertView ; name:string }[] = [
    { id: '', name: 'All' },
    { id: 'open', name: 'Open' },
    { id: 'unread', name: 'Unread' },
    { id: 'pinned', name: 'Pinned' },
  ] ;
  protected readonly severities = Object.entries( SEVERITIES )
      .map( ( [ id, s ] ) => ( { id, name: s.text } ) ) ;

  ngOnInit() {
    const user = this.session.user() ;
    if( !user || user.mustChangePassword ) {
      this.session.login() ;
      return ;
    }
    this.store.open() ;
  }

  ngOnDestroy() {
    this.store.close() ;
  }

  protected severityOf( severity:AlertSeverity ) {
    return SEVERITIES[ severity ] ;
  }

  protected valueOf( event:Event ):string {
    return ( event.target as HTMLSelectElement ).value ;
  }
}
