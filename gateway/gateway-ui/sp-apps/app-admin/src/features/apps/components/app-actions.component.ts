import { Component, computed, inject, input, signal } from '@angular/core' ;
import { ModalDialogComponent } from '@aster/client-core' ;
import { NgbTooltip } from '@ng-bootstrap/ng-bootstrap' ;
import { App, AppAction } from '../api/app-api.service' ;
import { AppsStore } from '../state/apps.store' ;

const NOT_HERE = 'Not available on a development machine: applications are started from the IDE.' ;

/** The buttons of one application. Asks before it interrupts anything. */
@Component( {
  selector: 'app-actions',
  imports: [ ModalDialogComponent, NgbTooltip ],
  styles: `
    button {
        margin-right: 6px;
        padding: 1px 8px;
        font-size: 12px;
    }

    .buttons {
        display: inline-block;
    }

    .question {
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

  protected readonly NOT_HERE = NOT_HERE ;

  protected hasServer = computed( () => this.app().state !== null && this.app().state !== 'INVALID' ) ;
  protected isGateway = computed( () => this.app().id === 'gateway' ) ;
  protected runningJobs = computed( () => this.app().jobs.filter( j => j.overall === 'running' )
                                                         .map( j => j.name ).join( ', ' ) ) ;

  protected perform( action:AppAction ) {
    this.question.set( null ) ;
    this.store.perform( this.app(), action ) ;
  }
}
