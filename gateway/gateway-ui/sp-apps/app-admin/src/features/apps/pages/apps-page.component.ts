import { Component, inject, OnDestroy, OnInit } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, choiceColumn, ColumnHeaderComponent, numberColumn,
         PageTitleComponent, PageToolbarComponent, TableView, textColumn,
         ToolbarActionComponent } from '@aster/client-core' ;
import { App } from '../api/app-api.service' ;
import { AppActionsComponent } from '../components/app-actions.component' ;
import { APP_STATES, AppStateComponent } from '../components/app-state.component' ;
import { AppsStore } from '../state/apps.store' ;
import { UptimePipe } from '../components/uptime.pipe' ;

@Component( {
  selector: 'apps-page',
  imports: [ AlertsDisplayComponent, AppActionsComponent, AppStateComponent,
             ColumnHeaderComponent, PageTitleComponent, PageToolbarComponent,
             RouterLink, ToolbarActionComponent, UptimePipe ],
  templateUrl: './apps-page.component.html',
  styleUrl: './app.css'
} )
export class AppsPageComponent implements OnInit, OnDestroy {

  protected store = inject( AppsStore ) ;

  protected table = new TableView<App>( () => this.store.apps(), {
    name: textColumn( a => a.name ),
    state: choiceColumn( a => a.state ? APP_STATES[ a.state ] : 'Pages only' ),
    version: textColumn( a => a.version ),
    uptime: numberColumn( a => a.uptimeSeconds, 'hours', 3600 ),
    memory: numberColumn( a => a.memoryMb, 'MB' ),
    jobs: textColumn( a => this.problemsOf( a ) ),
  } ) ;

  ngOnInit() {
    this.store.open() ;
  }

  ngOnDestroy() {
    this.store.close() ;
  }

  protected problemsOf( app:App ):string {
    return app.jobs.filter( j => j.problem )
                   .map( j => `${j.name} ${j.problem === 'JOB_OVERDUE' ? 'overdue' : 'failed'}` )
                   .join( ', ' ) ;
  }
}
