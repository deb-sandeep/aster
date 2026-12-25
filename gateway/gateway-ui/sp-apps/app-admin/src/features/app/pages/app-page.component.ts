import { DatePipe } from '@angular/common' ;
import { Component, computed, inject, OnDestroy, OnInit } from '@angular/core' ;
import { ActivatedRoute, Router } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { LogViewComponent } from '../components/log-view.component' ;
import { AppActionsComponent } from '../components/app-actions.component' ;
import { AppStateComponent } from '../components/app-state.component' ;
import { AppsStore } from '../state/apps.store' ;
import { UptimePipe } from '../components/uptime.pipe' ;

@Component( {
  selector: 'app-page',
  imports: [ AlertsDisplayComponent, AppActionsComponent, AppStateComponent, DatePipe, LogViewComponent,
             PageTitleComponent, PageToolbarComponent, ToolbarActionComponent, UptimePipe ],
  templateUrl: './app-page.component.html',
  styleUrl: './app.css'
} )
export class AppPageComponent implements OnInit, OnDestroy {

  protected store = inject( AppsStore ) ;
  private router = inject( Router ) ;
  private id = inject( ActivatedRoute ).snapshot.paramMap.get( 'id' ) ;

  protected app = computed( () => this.store.apps().find( a => a.id === this.id ) ) ;
  protected isMissing = computed( () => this.store.apps().length > 0 && !this.app() ) ;

  ngOnInit() {
    this.store.open() ;
  }

  ngOnDestroy() {
    this.store.close() ;
  }

  protected back() {
    this.router.navigate( [ '/apps' ] ) ;
  }
}
