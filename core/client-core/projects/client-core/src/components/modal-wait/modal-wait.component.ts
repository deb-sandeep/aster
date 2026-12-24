import { Component, inject } from '@angular/core' ;
import { ModalWaitService } from './modal-wait.service' ;

@Component( {
  selector: 'modal-wait',
  styles: `
    .modal-wait {
        position: fixed;
        inset: 0;
        z-index: 1000;
        display: flex;
        align-items: center;
        justify-content: center;
        background-color: rgba(10, 10, 10, 0.65);
    }

    .wheel {
        width: 70px;
        height: 70px;
        border: 8px solid rgba(255, 255, 255, 0.25);
        border-top-color: wheat;
        border-radius: 50%;
        animation: turn 1s linear infinite;
    }

    @keyframes turn {
        to { transform: rotate(360deg); }
    }
  `,
  template: `
    @if( modalWaitSvc.isWaiting() ) {
      <div class="modal-wait"
           role="status"
           aria-label="Waiting">
        <div class="wheel"></div>
      </div>
    }
  `
} )
export class ModalWaitComponent {
  protected modalWaitSvc = inject( ModalWaitService ) ;
}
