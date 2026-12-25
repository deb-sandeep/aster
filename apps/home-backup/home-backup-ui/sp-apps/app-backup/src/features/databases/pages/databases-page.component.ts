import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit } from '@angular/core' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { BytesPipe } from '../../../shared/bytes.pipe' ;
import { RunsTableComponent } from '../../../shared/runs-table.component' ;
import { DatabasesStore } from '../state/databases.store' ;

@Component( {
  selector: 'databases-page',
  imports: [ AlertsDisplayComponent, BytesPipe, DatePipe, PageTitleComponent, PageToolbarComponent,
             RunsTableComponent, ToolbarActionComponent ],
  templateUrl: './databases-page.component.html',
  styleUrls: [ '../../../shared/summary.css', './databases-page.component.css' ]
} )
export class DatabasesPageComponent implements OnInit {

  protected store = inject( DatabasesStore ) ;

  ngOnInit() {
    this.store.load() ;
  }
}
