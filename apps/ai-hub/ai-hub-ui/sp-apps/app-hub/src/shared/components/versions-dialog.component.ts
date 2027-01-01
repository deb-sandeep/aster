import { Component, input, output } from '@angular/core' ;
import { ModalDialogComponent } from '@aster/client-core' ;
import { Version } from '../entities/hub' ;
import { whenText } from '../entities/words' ;
import { choice, date, TableView, text } from '../state/table-view' ;
import { ColumnHeaderComponent } from './column-header.component' ;

/** Earlier versions of a configuration. Create it only while it is open. */
@Component( {
  selector: 'versions-dialog',
  imports: [ ColumnHeaderComponent, ModalDialogComponent ],
  template: `
    <modal-dialog title="Versions"
                  [width]="640"
                  [height]="480"
                  [show]="true"
                  [hideFooter]="true"
                  (hide)="closed.emit()">
      <table class="table table-sm">
        <thead>
          <tr>
            <th column="at"
                label="Saved"
                [table]="table"></th>
            <th column="by"
                label="Saved by"
                [table]="table"></th>
            <th column="note"
                label="Change"
                [table]="table"></th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          @for( v of table.rows(); track v.id ) {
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
              <td colspan="4">{{ table.isFiltered() ? 'Nothing matches the filters' : 'Nothing was changed yet' }}</td>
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

  protected table = new TableView<Version>( () => this.versions(), {
    at: date( v => v.createdAt ),
    by: choice( v => v.createdBy ),
    note: text( v => v.note ),
  } ) ;

  protected readonly whenText = whenText ;
}
