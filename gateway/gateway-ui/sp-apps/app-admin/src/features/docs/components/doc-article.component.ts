import { Component, computed, inject, input, ViewEncapsulation } from '@angular/core' ;
import { DomSanitizer } from '@angular/platform-browser' ;
import { Router } from '@angular/router' ;
import { Topic } from '../state/book' ;

/** The text of a topic. */
@Component( {
  selector: 'doc-article',
  template: `
    <div [innerHTML]="html()"
         (click)="follow( $event )"></div>
  `,
  styleUrl: './doc-article.component.css',
  // Its styles must reach the HTML made from Markdown. Each one starts with
  // the element's name instead.
  encapsulation: ViewEncapsulation.None
} )
export class DocArticleComponent {

  private sanitizer = inject( DomSanitizer ) ;
  private router = inject( Router ) ;

  topic = input.required<Topic>() ;

  // Trusted: it was built in from this repository, and nobody can enter any
  protected html = computed(
    () => this.sanitizer.bypassSecurityTrustHtml( this.topic().html ) ) ;

  /** Opens links between topics without loading the page again. */
  protected follow( event:MouseEvent ) {
    const link = ( event.target as Element ).closest<HTMLElement>( 'a[data-topic]' ) ;
    const wantsNewTab = event.ctrlKey || event.metaKey || event.shiftKey || event.altKey ;
    if( !link || wantsNewTab ) return ;

    event.preventDefault() ;
    this.router.navigate( [ '/docs', link.dataset[ 'topic' ] ] ) ;
  }
}
