import { Component, computed, inject, input } from '@angular/core' ;
import { RouterLink, RouterLinkActive } from '@angular/router' ;
import { MenuItem } from '../../app/app-config' ;
import { SessionService } from '../../session/session.service' ;

/** Highlights the item whose route the address is in. */
@Component( {
  selector: 'feature-menubar',
  imports: [ RouterLink, RouterLinkActive ],
  templateUrl: './feature-menubar.component.html',
  styleUrl: './feature-menubar.component.css'
} )
export class FeatureMenubarComponent {

  private session = inject( SessionService ) ;

  items = input<MenuItem[]>( [] ) ;

  protected visibleItems = computed(
    () => this.items().filter( i => !i.role || this.session.hasRole( i.role ) ) ) ;
}
