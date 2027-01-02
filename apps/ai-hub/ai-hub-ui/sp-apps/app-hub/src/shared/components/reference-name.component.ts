import { Component, input } from '@angular/core' ;

/** The name of a model, an alias or a gateway, with a badge if it can't be used now. */
@Component( {
  selector: 'reference-name',
  // No space at the end, since a comma can follow
  template: `{{ name() }}@if( inactive(); as why ) {&ngsp;<span class="badge"
            [title]="why">not active</span>}`,
  styles: `
    .badge {
        background-color: #6c757d;
        font-size: 11px;
        font-weight: normal;
    }
  `
} )
export class ReferenceNameComponent {
  name = input.required<string>() ;
  // Why it isn't active, or null
  inactive = input.required<string | null>() ;
}
