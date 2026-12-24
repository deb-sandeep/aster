import { Component, inject } from '@angular/core' ;
import { RouterOutlet } from '@angular/router' ;
import { FeatureMenubarComponent } from '../components/feature-menubar/feature-menubar.component' ;
import { ModalDialogComponent } from '../components/modal-dialog/modal-dialog.component' ;
import { ModalWaitComponent } from '../components/modal-wait/modal-wait.component' ;
import { PageHeaderComponent } from '../components/page-header/page-header.component' ;
import { SessionService } from '../session/session.service' ;
import { ASTER_APP } from './app-config' ;

/** The frame around every application's features. */
@Component( {
  selector: 'app-root',
  imports: [ FeatureMenubarComponent, ModalDialogComponent, ModalWaitComponent,
             PageHeaderComponent, RouterOutlet ],
  template: `
    <modal-wait></modal-wait>
    <page-header [title]="app.title"></page-header>

    @if( app.menu; as menu ) {
      <feature-menubar [items]="menu"></feature-menubar>
    }
    <div class="feature-page-body"
         [class.without-menubar]="!app.menu">
      <router-outlet></router-outlet>
    </div>
    <modal-dialog title="Session expired"
                  [width]="420"
                  [height]="190"
                  [show]="session.isExpired()"
                  (hide)="session.dismissExpired()"
                  (confirm)="session.login()">
      <p class="expired-text">
        You have unsaved changes. Cancel to copy them first. Logging in reloads
        this page, and they will be lost.
      </p>
      <span confirm-btn-text>Log in</span>
    </modal-dialog>
  `,
  styles: `
    .expired-text {
        color: lightgrey;
        font-size: 15px;
    }
  `
} )
export class AppShellComponent {
  protected app = inject( ASTER_APP ) ;
  protected session = inject( SessionService ) ;
}
