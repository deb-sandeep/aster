import { Component, inject } from '@angular/core' ;
import { NgbAlert } from '@ng-bootstrap/ng-bootstrap/alert' ;
import { Alert } from './alert.service' ;

@Component( {
  selector: 'alerts-display',
  imports: [ NgbAlert ],
  styles: `
    .alerts-container {
        background-color: var(--page-title-bgcolor);
        padding: 3px;
    }
  `,
  template: `
    @if( alertService.alerts().length > 0 ) {
      <div class="alerts-container">
        @for( alert of alertService.alerts(); track alert.id ) {
          <ngb-alert [type]="alert.type"
                     (closed)="alertService.removeAlert( alert.id )">
            {{ alert.message }}
          </ngb-alert>
        }
      </div>
    }
  `
} )
export class AlertsDisplayComponent {
  protected alertService = inject( Alert.AlertService ) ;
}
