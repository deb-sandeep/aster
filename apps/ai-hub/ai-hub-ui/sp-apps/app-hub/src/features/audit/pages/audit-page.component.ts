import { Component, inject, OnInit } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent, ToolbarActionComponent } from '@aster/client-core' ;
import { ColumnHeaderComponent } from '../../../shared/components/column-header.component' ;
import { TierBadgeComponent } from '../../../shared/components/tier-badge.component' ;
import { Job } from '../../../shared/entities/hub' ;
import { seconds, whenText } from '../../../shared/entities/words' ;
import { AuditStore } from '../state/audit.store' ;

/** Every job that the hub was ever given. */
@Component( {
  selector: 'audit-page',
  imports: [ AlertsDisplayComponent, ColumnHeaderComponent, PageTitleComponent, PageToolbarComponent, RouterLink,
             TierBadgeComponent, ToolbarActionComponent ],
  templateUrl: './audit-page.component.html'
} )
export class AuditPageComponent implements OnInit {

  protected store = inject( AuditStore ) ;

  protected readonly seconds = seconds ;
  protected readonly whenText = whenText ;

  ngOnInit() {
    this.store.load() ;
  }

  protected took( j:Job ):string {
    return j.endedAt ? seconds( Date.parse( j.endedAt ) - Date.parse( j.createdAt ) ) : '–' ;
  }
}
