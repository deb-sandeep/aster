import { DatePipe, DecimalPipe } from '@angular/common' ;
import { Component, effect, inject, untracked } from '@angular/core' ;
import { toSignal } from '@angular/core/rxjs-interop' ;
import { ActivatedRoute, RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { MonthCalendarComponent } from '../components/month-calendar.component' ;
import { ScreenshotsStore } from '../state/screenshots.store' ;

@Component( {
  selector: 'month-page',
  imports: [ AlertsDisplayComponent, DatePipe, DecimalPipe, MonthCalendarComponent, PageTitleComponent,
             PageToolbarComponent, RouterLink, ToolbarActionComponent ],
  templateUrl: './month-page.component.html',
  styleUrl: './browse-page.css'
} )
export class MonthPageComponent {

  protected store = inject( ScreenshotsStore ) ;
  protected params = toSignal( inject( ActivatedRoute ).paramMap, { requireSync: true } ) ;

  constructor() {
    effect( () => {
      const month = this.params().get( 'month' )! ;
      untracked( () => this.store.loadMonth( month ) ) ;
    } ) ;
  }

  protected refresh() {
    this.store.loadMonth( this.params().get( 'month' )! ) ;
  }
}
