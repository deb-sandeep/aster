import { Component, inject, input } from '@angular/core' ;
import { Item } from '../api/launchpad-admin-api.service' ;
import { LaunchpadAdminStore } from '../state/launchpad-admin.store' ;

// Hiding it would leave no way back
const ALWAYS_SHOWN = 'tile:gateway/admin/launchpad' ;

/** Up, down and hide, for one section, group or tile. */
@Component( {
  selector: 'item-buttons',
  template: `
    <button type="button"
            class="btn btn-sm btn-light"
            [attr.aria-label]="'Move ' + name() + ' up'"
            [disabled]="isFirst()"
            (click)="store.move( item().key, -1 )">
      <span class="bi bi-arrow-up"></span>
    </button>
    <button type="button"
            class="btn btn-sm btn-light"
            [attr.aria-label]="'Move ' + name() + ' down'"
            [disabled]="isLast()"
            (click)="store.move( item().key, 1 )">
      <span class="bi bi-arrow-down"></span>
    </button>
    <button type="button"
            class="btn btn-sm btn-light"
            [attr.aria-label]="( item().hidden ? 'Show ' : 'Hide ' ) + name()"
            [disabled]="item().key === alwaysShown"
            (click)="store.toggleHidden( item().key )">
      <span class="bi {{ item().hidden ? 'bi-eye-slash' : 'bi-eye' }}"></span>
    </button>
  `
} )
export class ItemButtonsComponent {

  item = input.required<Item>() ;
  name = input.required<string>() ;
  isFirst = input.required<boolean>() ;
  isLast = input.required<boolean>() ;

  protected store = inject( LaunchpadAdminStore ) ;
  protected alwaysShown = ALWAYS_SHOWN ;
}
