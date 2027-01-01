import { Location } from '@angular/common' ;
import { Component, effect, ElementRef, inject, signal, viewChild } from '@angular/core' ;
import { toSignal } from '@angular/core/rxjs-interop' ;
import { ActivatedRoute, RouterLink } from '@angular/router' ;
import { PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { DocArticleComponent } from '../components/doc-article.component' ;
import { DocTreeComponent } from '../components/doc-tree.component' ;
import { DocsStore } from '../state/docs.store' ;

// As in the CSS
const WIDE = '(min-width: 701px)' ;

@Component( {
  selector: 'docs-page',
  imports: [ DocArticleComponent, DocTreeComponent, PageTitleComponent, PageToolbarComponent,
             RouterLink, ToolbarActionComponent ],
  templateUrl: './docs-page.component.html',
  styleUrl: './docs-page.component.css'
} )
export class DocsPageComponent {

  protected location = inject( Location ) ;
  protected store = inject( DocsStore ) ;

  private params = toSignal( inject( ActivatedRoute ).paramMap, { requireSync: true } ) ;
  private article = viewChild.required<ElementRef<HTMLElement>>( 'article' ) ;

  protected showsContents = signal( matchMedia( WIDE ).matches ) ;

  // Through what was visited, unlike the links at the end of a page
  protected canGoBack = signal( false ) ;
  protected canGoForward = signal( false ) ;

  constructor() {
    effect( () => {
      this.store.open( this.params().get( 'topic' ) ?? '' ) ;
      // A browser that can't tell gets buttons that may do nothing
      const history = window.navigation as Navigation | undefined ;
      this.canGoBack.set( history?.canGoBack ?? true ) ;
      this.canGoForward.set( history?.canGoForward ?? true ) ;
      this.article().nativeElement.scrollTop = 0 ;
      // On a phone, the contents are in place of the text
      if( !matchMedia( WIDE ).matches ) {
        this.showsContents.set( false ) ;
      }
    } ) ;
  }

  protected valueOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }
}
