import { DatePipe } from '@angular/common' ;
import { Component, computed, input } from '@angular/core' ;
import { daysBetween, mondays, monthStarts } from '../entities/day' ;
import { Day } from '../entities/meds' ;

/**
 * STOCK, ORDER and PLACED are covered days, the last by what is on its way. SHORT ends too early,
 * GAP has nothing, and GOAL lies over them.
 */
export type SegmentKind = 'STOCK' | 'ORDER' | 'PLACED' | 'SHORT' | 'GAP' | 'GOAL' ;

export interface Segment {
  kind:SegmentKind ;
  from:Day ;
  // The first day after it. Null if that is far away
  to:Day | null ;
  title:string ;
}

/** Where a day is, in percent of the width. */
function percentOf( day:Day | null, from:Day, to:Day ):number {
  if( day === null ) return 100 ;
  return Math.max( 0, Math.min( 100, daysBetween( from, day ) * 100 / daysBetween( from, to ) ) ) ;
}

/** Days as a bar, with a line for each Monday and each month. */
@Component( {
  selector: 'time-line',
  template: `
    <div class="track">
      @for( part of parts(); track $index ) {
        <div class="part {{ part.kind }}"
             [title]="part.title"
             [style.left.%]="part.left"
             [style.width.%]="part.width"></div>
      }

      @for( left of weeks(); track left ) {
        <div class="week"
             [style.left.%]="left"></div>
      }

      @for( left of months(); track left ) {
        <div class="month"
             [style.left.%]="left"></div>
      }

      @if( marked(); as day ) {
        <div class="marked-day"
             [title]="markedTitle()"
             [style.left.%]="leftOf( day )"></div>
      }
    </div>
  `,
  styleUrl: './timeline.component.css'
} )
export class TimelineComponent {

  from = input.required<Day>() ;
  to = input.required<Day>() ;
  segments = input.required<Segment[]>() ;
  // Gets a red line
  marked = input<Day | null>( null ) ;
  markedTitle = input( '' ) ;

  protected parts = computed( () => this.segments().map( s => {
    const left = percentOf( s.from, this.from(), this.to() ) ;
    return {
      kind: s.kind.toLowerCase(),
      title: s.title,
      left,
      width: Math.max( 0, percentOf( s.to, this.from(), this.to() ) - left ),
    } ;
  } ) ) ;

  protected weeks = computed( () => this.place( mondays( this.from(), this.to() ) ) ) ;
  protected months = computed( () => this.place( monthStarts( this.from(), this.to() ) ) ) ;

  private place( days:Day[] ):number[] {
    return days.map( d => this.leftOf( d ) ) ;
  }

  protected leftOf( day:Day ):number {
    return percentOf( day, this.from(), this.to() ) ;
  }
}

/** The names of the months, above bars of the same width. */
@Component( {
  selector: 'time-scale',
  imports: [ DatePipe ],
  template: `
    <div class="scale">
      @for( month of months(); track month.day ) {
        <span class="month-label"
              [style.left.%]="month.left">{{ month.day | date:'d MMM' }}</span>
      }
    </div>
  `,
  styleUrl: './timeline.component.css'
} )
export class TimeScaleComponent {

  from = input.required<Day>() ;
  to = input.required<Day>() ;

  protected months = computed( () => monthStarts( this.from(), this.to() ).map( day => ( {
    day,
    left: percentOf( day, this.from(), this.to() ),
  } ) ) ) ;
}
