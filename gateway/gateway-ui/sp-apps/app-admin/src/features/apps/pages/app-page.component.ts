import { DatePipe } from '@angular/common' ;
import { Component, computed, inject, OnDestroy, OnInit } from '@angular/core' ;
import { ActivatedRoute, Router } from '@angular/router' ;
import { AlertsDisplayComponent, ColumnHeaderComponent, dateColumn, PageTitleComponent,
         PageToolbarComponent, TableView, textColumn, ToolbarActionComponent } from '@aster/client-core' ;
import { Job } from '../api/app-api.service' ;
import { LogViewComponent } from '../components/log-view.component' ;
import { AppActionsComponent } from '../components/app-actions.component' ;
import { AppStateComponent } from '../components/app-state.component' ;
import { AppsStore } from '../state/apps.store' ;
import { UptimePipe } from '../components/uptime.pipe' ;

@Component( {
  selector: 'app-page',
  imports: [ AlertsDisplayComponent, AppActionsComponent, AppStateComponent,
             ColumnHeaderComponent, DatePipe, LogViewComponent, PageTitleComponent,
             PageToolbarComponent, ToolbarActionComponent, UptimePipe ],
  templateUrl: './app-page.component.html',
  styleUrl: './app.css'
} )
export class AppPageComponent implements OnInit, OnDestroy {

  protected store = inject( AppsStore ) ;
  private router = inject( Router ) ;
  private id = inject( ActivatedRoute ).snapshot.paramMap.get( 'id' ) ;

  protected app = computed( () => this.store.apps().find( a => a.id === this.id ) ) ;
  protected isMissing = computed( () => this.store.apps().length > 0 && !this.app() ) ;

  protected jobTable = new TableView<Job>( () => this.app()?.jobs ?? [], {
    name: textColumn( j => j.name ),
    result: textColumn( j => this.resultOf( j ) ),
    last: dateColumn( j => j.lastStart ),
    next: dateColumn( j => j.nextRun ),
  } ) ;

  ngOnInit() {
    this.store.open() ;
  }

  ngOnDestroy() {
    this.store.close() ;
  }

  protected resultOf( job:Job ):string | null {
    if( job.problem === 'JOB_OVERDUE' ) return 'Overdue' ;
    return job.overall === 'running' ? 'Running' : job.headline ;
  }

  protected back() {
    this.router.navigate( [ '/apps' ] ) ;
  }
}
