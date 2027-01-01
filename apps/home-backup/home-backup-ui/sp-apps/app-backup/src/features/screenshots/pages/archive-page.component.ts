import { DatePipe, DecimalPipe } from '@angular/common' ;
import { Component, computed, inject, OnInit } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, ColumnHeaderComponent, dateColumn, numberColumn,
         PageTitleComponent, PageToolbarComponent, TableView, ToolbarActionComponent } from '@aster/client-core' ;
import { BytesPipe } from '../../../shared/bytes.pipe' ;
import { ResultsTableComponent } from '../../../shared/results-table.component' ;
import { MonthInfo, ScreenshotApiService } from '../api/screenshot-api.service' ;
import { ScreenshotsStore } from '../state/screenshots.store' ;

/** The backup behind the films: how much there is, and the runs that fetched it. */
@Component( {
  selector: 'archive-page',
  imports: [ AlertsDisplayComponent, BytesPipe, ColumnHeaderComponent, DatePipe,
             DecimalPipe, PageTitleComponent, PageToolbarComponent,
             ResultsTableComponent, RouterLink, ToolbarActionComponent ],
  templateUrl: './archive-page.component.html',
  styleUrls: [ '../../../shared/summary.css', './archive-page.component.css' ]
} )
export class ArchivePageComponent implements OnInit {

  protected store = inject( ScreenshotsStore ) ;
  private api = inject( ScreenshotApiService ) ;

  /** Address and picture of the newest one. Its time is like 2026-01-31T14:25:00. */
  protected newest = computed( () => {
    const newest = this.store.summary()?.newest ;
    if( !newest ) return null ;

    const date = newest.slice( 0, 10 ) ;
    const time = newest.slice( 11 ).replaceAll( ':', '' ).padEnd( 6, '0' ).slice( 0, 6 ) ;
    return {
      link: [ '/screenshots/day', date ],
      imageUrl: this.api.imageUrl( {
        date,
        time,
      } ),
    } ;
  } ) ;

  protected months = new TableView<MonthInfo>( () => this.store.summary()?.months ?? [], {
    month: dateColumn( m => `${m.month}-01T00:00:00` ),
    count: numberColumn( m => m.count ),
    size: numberColumn( m => m.bytes, 'MB', 1024 * 1024 ),
  } ) ;

  ngOnInit() {
    this.store.loadSummary() ;
  }
}
