import { Component, computed, inject, input, signal } from '@angular/core' ;
import { ModalDialogComponent } from '@aster/client-core' ;
import { App, AppAction } from '../api/app-api.service' ;
import { AppsStore } from '../state/apps.store' ;

/** The buttons of one application. Asks before it interrupts anything. */
@Component( {
  selector: 'app-actions',
  imports: [ ModalDialogComponent ],
  styles: `
    button {
        margin-right: 6px;
    }

    .question {
        color: lightgrey;
        font-size: 15px;
        white-space: normal;
    }
  `,
  templateUrl: './app-actions.component.html'
} )
export class AppActionsComponent {

  app = input.required<App>() ;

  private store = inject( AppsStore ) ;

  protected question = signal<AppAction | null>( null ) ;

  protected isGateway = computed( () => this.app().id === 'gateway' ) ;
  protected runningJobs = computed( () => this.app().jobs.filter( j => j.overall === 'running' )
                                                         .map( j => j.name ).join( ', ' ) ) ;

  protected perform( action:AppAction ) {
    this.question.set( null ) ;
    this.store.perform( this.app(), action ) ;
  }
}
