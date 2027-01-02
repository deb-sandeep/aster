import { Component, computed, input } from '@angular/core' ;
import { choiceColumn, ColumnHeaderComponent, numberColumn, TableView, textColumn } from '@aster/client-core' ;
import { Attempt } from '../entities/hub' ;
import { count, dollars, seconds, TIER_NAMES, timeText } from '../entities/words' ;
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
            @if( hasSpeech() ) {
              <th column="speech"
                  class="amount"
                  label="Speech"
                  [table]="table"></th>
            }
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
              @if( hasSpeech() ) {
                <td class="amount">{{ seconds( a.audioMs ) }}</td>
              }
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
              <td colspan="11">{{ table.isFiltered() ? 'Nothing matches the filters' : 'No model was asked' }}</td>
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
    number: numberColumn( a => a.number ),
    began: textColumn( a => a.startedAt, a => timeText( a.startedAt ) ),
    model: textColumn( a => a.model ),
    tier: choiceColumn( a => TIER_NAMES[ a.tier ] ),
    reason: textColumn( a => a.reason ),
    outcome: textColumn( a => this.outcomeOf( a ) ),
    took: numberColumn( a => a.elapsedMs, 'seconds', 1000 ),
    in: numberColumn( a => a.tokensIn ),
    out: numberColumn( a => a.tokensOut ),
    speech: numberColumn( a => a.audioMs, 'seconds', 1000 ),
    cost: numberColumn( a => a.cost, 'dollars' ),
  } ) ;

  protected hasSpeech = computed( () => this.attempts().some( a => a.audioMs !== null ) ) ;

  protected readonly count = count ;
  protected readonly dollars = dollars ;
  protected readonly seconds = seconds ;
  protected readonly timeText = timeText ;

  protected outcomeOf( a:Attempt ):string {
    return a.failure ?? ( a.outcome === 'OK' ? 'OK' : a.outcome.toLowerCase() ) ;
  }
}
