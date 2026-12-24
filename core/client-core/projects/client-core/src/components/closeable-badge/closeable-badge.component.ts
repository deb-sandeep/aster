import { Component, computed, input, output } from '@angular/core' ;
import { getContrastingTextColor } from '../../util/color-util' ;

@Component( {
  selector: 'closeable-badge',
  template: `
    <div class="closeable-badge"
         [class.muted]="muted()"
         [class.no-close]="!closeable()"
         [style.background-color]="color() ?? null"
         [style.color]="textColor()">
      <ng-content>{{ text() }}</ng-content>

      @if( closeable() ) {
        <button type="button"
                class="btn-close close-btn"
                aria-label="Remove"
                (click)="close.emit()"></button>
      }
    </div>
  `,
  styles: `
    .closeable-badge {
        display: inline-block;
        background-color: #d3e0fd;
        padding: 1px 3px 1px 15px;
        margin: 0 3px 0 3px;
        color: #0736c0;
        font-weight: bold;
        border-radius: 10px;
    }

    .closeable-badge.no-close {
        padding-right: 15px;
    }

    /* A badge standing in for something the user didn't set directly. */
    .closeable-badge.muted {
        opacity: 0.55;
        font-weight: normal;
        font-style: italic;
    }

    .close-btn {
        width: 5px;
        height: 5px;
        padding: 2px 0 2px 25px;
        position: relative;
        vertical-align: middle;
    }
  `
} )
export class CloseableBadgeComponent {

  // Shown when nothing is projected into the badge.
  text = input( '' ) ;
  color = input<string | null>() ;

  // Without the close button, the badge only shows its text.
  closeable = input( true ) ;

  // Shown faded, for a badge the user can't remove directly.
  muted = input( false ) ;

  close = output<void>() ;

  protected textColor = computed( () => getContrastingTextColor( this.color() ) ) ;
}
