import { Component, effect, ElementRef, inject, signal, viewChild } from '@angular/core' ;
import { toSignal } from '@angular/core/rxjs-interop' ;
import { ActivatedRoute, Router, RouterLink } from '@angular/router' ;
import { PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { DocArticleComponent } from '../components/doc-article.component' ;
import { DocTreeComponent } from '../components/doc-tree.component' ;
import { Topic } from '../state/book' ;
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

  private router = inject( Router ) ;
  protected store = inject( DocsStore ) ;

  private params = toSignal( inject( ActivatedRoute ).paramMap, { requireSync: true } ) ;
  private article = viewChild.required<ElementRef<HTMLElement>>( 'article' ) ;

  protected showsContents = signal( matchMedia( WIDE ).matches ) ;

  constructor() {
    effect( () => {
      this.store.open( this.params().get( 'topic' ) ?? '' ) ;
      this.article().nativeElement.scrollTop = 0 ;
      // On a phone, the contents are in place of the text
      if( !matchMedia( WIDE ).matches ) {
        this.showsContents.set( false ) ;
      }
    } ) ;
  }

  protected go( topic:Topic | null ) {
    if( topic ) {
      this.router.navigate( [ '/docs', topic.id ] ) ;
    }
  }

  protected valueOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }
}
