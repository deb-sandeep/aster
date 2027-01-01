import { Component, inject, OnInit } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent, ToolbarActionComponent } from '@aster/client-core' ;
import { Job } from '../../../shared/entities/hub' ;
import { seconds, textOf, whenText } from '../../../shared/entities/words' ;
import { AuditStore } from '../state/audit.store' ;

const DAY_MS = 24 * 3600 * 1000 ;

/** Every job that the hub was ever given. */
@Component( {
  selector: 'audit-page',
  imports: [ AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent, RouterLink, ToolbarActionComponent ],
  templateUrl: './audit-page.component.html'
} )
export class AuditPageComponent implements OnInit {

  protected store = inject( AuditStore ) ;

  protected readonly seconds = seconds ;
  protected readonly textOf = textOf ;
  protected readonly whenText = whenText ;
  protected readonly states = [ 'WAITING', 'RUNNING', 'DONE', 'FAILED', 'CANCELLED' ] ;

  ngOnInit() {
    this.store.load() ;
  }

  protected took( j:Job ):string {
    return j.endedAt ? seconds( Date.parse( j.endedAt ) - Date.parse( j.createdAt ) ) : '–' ;
  }

  // Days of the browser, and the last one counts in full
  protected setFrom( event:Event ) {
    const day = textOf( event ) ;
    this.store.set( { from: day ? new Date( `${day}T00:00:00` ).toISOString() : undefined } ) ;
  }

  protected setTo( event:Event ) {
    const day = textOf( event ) ;
    this.store.set( {
      to: day ? new Date( new Date( `${day}T00:00:00` ).getTime() + DAY_MS ).toISOString() : undefined,
    } ) ;
  }
}
