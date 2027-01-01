import { afterNextRender, Component, ElementRef, input, output, viewChild } from '@angular/core' ;
import { choiceColumn, ColumnHeaderComponent, dateColumn, ModalDialogComponent,
         TableView, textColumn } from '@aster/client-core' ;
import { Version } from '../entities/hub' ;
import { whenText } from '../entities/words' ;

/** Earlier versions of a configuration. Create it only while it is open. */
@Component( {
  selector: 'versions-dialog',
  imports: [ ColumnHeaderComponent, ModalDialogComponent ],
  template: `
    <modal-dialog title="Versions"
                  [show]="true"
                  [hideFooter]="true"
                  (hide)="closed.emit()">
      <div #content>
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
      </div>
    </modal-dialog>
  `
} )
export class VersionsDialogComponent {

  versions = input.required<Version[]>() ;
  current = input.required<number | null>() ;

  closed = output<void>() ;
  restore = output<number>() ;

  protected table = new TableView<Version>( () => this.versions(), {
    at: dateColumn( v => v.createdAt ),
    by: choiceColumn( v => v.createdBy ),
    note: textColumn( v => v.note ),
  } ) ;

  private content = viewChild.required<ElementRef<HTMLElement>>( 'content' ) ;

  protected readonly whenText = whenText ;

  constructor() {
    // Keeps its first size, so that the dialog doesn't move while its table is filtered
    afterNextRender( () => {
      const { style, offsetWidth, offsetHeight } = this.content().nativeElement ;
      style.minWidth = `${offsetWidth}px` ;
      style.minHeight = `${offsetHeight}px` ;
    } ) ;
  }
}
