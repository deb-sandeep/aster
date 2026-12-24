import { Component, inject, input, signal } from '@angular/core' ;
import { takeUntilDestroyed } from '@angular/core/rxjs-interop' ;
import { ActivatedRoute, NavigationEnd, NavigationStart, Router } from '@angular/router' ;
import { PageTitleService } from './page-title.service' ;

@Component( {
  selector: 'page-title',
  // Three sections: the title; a toolbar ([toolbar] content) right after it;
  // and the remaining content (e.g. an info button) at the right end.
  //
  // By default the title takes the free width. Given titleSizes, it is instead
  // as wide as the widest of them and the current title — hidden copies stacked
  // in one grid cell set the width — so the toolbar moves only for a title
  // longer than all of them. A title past the max width is truncated, with the
  // full text on hover.
  template: `
    <div class="page-title">
      @let title = pageTitle() + pageTitleSvc.additionalTitle() ;
      <span class="page-title-text"
            [class.sized]="titleSizes().length > 0">
        <span class="page-title-label"
              [title]="title">
          {{ title }}
        </span>
        @for( size of titleSizes(); track $index ) {
          <span class="page-title-sizer">{{ pageTitle() + size }}</span>
        }

        @if( titleSizes().length > 0 ) {
          <span class="page-title-sizer">{{ title }}</span>
        }
      </span>
      <span class="page-title-toolbar">
        <ng-content select="[toolbar]"></ng-content>
      </span>
      <span class="page-title-actions">
        <ng-content></ng-content>
      </span>
    </div>
  `,
  styles: `
    .page-title {
        width: calc(100vw - var(--feature-menubar-width));
        height: var(--page-title-height);
        background-color: var(--page-title-bgcolor);
        color: var(--page-title-fgcolor);
        font-size: 18px;
        padding-left: 10px;
        padding-right: 10px;
        border-top: 1px solid var(--page-toolbar-bgcolor);

        display: flex;
        align-items: center;
    }

    .page-title-text {
        flex: 1 1 auto;
        min-width: 0;
        display: grid;
        white-space: nowrap;
    }

    .page-title-text.sized {
        flex: none;
        max-width: 60%;
    }

    .page-title-label,
    .page-title-sizer {
        grid-area: 1 / 1;
    }

    /* contain: inline-size keeps the label out of the grid's width, which the
       sizers set; the label then stretches to it and truncates. */
    .page-title-label {
        contain: inline-size;
        overflow: hidden;
        text-overflow: ellipsis;
    }

    .page-title-sizer {
        visibility: hidden;
    }

    .page-title-toolbar,
    .page-title-actions {
        flex: none;
        display: flex;
        align-items: center;
        gap: 6px;
    }

    .page-title-toolbar:not(:empty) {
        margin-left: 20px;
    }

    .page-title-actions {
        margin-left: auto;
        padding-left: 10px;
    }
  `
} )
export class PageTitleComponent {

  private activatedRoute = inject( ActivatedRoute ) ;
  protected pageTitleSvc = inject( PageTitleService ) ;

  // Titles the title section is sized to fit, e.g. every topic name a page can
  // show. Empty: the title takes the free width.
  titleSizes = input<string[]>( [] ) ;

  protected pageTitle = signal( this.routeTitle() ) ;

  constructor() {
    inject( Router ).events
        .pipe( takeUntilDestroyed() )
        .subscribe( e => {
          if( e instanceof NavigationStart ) {
            this.pageTitleSvc.clear() ;
            this.pageTitle.set( '' ) ;
          }
          else if( e instanceof NavigationEnd ) {
            this.pageTitle.set( this.routeTitle() ) ;
          }
        } ) ;
  }

  // Of the page inside the feature or, if it has no pages, of the feature
  private routeTitle():string {
    const route = this.activatedRoute.snapshot ;
    return ( route.firstChild ?? route ).title ?? '' ;
  }
}
