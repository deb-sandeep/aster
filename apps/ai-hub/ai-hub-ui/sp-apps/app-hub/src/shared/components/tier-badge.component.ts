import { Component, computed, input } from '@angular/core' ;
import { Tier } from '../entities/hub' ;
import { TIER_NAMES } from '../entities/words' ;

/** Where a model runs, and whether it costs money. */
@Component( {
  selector: 'tier-badge',
  template: `
    <span class="tier">
      <span class="tier-dot {{ tier() }}"></span>
      {{ name() }}
    </span>
  `,
  styles: `
    .tier {
        white-space: nowrap;
    }
  `
} )
export class TierBadgeComponent {
  tier = input.required<Tier>() ;
  protected name = computed( () => TIER_NAMES[ this.tier() ] ) ;
}
