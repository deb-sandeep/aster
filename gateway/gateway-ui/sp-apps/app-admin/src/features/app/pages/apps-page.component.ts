import { Component, inject, OnDestroy, OnInit } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { App } from '../api/app-api.service' ;
import { AppActionsComponent } from '../components/app-actions.component' ;
import { AppStateComponent } from '../components/app-state.component' ;
import { AppsStore } from '../state/apps.store' ;
import { UptimePipe } from '../components/uptime.pipe' ;

@Component( {
  selector: 'apps-page',
  imports: [ AlertsDisplayComponent, AppActionsComponent, AppStateComponent, PageTitleComponent,
             PageToolbarComponent, RouterLink, ToolbarActionComponent, UptimePipe ],
  templateUrl: './apps-page.component.html',
  styleUrl: './app.css'
} )
export class AppsPageComponent implements OnInit, OnDestroy {

  protected store = inject( AppsStore ) ;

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
