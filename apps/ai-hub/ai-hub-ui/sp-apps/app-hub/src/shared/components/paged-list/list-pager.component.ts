import { Component, computed, input } from '@angular/core' ;
import { count } from '../../entities/words' ;
import { PagedList } from '../../state/paged-list' ;

/** Goes through the pages of a list. Nothing is shown if there is only one. */
@Component( {
  selector: 'list-pager',
  templateUrl: './list-pager.component.html',
  styles: `
    div {
        display: flex;
        align-items: center;
        gap: 4px;
        white-space: nowrap;
    }

    span {
        padding: 0 6px;
    }
  `
} )
export class ListPagerComponent {

  // Of any rows
  list = input.required<PagedList<any>>() ;

  protected steps = computed( () => {
    const page = this.list().page() ;
    const last = this.list().pages() - 1 ;
    return {
      back: [ { to: 0, icon: 'bi-chevron-double-left', label: 'First page' }, { to: page - 1, icon: 'bi-chevron-left', label: 'Previous page' } ],
      on: [ { to: page + 1, icon: 'bi-chevron-right', label: 'Next page' }, { to: last, icon: 'bi-chevron-double-right', label: 'Last page' } ],
      isFirst: page === 0,
      isLast: page >= last,
    } ;
  } ) ;

  protected readonly count = count ;
}
