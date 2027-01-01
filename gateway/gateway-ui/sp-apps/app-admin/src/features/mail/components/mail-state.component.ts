import { Component, computed, input } from '@angular/core' ;
import { MailState } from '../api/mail-api.service' ;

export const MAIL_STATES:Record<MailState, string> = {
  QUEUED: 'Waiting',
  SENDING: 'Sending',
  SENT: 'Sent',
  FAILED: 'Failed',
} ;

@Component( {
  selector: 'mail-state',
  template: `<span class="{{ state().toLowerCase() }}">{{ text() }}</span>` ,
  styles: `
    .sent {
        color: #2a2;
    }

    .failed {
        color: #a00;
        font-weight: bold;
    }

    .queued,
    .sending {
        color: #a60;
    }
  `
} )
export class MailStateComponent {

  state = input.required<MailState>() ;

  protected text = computed( () => MAIL_STATES[ this.state() ] ) ;
}
