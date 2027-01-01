import { Component, inject, OnInit, signal } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, ColumnHeaderComponent, PageTitleComponent,
         PageToolbarComponent, ToolbarActionComponent } from '@aster/client-core' ;
import { ListPagerComponent } from '../../../shared/components/paged-list/list-pager.component' ;
import { ListToolsComponent } from '../../../shared/components/paged-list/list-tools.component' ;
import { TierBadgeComponent } from '../../../shared/components/tier-badge.component' ;
import { Job } from '../../../shared/entities/hub' ;
import { actionText, seconds, whenText } from '../../../shared/entities/words' ;
import { AuditStore } from '../state/audit.store' ;

/** Every job that the hub was given, and for operators what people did. */
@Component( {
  selector: 'audit-page',
  imports: [ AlertsDisplayComponent, ColumnHeaderComponent, ListPagerComponent, ListToolsComponent,
             PageTitleComponent, PageToolbarComponent, RouterLink, TierBadgeComponent,
             ToolbarActionComponent ],
  templateUrl: './audit-page.component.html'
} )
export class AuditPageComponent implements OnInit {

  protected store = inject( AuditStore ) ;
  protected view = signal<'JOBS' | 'ACTIONS'>( 'JOBS' ) ;

  protected readonly actionText = actionText ;
  protected readonly whenText = whenText ;

  ngOnInit() {
    this.load() ;
  }

  protected show( view:'JOBS' | 'ACTIONS' ) {
    this.view.set( view ) ;
    this.load() ;
  }

  protected load() {
    if( this.view() === 'JOBS' ) {
      this.store.loadJobs() ;
    }
    else {
      this.store.loadEvents() ;
    }
  }

  protected took( j:Job ):string {
    return j.endedAt ? seconds( Date.parse( j.endedAt ) - Date.parse( j.createdAt ) ) : '–' ;
  }
}
