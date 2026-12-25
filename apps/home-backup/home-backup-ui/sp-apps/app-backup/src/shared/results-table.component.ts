import { DatePipe } from '@angular/common' ;
import { Component, computed, input } from '@angular/core' ;
import { DurationPipe } from '@aster/client-core' ;
import { BytesPipe } from './bytes.pipe' ;
import { BackupResult } from './result-api.service' ;

@Component( {
  selector: 'results-table',
  imports: [ BytesPipe, DatePipe, DurationPipe ],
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

  // Headings of the columns that not every kind of backup has
  itemName = input<string>() ;
  showFiles = input( false ) ;

  protected hasMessages = computed( () => this.results().some( result => result.message ) ) ;

  protected durationOf( result:BackupResult ):number {
    return Date.parse( result.endedAt ) - Date.parse( result.startedAt ) ;
  }
}
