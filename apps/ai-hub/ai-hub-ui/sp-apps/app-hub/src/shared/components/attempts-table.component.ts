import { Component, input } from '@angular/core' ;
import { Attempt } from '../entities/hub' ;
import { count, dollars, seconds, timeText } from '../entities/words' ;
import { TierBadgeComponent } from './tier-badge.component' ;

/** Which models worked on a job, and why each was chosen. */
@Component( {
  selector: 'attempts-table',
  imports: [ TierBadgeComponent ],
  template: `
    <div class="scroll">
      <table class="table table-sm">
        <thead>
          <tr>
            <th>#</th>
            <th>Began</th>
            <th>Model</th>
            <th>Tier</th>
            <th>Chosen</th>
            <th>Outcome</th>
            <th class="amount">Took</th>
            <th class="amount">Tokens in</th>
            <th class="amount">Out</th>
            <th class="amount">Cost</th>
          </tr>
        </thead>
        <tbody>
          @for( a of attempts(); track a.number ) {
            <tr>
              <td>{{ a.number }}</td>
              <td>{{ timeText( a.startedAt ) }}</td>
              <td>{{ a.model }}</td>
              <td>
                <tier-badge [tier]="a.tier"></tier-badge>
              </td>
              <td>{{ a.reason }}</td>
              <td>{{ a.failure ?? ( a.outcome === 'OK' ? 'OK' : a.outcome.toLowerCase() ) }}</td>
              <td class="amount">{{ seconds( a.elapsedMs ) }}</td>
              <td class="amount">
                {{ a.tokensIn === null ? '–' : count( a.tokensIn ) }}
                @if( a.tokensCached ) {
                  <div class="hint">{{ count( a.tokensCached ) }} cached</div>
                }
              </td>
              <td class="amount">
                {{ a.tokensOut === null ? '–' : count( a.tokensOut ) }}
                @if( a.tokensReasoning ) {
                  <div class="hint">{{ count( a.tokensReasoning ) }} reasoning</div>
                }
              </td>
              <td class="amount">
                {{ dollars( a.cost ) }}
                @if( a.costSource === 'ESTIMATED' && a.cost ) {
                  <div class="hint">estimated</div>
                }
              </td>
            </tr>
          }
          @empty {
            <tr>
              <td colspan="10">No model was asked</td>
            </tr>
          }
        </tbody>
      </table>
    </div>
  `
} )
export class AttemptsTableComponent {

  attempts = input.required<Attempt[]>() ;

  protected readonly count = count ;
  protected readonly dollars = dollars ;
  protected readonly seconds = seconds ;
  protected readonly timeText = timeText ;
}
