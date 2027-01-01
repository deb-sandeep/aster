import { DatePipe } from '@angular/common' ;
import { Component, computed, inject, OnDestroy, OnInit, signal } from '@angular/core' ;
import { ActivatedRoute, Route } from '@angular/router' ;
import { Alert } from '../components/alerts-display/alert.service' ;
import { AlertsDisplayComponent } from '../components/alerts-display/alerts-display.component' ;
import { ColumnHeaderComponent } from '../components/column-header/column-header.component' ;
import { ModalDialogComponent } from '../components/modal-dialog/modal-dialog.component' ;
import { PageTitleComponent } from '../components/page-title/page-title.component' ;
import { PageToolbarComponent } from '../components/page-toolbar/page-toolbar.component' ;
import { ToolbarActionComponent } from '../components/toolbar-action/toolbar-action.component' ;
import { DurationPipe } from '../pipes/duration.pipe' ;
import { SessionService } from '../session/session.service' ;
import { JobResult, JobRun } from './job-api.service' ;
import { countRuns, durationOf, isRunning, JobsStore, scheduleOf, starterOf } from './jobs.store' ;

type DeleteChoice = 'selected' | 'found' ;

const RESULT_ICONS:Record<JobResult, string> = {
  RUNNING: 'bi-hourglass-split text-primary',
  SUCCESS: 'bi-check-circle-fill text-success',
  FAILURE: 'bi-x-circle-fill text-danger',
} ;

/**
 * The application's jobs and their history, as a route that any application
 * can add. The user needs a login.
 *
 * @param actionRole Who can run jobs and delete history. Leave it out if every
 *                   user can. This only disables the buttons: the rule that
 *                   counts is the one in app.json.
 */
export function jobsRoute( path = 'jobs', actionRole?:string ):Route {
  return {
    path,
    title: 'Jobs',
    component: JobsPageComponent,
    data: { actionRole },
    providers: [ JobsStore, Alert.AlertService ],
  } ;
}

@Component( {
  selector: 'jobs-page',
  imports: [ AlertsDisplayComponent, ColumnHeaderComponent, DatePipe, DurationPipe,
             ModalDialogComponent, PageTitleComponent, PageToolbarComponent,
             ToolbarActionComponent ],
  templateUrl: './jobs-page.component.html',
  styleUrl: './jobs-page.component.css'
} )
export class JobsPageComponent implements OnInit, OnDestroy {

  protected store = inject( JobsStore ) ;
  protected isRunning = isRunning ;
  protected countRuns = countRuns ;
  protected durationOf = durationOf ;
  protected scheduleOf = scheduleOf ;
  protected starterOf = starterOf ;

  private session = inject( SessionService ) ;
  private actionRole:string | undefined = inject( ActivatedRoute ).snapshot.data[ 'actionRole' ] ;

  protected canAct = computed(
    () => !this.actionRole || this.session.hasRole( this.actionRole ) ) ;

  protected shownRun = signal<JobRun | null>( null ) ;
  protected deleting = signal<DeleteChoice | null>( null ) ;

  protected deleteQuestion = computed( () => {
    if( this.deleting() === 'selected' ) {
      return `Delete the selected ${countRuns( this.store.selectedIds().size )}?` ;
    }
    const found = countRuns( this.store.runPage().totalRuns ) ;
    return this.store.isFoundFiltered() ? `Delete what was found, ${found}?`
                                   : `Delete the whole history, ${found}?` ;
  } ) ;

  ngOnInit() {
    this.store.open() ;
  }

  ngOnDestroy() {
    this.store.close() ;
  }

  protected iconOf( result:JobResult ):string {
    return RESULT_ICONS[ result ] ;
  }

  protected firstLine( text:string | null ):string {
    return text?.split( '\n', 1 )[ 0 ] ?? '' ;
  }

  protected async confirmDelete() {
    const what = this.deleting() ;
    this.deleting.set( null ) ;
    if( what === 'selected' ) {
      await this.store.deleteSelected() ;
    }
    else {
      await this.store.deleteAllFound() ;
    }
  }
}
