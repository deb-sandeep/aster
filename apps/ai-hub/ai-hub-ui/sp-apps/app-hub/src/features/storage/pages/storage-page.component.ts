import { Component, computed, inject, OnInit, signal } from '@angular/core' ;
import { AlertsDisplayComponent, ColumnHeaderComponent, Columns, numberColumn,
         PageTitleComponent, PageToolbarComponent, TableView, textColumn,
         ToolbarActionComponent } from '@aster/client-core' ;
import { ConfirmDialogComponent } from '../../../shared/components/confirm-dialog.component' ;
import { Size } from '../../../shared/entities/hub' ;
import { bytesText, count, isChecked, textOf } from '../../../shared/entities/words' ;
import { StorageStore } from '../state/storage.store' ;

const SIZES:Columns<Size> = {
  name: textColumn( s => s.name ),
  count: numberColumn( s => s.count ),
  bytes: numberColumn( s => s.bytes, 'MB', 1_000_000 ),
} ;

/** How much the audit takes, how long there is space, and how to make some. */
@Component( {
  selector: 'storage-page',
  imports: [ AlertsDisplayComponent, ColumnHeaderComponent, ConfirmDialogComponent, PageTitleComponent, PageToolbarComponent,
             ToolbarActionComponent ],
  templateUrl: './storage-page.component.html',
} )
export class StoragePageComponent implements OnInit {

  protected store = inject( StorageStore ) ;
  protected isAsking = signal( false ) ;
  protected sizes = [
    { title: 'What', table: new TableView( () => this.store.overview()?.byKind ?? [], SIZES ) },
    { title: 'Applications', table: new TableView( () => this.store.overview()?.byApp ?? [], SIZES ) },
    { title: 'Months', table: new TableView( () => this.store.overview()?.byMonth ?? [], SIZES ) },
  ] ;

  protected readonly bytesText = bytesText ;
  protected readonly count = count ;
  protected readonly isChecked = isChecked ;
  protected readonly textOf = textOf ;

  protected question = computed( () => {
    const r = this.store.request() ;
    const jobs = `${count( this.store.preview()?.count ?? 0 )} jobs from ${r.from} to ${r.to}` ;
    return r.rows ? `Everything about ${jobs} will be deleted. Reports keep the requests, tokens and costs of each day.`
                  : `Prompts, replies, images and recordings of ${jobs} will be deleted. Times, tokens and costs stay.` ;
  } ) ;

  ngOnInit() {
    this.store.load() ;
  }

  protected lasts( days:number | null ):string {
    if( days === null ) return 'Not known yet' ;
    if( days > 3650 ) return 'Over 10 years' ;
    return days > 730 ? `${Math.floor( days / 365 )} years` : `${count( Math.floor( days ) )} days` ;
  }

  protected async prune() {
    this.isAsking.set( false ) ;
    await this.store.prune() ;
  }
}
