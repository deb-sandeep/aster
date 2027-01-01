import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, ColumnHeaderComponent, dateColumn, numberColumn,
         PageTitleComponent, PageToolbarComponent, TableView, textColumn,
         ToolbarActionComponent } from '@aster/client-core' ;
import { BytesPipe } from '../../../shared/bytes.pipe' ;
import { BackupState, KindOverview } from '../api/overview-api.service' ;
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
  imports: [ AlertsDisplayComponent, BytesPipe, ColumnHeaderComponent, DatePipe,
             PageTitleComponent, PageToolbarComponent, RouterLink,
             ToolbarActionComponent ],
  templateUrl: './overview-page.component.html',
  styleUrl: '../../../shared/summary.css'
} )
export class OverviewPageComponent implements OnInit {

  protected store = inject( OverviewStore ) ;
  protected icons = ICONS ;

  protected table = new TableView<KindOverview>( () => this.store.kinds(), {
    name: textColumn( k => k.name ),
    state: textColumn( k => k.status.headline ),
    latest: dateColumn( k => k.status.lastSuccess ),
    next: dateColumn( k => k.nextRun ),
    size: numberColumn( k => k.status.bytes, 'MB', 1024 * 1024 ),
  } ) ;

  ngOnInit() {
    this.store.load() ;
  }
}
