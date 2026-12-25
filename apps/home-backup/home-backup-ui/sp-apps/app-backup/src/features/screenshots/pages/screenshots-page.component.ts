import { DatePipe, DecimalPipe } from '@angular/common' ;
import { Component, computed, inject, OnInit } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { BytesPipe } from '../../../shared/bytes.pipe' ;
import { ResultsTableComponent } from '../../../shared/results-table.component' ;
import { ScreenshotApiService } from '../api/screenshot-api.service' ;
import { weekOf } from '../state/calendar' ;
import { ScreenshotsStore } from '../state/screenshots.store' ;

@Component( {
  selector: 'screenshots-page',
  imports: [ AlertsDisplayComponent, BytesPipe, DatePipe, DecimalPipe, PageTitleComponent,
             PageToolbarComponent, ResultsTableComponent, RouterLink, ToolbarActionComponent ],
  templateUrl: './screenshots-page.component.html',
  styleUrls: [ '../../../shared/summary.css', './screenshots-page.component.css' ]
} )
export class ScreenshotsPageComponent implements OnInit {

  protected store = inject( ScreenshotsStore ) ;
  private api = inject( ScreenshotApiService ) ;

  /** Address and picture of the newest one. Its time is like 2026-01-31T14:25:00. */
  protected newest = computed( () => {
    const newest = this.store.summary()?.newest ;
    if( !newest ) return null ;

    const date = newest.slice( 0, 10 ) ;
    const time = newest.slice( 11 ).replaceAll( ':', '' ).padEnd( 6, '0' ).slice( 0, 6 ) ;
    return {
      link: [ date.slice( 0, 7 ), 'week', weekOf( date ) ],
      query: { at: newest.slice( 0, 13 ) },
      imageUrl: this.api.imageUrl( { date, time } ),
    } ;
  } ) ;

  ngOnInit() {
    this.store.loadSummary() ;
  }
}
