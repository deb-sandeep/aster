import { Component, input } from '@angular/core' ;
import { Attempt } from '../entities/hub' ;
import { count, dollars, seconds, TIER_NAMES, timeText } from '../entities/words' ;
import { choice, number, TableView, text } from '../state/table-view' ;
import { ColumnHeaderComponent } from './column-header.component' ;
import { TierBadgeComponent } from './tier-badge.component' ;

/** Which models worked on a job, and why each was chosen. */
@Component( {
  selector: 'attempts-table',
  imports: [ ColumnHeaderComponent, TierBadgeComponent ],
  template: `
    <div class="scroll">
      <table class="table table-sm">
        <thead>
          <tr>
            <th column="number"
                label="#"
                [table]="table"></th>
            <th column="began"
                label="Began"
                [table]="table"></th>
            <th column="model"
                label="Model"
                [table]="table"></th>
            <th column="tier"
                label="Tier"
                [table]="table"></th>
            <th column="reason"
                label="Chosen"
                [table]="table"></th>
            <th column="outcome"
                label="Outcome"
                [table]="table"></th>
            <th column="took"
                class="amount"
                label="Took"
                [table]="table"></th>
            <th column="in"
                class="amount"
                label="Tokens in"
                [table]="table"></th>
            <th column="out"
                class="amount"
                label="Out"
                [table]="table"></th>
            <th column="cost"
                class="amount"
                label="Cost"
                [table]="table"></th>
          </tr>
        </thead>
        <tbody>
          @for( a of table.rows(); track a.number ) {
            <tr>
              <td>{{ a.number }}</td>
              <td>{{ timeText( a.startedAt ) }}</td>
              <td>{{ a.model }}</td>
              <td>
                <tier-badge [tier]="a.tier"></tier-badge>
              </td>
              <td>{{ a.reason }}</td>
              <td>{{ outcomeOf( a ) }}</td>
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
              <td colspan="10">{{ table.isFiltered() ? 'Nothing matches the filters' : 'No model was asked' }}</td>
            </tr>
          }
        </tbody>
      </table>
    </div>
  `
} )
export class AttemptsTableComponent {

  attempts = input.required<Attempt[]>() ;

  protected table = new TableView<Attempt>( () => this.attempts(), {
    number: number( a => a.number ),
    began: text( a => a.startedAt, a => timeText( a.startedAt ) ),
    model: text( a => a.model ),
    tier: choice( a => TIER_NAMES[ a.tier ] ),
    reason: text( a => a.reason ),
    outcome: text( a => this.outcomeOf( a ) ),
    took: number( a => a.elapsedMs, 'seconds', 1000 ),
    in: number( a => a.tokensIn ),
    out: number( a => a.tokensOut ),
    cost: number( a => a.cost, 'dollars' ),
  } ) ;

  protected readonly count = count ;
  protected readonly dollars = dollars ;
  protected readonly seconds = seconds ;
  protected readonly timeText = timeText ;

  protected outcomeOf( a:Attempt ):string {
    return a.failure ?? ( a.outcome === 'OK' ? 'OK' : a.outcome.toLowerCase() ) ;
  }
}
