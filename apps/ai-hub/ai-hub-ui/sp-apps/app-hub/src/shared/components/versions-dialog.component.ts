import { Component, input, output } from '@angular/core' ;
import { ModalDialogComponent } from '@aster/client-core' ;
import { Version } from '../entities/hub' ;
import { whenText } from '../entities/words' ;

/** Earlier versions of a configuration. Create it only while it is open. */
@Component( {
  selector: 'versions-dialog',
  imports: [ ModalDialogComponent ],
  template: `
    <modal-dialog title="Versions"
                  [width]="640"
                  [height]="480"
                  [show]="true"
                  [hideFooter]="true"
                  (hide)="closed.emit()">
      <table class="table table-sm">
        <tbody>
          @for( v of versions(); track v.id ) {
            <tr>
              <td>{{ whenText( v.createdAt ) }}</td>
              <td>{{ v.createdBy }}</td>
              <td>{{ v.note }}</td>
              <td>
                @if( v.id === current() ) {
                  In force
                }
                @else {
                  <button type="button"
                          class="btn btn-sm btn-outline-secondary"
                          (click)="restore.emit( v.id )">
                    Restore
                  </button>
                }
              </td>
            </tr>
          }
          @empty {
            <tr>
              <td>Nothing was changed yet</td>
            </tr>
          }
        </tbody>
      </table>
    </modal-dialog>
  `
} )
export class VersionsDialogComponent {

  versions = input.required<Version[]>() ;
  current = input.required<number | null>() ;

  closed = output<void>() ;
  restore = output<number>() ;

  protected readonly whenText = whenText ;
}
