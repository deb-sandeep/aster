import { Component, computed, inject, OnInit, signal } from '@angular/core' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent, ToolbarActionComponent } from '@aster/client-core' ;
import { ColumnHeaderComponent } from '../../../shared/components/column-header.component' ;
import { ConfirmDialogComponent } from '../../../shared/components/confirm-dialog.component' ;
import { Size } from '../../../shared/entities/hub' ;
import { bytesText, count, isChecked, textOf } from '../../../shared/entities/words' ;
import { Columns, number, TableView, text } from '../../../shared/state/table-view' ;
import { StorageStore } from '../state/storage.store' ;

const SIZES:Columns<Size> = {
  name: text( s => s.name ),
  count: number( s => s.count ),
  bytes: number( s => s.bytes, 'MB', 1_000_000 ),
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
    return r.rows ? `Everything about ${jobs} will be deleted. Reports lose them too.`
                  : `Prompts, replies and images of ${jobs} will be deleted. Times, tokens and costs stay.` ;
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
