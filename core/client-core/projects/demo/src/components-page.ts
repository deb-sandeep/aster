import { Component, DestroyRef, inject, signal } from '@angular/core' ;
import { Alert, AlertsDisplayComponent, CloseableBadgeComponent, EditableInputComponent,
         ModalDialogComponent, ModalWaitService, PageTitleComponent, PageToolbarComponent,
         SessionService, ToolbarActionComponent } from '@aster/client-core' ;

/** Every component, for a look in the browser. */
@Component( {
  selector: 'components-page',
  imports: [ AlertsDisplayComponent, CloseableBadgeComponent, EditableInputComponent,
             ModalDialogComponent, PageTitleComponent, PageToolbarComponent,
             ToolbarActionComponent ],
  template: `
    <page-title></page-title>
    <page-toolbar>
      <toolbar-action name="Dialog"
                      icon="window"
                      bsStyle="primary"
                      (action)="dialog.set( true )"></toolbar-action>
      <toolbar-action name="Alert"
                      (action)="alerts.success( 'Saved' )"></toolbar-action>
      <toolbar-action type="spacer"></toolbar-action>
      <toolbar-action type="checkbox"
                      name="Checkbox"
                      (toggled)="alerts.info( 'Checked: ' + $event )"></toolbar-action>
      <toolbar-action type="spacer"></toolbar-action>
      <toolbar-action name="Wait 2 seconds"
                      (action)="wait()"></toolbar-action>
      <toolbar-action type="checkbox"
                      name="Pretend there is unsaved work"
                      (toggled)="unsaved = $event"></toolbar-action>
    </page-toolbar>
    <alerts-display></alerts-display>
    <div class="page-content">
      <closeable-badge text="Badge"></closeable-badge>
      <closeable-badge text="Coloured" color="#1f7a4d"></closeable-badge>
      <closeable-badge text="Muted" [muted]="true" [closeable]="false"></closeable-badge>
      <editable-input [target]="note()"
                      attribute="text"
                      (save)="note.set( { text: $event.attributeValue } )"></editable-input>
    </div>
    <modal-dialog title="Dialog"
                  [height]="250"
                  [show]="dialog()"
                  [(messages)]="messages"
                  (hide)="dialog.set( false )"
                  (confirm)="messages.set( [ 'ERROR: Nothing to save', 'WARN: Careful', 'Just so you know' ] )">
      <input type="text">
      <span confirm-btn-text>Save</span>
    </modal-dialog>
  `
} )
export class ComponentsPage {
  protected alerts = inject( Alert.AlertService ) ;
  protected dialog = signal( false ) ;
  protected messages = signal<string[]>( [] ) ;
  protected note = signal( { text: 'Double click to edit' } ) ;
  protected unsaved = false ;

  private waitSvc = inject( ModalWaitService ) ;

  constructor() {
    inject( DestroyRef ).onDestroy(
      inject( SessionService ).addUnsavedCheck( () => this.unsaved ) ) ;
  }

  protected wait() {
    this.waitSvc.begin() ;
    setTimeout( () => this.waitSvc.end(), 2000 ) ;
  }
}
