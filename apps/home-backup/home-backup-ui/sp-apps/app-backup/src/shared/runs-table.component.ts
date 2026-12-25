import { DatePipe } from '@angular/common' ;
import { Component, computed, input, output } from '@angular/core' ;
import { DurationPipe } from '@aster/client-core' ;
import { BytesPipe } from './bytes.pipe' ;
import { BackupRun } from './result-api.service' ;

/** One row for each run, which opens to show what it did for each item. */
@Component( {
  selector: 'runs-table',
  imports: [ BytesPipe, DatePipe, DurationPipe ],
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

  // Only if there is something to read: a failed run, or a remark in an open one
  protected hasRemarks = computed( () => this.runs().some(
    run => !run.success ||
           this.opened().has( run.startedAt ) && run.results.some( result => result.message ) ) ) ;

  protected countOf( run:BackupRun ):string {
    const good = run.results.filter( result => result.success ).length ;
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
