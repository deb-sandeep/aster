import { Component, effect, ElementRef, inject, signal, viewChild } from '@angular/core' ;
import { toSignal } from '@angular/core/rxjs-interop' ;
import { ActivatedRoute, Router, RouterLink } from '@angular/router' ;
import { PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { HelpArticleComponent } from '../components/help-article.component' ;
import { HelpTreeComponent } from '../components/help-tree.component' ;
import { Topic } from '../state/book' ;
import { HelpStore } from '../state/help.store' ;

// As in the CSS
const WIDE = '(min-width: 701px)' ;

@Component( {
  selector: 'help-page',
  imports: [ HelpArticleComponent, HelpTreeComponent, PageTitleComponent, PageToolbarComponent,
             RouterLink, ToolbarActionComponent ],
  templateUrl: './help-page.component.html',
  styleUrl: './help-page.component.css'
} )
export class HelpPageComponent {

  private router = inject( Router ) ;
  protected store = inject( HelpStore ) ;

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
      this.router.navigate( [ '/help', topic.id ] ) ;
    }
  }

  protected valueOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }
}
