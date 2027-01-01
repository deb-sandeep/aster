import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit } from '@angular/core' ;
import { AlertsDisplayComponent, choiceColumn, ColumnHeaderComponent, dateColumn,
         numberColumn, PageTitleComponent, PageToolbarComponent, TableView, textColumn,
         ToolbarActionComponent } from '@aster/client-core' ;
import { BytesPipe } from '../../../shared/bytes.pipe' ;
import { RunsTableComponent } from '../../../shared/runs-table.component' ;
import { DatabaseInfo } from '../api/database-api.service' ;
import { DatabasesStore } from '../state/databases.store' ;

@Component( {
  selector: 'databases-page',
  imports: [ AlertsDisplayComponent, BytesPipe, ColumnHeaderComponent, DatePipe,
             PageTitleComponent, PageToolbarComponent, RunsTableComponent,
             ToolbarActionComponent ],
  templateUrl: './databases-page.component.html',
  styleUrls: [ '../../../shared/summary.css', './databases-page.component.css' ]
} )
export class DatabasesPageComponent implements OnInit {

  protected store = inject( DatabasesStore ) ;

  protected table = new TableView<DatabaseInfo>( () => this.store.info()?.databases ?? [], {
    name: textColumn( d => d.name ),
    server: choiceColumn( d => d.server ),
    latest: dateColumn( d => d.restorePoints[ 0 ]?.takenAt ),
    oldest: dateColumn( d => d.restorePoints.at( -1 )?.takenAt ),
    size: numberColumn( d => d.restorePoints[ 0 ]?.bytes, 'MB', 1024 * 1024 ),
    points: numberColumn( d => d.restorePoints.length ),
  } ) ;

  ngOnInit() {
    this.store.load() ;
  }
}
