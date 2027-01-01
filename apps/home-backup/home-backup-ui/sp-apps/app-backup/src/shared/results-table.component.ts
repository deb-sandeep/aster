import { DatePipe } from '@angular/common' ;
import { Component, computed, input } from '@angular/core' ;
import { choiceColumn, ColumnHeaderComponent, dateColumn, DurationPipe, numberColumn,
         TableView, textColumn } from '@aster/client-core' ;
import { BytesPipe } from './bytes.pipe' ;
import { BackupResult } from './result-api.service' ;

/** One row for each result, for kinds whose runs have only one. */
@Component( {
  selector: 'results-table',
  imports: [ BytesPipe, ColumnHeaderComponent, DatePipe, DurationPipe ],
  templateUrl: './results-table.component.html',
  styleUrl: './summary.css',
  styles: `
    .message {
        min-width: 240px;
        overflow-wrap: anywhere;
        white-space: pre-line;
    }
  `
} )
export class ResultsTableComponent {

  results = input.required<BackupResult[]>() ;

  // Not every kind of backup has them
  showFiles = input( false ) ;

  protected hasMessages = computed( () => this.results().some( result => result.message ) ) ;

  protected table = new TableView<BackupResult>( () => this.results(), {
    started: dateColumn( r => r.startedAt ),
    result: choiceColumn( r => r.success ? 'Succeeded' : 'Failed' ),
    took: numberColumn( r => this.durationOf( r ), 'seconds', 1000 ),
    files: numberColumn( r => r.files ),
    size: numberColumn( r => r.bytes, 'MB', 1024 * 1024 ),
    remarks: textColumn( r => r.message ),
  } ) ;

  protected durationOf( result:BackupResult ):number {
    return Date.parse( result.endedAt ) - Date.parse( result.startedAt ) ;
  }
}
