import { Component, computed, input, output, signal } from '@angular/core' ;
import { count, textOf } from '../../entities/words' ;
import { PagedList } from '../../state/paged-list' ;
import { ConfirmDialogComponent } from '../confirm-dialog.component' ;
import { ListPagerComponent } from './list-pager.component' ;

export type DeleteChoice = 'selected' | 'found' ;

/** What is above a list: the search, the number found, deleting and the pages. */
@Component( {
  selector: 'list-tools',
  imports: [ ConfirmDialogComponent, ListPagerComponent ],
  templateUrl: './list-tools.component.html',
  styleUrl: './list-tools.component.css'
} )
export class ListToolsComponent {

  // Of any rows
  list = input.required<PagedList<any>>() ;
  // What a row is, for one and for more
  nouns = input.required<[ string, string ]>() ;
  canDelete = input( false ) ;
  // What else has to be known before deleting
  warning = input( '' ) ;

  deleting = output<DeleteChoice>() ;

  protected asked = signal<DeleteChoice | null>( null ) ;

  protected question = computed( () => {
    const all = this.counted( this.list().total() ) ;
    const what = this.asked() === 'selected' ? `Delete the selected ${this.counted( this.list().selected().size )}?`
                                             : this.list().isFiltered() ? `Delete what was found, ${all}, on all pages?`
                                                                        : `Delete the whole list, ${all}?` ;
    return `${what} This can't be undone. ${this.warning()}`.trim() ;
  } ) ;

  protected readonly count = count ;
  protected readonly textOf = textOf ;

  protected counted( n:number ):string {
    return `${count( n )} ${this.nouns()[ n === 1 ? 0 : 1 ]}` ;
  }

  protected confirm() {
    const choice = this.asked()! ;
    this.asked.set( null ) ;
    this.deleting.emit( choice ) ;
  }
}
