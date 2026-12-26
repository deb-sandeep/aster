import { Component, input, output } from '@angular/core' ;
import { ModalDialogComponent } from '@aster/client-core' ;

/** Asks before something that can't be undone. Create it only while it is open. */
@Component( {
  selector: 'confirm-dialog',
  imports: [ ModalDialogComponent ],
  template: `
    <modal-dialog [title]="title()"
                  [width]="400"
                  [height]="190"
                  [show]="true"
                  (hide)="closed.emit()"
                  (confirm)="confirmed.emit()">
      <p>{{ text() }}</p>
      <span confirm-btn-text>{{ action() }}</span>
    </modal-dialog>
  `
} )
export class ConfirmDialogComponent {

  title = input.required<string>() ;
  text = input.required<string>() ;
  action = input.required<string>() ;

  closed = output<void>() ;
  confirmed = output<void>() ;
}
