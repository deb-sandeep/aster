import { Component, input, output, signal } from '@angular/core' ;
import { ModalDialogComponent } from '@aster/client-core' ;

/** Shows a password that can't be read again later. */
@Component( {
  selector: 'one-time-password',
  imports: [ ModalDialogComponent ],
  template: `
    <modal-dialog title="One-time password"
                  [width]="380"
                  [height]="210"
                  [hideFooter]="true"
                  [show]="password() !== null"
                  (hide)="close()">
      <div class="text">
        <p>For <b>{{ loginName() }}</b>, who has to change it at the next login.
           It is shown only now.</p>
        <p class="password">{{ password() }}</p>
        <button type="button"
                class="btn btn-sm btn-info"
                (click)="copy()">
          {{ copied() ? 'Copied' : 'Copy' }}
        </button>
      </div>
    </modal-dialog>
  `,
  styles: `
    .text {
        color: lightgrey;
        font-size: 15px;
    }

    .password {
        color: white;
        font-family: Courier, monospace;
        font-size: 20px;
        user-select: all;
    }
  `
} )
export class OneTimePasswordComponent {

  loginName = input.required<string>() ;
  password = input.required<string | null>() ;
  closed = output<void>() ;

  protected copied = signal( false ) ;

  protected async copy() {
    await navigator.clipboard.writeText( this.password() ?? '' ) ;
    this.copied.set( true ) ;
  }

  protected close() {
    this.copied.set( false ) ;
    this.closed.emit() ;
  }
}
