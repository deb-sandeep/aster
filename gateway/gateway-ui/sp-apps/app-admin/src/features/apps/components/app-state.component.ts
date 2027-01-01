import { Component, input } from '@angular/core' ;
import { AppState } from '../api/app-api.service' ;

export const APP_STATES:Record<AppState, string> = {
  STOPPED: 'Stopped',
  STOPPING: 'Stopping',
  STARTING: 'Starting',
  RUNNING: 'Running',
  UNHEALTHY: 'Unhealthy',
  CRASHING: 'Crashing',
  DOWN: 'Down',
  INVALID: 'Invalid',
} ;

@Component( {
  selector: 'app-state',
  styles: `
    .state::before {
        content: '';
        display: inline-block;
        width: 10px;
        height: 10px;
        margin-right: 6px;
        border-radius: 50%;
        background-color: #d00;
    }

    .RUNNING::before {
        background-color: #2a2;
    }

    .STARTING::before,
    .STOPPING::before {
        background-color: #e90;
    }

    .STOPPED::before {
        background-color: #888;
    }
  `,
  template: `
    @if( state(); as s ) {
      <span class="state {{ s }}">{{ texts[ s ] }}</span>
    }
    @else {
      Pages only
    }
  `
} )
export class AppStateComponent {

  state = input.required<AppState | null>() ;

  protected texts = APP_STATES ;
}
