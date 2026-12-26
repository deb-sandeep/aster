import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { BytesPipe } from '../../../shared/bytes.pipe' ;
import { BackupState } from '../api/overview-api.service' ;
import { OverviewStore } from '../state/overview.store' ;

const ICONS:Record<BackupState, string> = {
  OK: 'bi-check-circle-fill text-success',
  FAILED: 'bi-x-circle-fill text-danger',
  STALE: 'bi-exclamation-triangle-fill text-danger',
  NEVER: 'bi-exclamation-triangle-fill text-warning',
  WAITING: 'bi-hourglass-split text-secondary',
  NOT_CONFIGURED: 'bi-dash-circle text-secondary',
} ;

@Component( {
  selector: 'overview-page',
  imports: [ AlertsDisplayComponent, BytesPipe, DatePipe, PageTitleComponent, PageToolbarComponent,
             RouterLink, ToolbarActionComponent ],
  templateUrl: './overview-page.component.html',
  styleUrl: '../../../shared/summary.css'
} )
export class OverviewPageComponent implements OnInit {

  protected store = inject( OverviewStore ) ;
  protected icons = ICONS ;

  ngOnInit() {
    this.store.load() ;
  }
}
