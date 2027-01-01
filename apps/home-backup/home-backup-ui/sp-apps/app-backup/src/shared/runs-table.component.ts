import { DatePipe } from '@angular/common' ;
import { Component, computed, input, output } from '@angular/core' ;
import { choiceColumn, ColumnHeaderComponent, dateColumn, DurationPipe, numberColumn,
         TableView, textColumn } from '@aster/client-core' ;
import { BytesPipe } from './bytes.pipe' ;
import { BackupRun } from './result-api.service' ;

/** One row for each run, which opens to show what it did for each item. */
@Component( {
  selector: 'runs-table',
  imports: [ BytesPipe, ColumnHeaderComponent, DatePipe, DurationPipe ],
  templateUrl: './runs-table.component.html',
  styleUrls: [ './summary.css', './runs-table.component.css' ]
} )
export class RunsTableComponent {

  runs = input.required<BackupRun[]>() ;

  /** Heading of the items' column, such as "Databases". */
  itemsName = input.required<string>() ;

  /** Start times of the runs that are open. */
  opened = input.required<ReadonlySet<string>>() ;
  toggled = output<string>() ;

  protected table = new TableView<BackupRun>( () => this.runs(), {
    started: dateColumn( r => r.startedAt ),
    result: choiceColumn( r => r.success ? 'Succeeded' : 'Failed' ),
    items: numberColumn( r => this.goodOf( r ) ),
    took: numberColumn( r => this.durationOf( r ), 'seconds', 1000 ),
    size: numberColumn( r => r.bytes, 'MB', 1024 * 1024 ),
    remarks: textColumn( r => [ this.failedOf( r ), ...r.results.map( x => x.message ?? '' ) ].join( ' ' ).trim() ),
  } ) ;

  // Only if there is something to read: a failed run, or a remark in an open one. It also
  // stays while it is filtered, so that the filter can be cleared
  protected hasRemarks = computed( () => 'remarks' in this.table.filters() || this.runs().some(
    run => !run.success ||
           this.opened().has( run.startedAt ) && run.results.some( result => result.message ) ) ) ;

  private goodOf( run:BackupRun ):number {
    return run.results.filter( result => result.success ).length ;
  }

  protected countOf( run:BackupRun ):string {
    const good = this.goodOf( run ) ;
    return run.success ? `${good}` : `${good} of ${run.results.length}` ;
  }

  protected failedOf( run:BackupRun ):string {
    const failed = run.results.filter( result => !result.success ).map( result => result.item ) ;
    return failed.length === 0 ? '' : `Failed: ${failed.join( ', ' )}` ;
  }

  protected iconOf( success:boolean ):string {
    return success ? 'bi-check-circle-fill text-success' : 'bi-x-circle-fill text-danger' ;
  }

  protected durationOf( timed:{ startedAt:string ; endedAt:string } ):number {
    return Date.parse( timed.endedAt ) - Date.parse( timed.startedAt ) ;
  }
}
