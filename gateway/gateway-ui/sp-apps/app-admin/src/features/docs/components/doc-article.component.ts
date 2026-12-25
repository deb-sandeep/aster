import { Component, computed, ElementRef, inject, input, signal, viewChild,
         ViewEncapsulation } from '@angular/core' ;
import { DomSanitizer } from '@angular/platform-browser' ;
import { Router } from '@angular/router' ;
import { Topic } from '../state/book' ;

interface Figure {
  src:string ;
  alt:string ;
}

/** The text of a topic. A click on a figure shows it as large as the window. */
@Component( {
  selector: 'doc-article',
  template: `
    <div [innerHTML]="html()"
         (click)="clicked( $event )"></div>
    <dialog #magnifier
            aria-label="Enlarged figure"
            (click)="magnifier.close()">
      <button type="button"
              class="btn-close"
              aria-label="Close"></button>
      @if( figure(); as figure ) {
        <img [src]="figure.src"
             [alt]="figure.alt">
      }
    </dialog>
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

  // Not core's modal-dialog, which is for questions and has a fixed size
  private magnifier = viewChild.required<ElementRef<HTMLDialogElement>>( 'magnifier' ) ;
  protected figure = signal<Figure | null>( null ) ;

  // Trusted: it was built in from this repository, and nobody can enter any
  protected html = computed(
    () => this.sanitizer.bypassSecurityTrustHtml( this.topic().html ) ) ;

  protected clicked( event:MouseEvent ) {
    const target = event.target as Element ;
    const image = target.closest( '.figure' )?.querySelector( 'img' ) ;
    if( image ) {
      this.figure.set( {
        src: image.src,
        alt: image.alt,
      } ) ;
      this.magnifier().nativeElement.showModal() ;
      return ;
    }
    this.follow( event, target.closest<HTMLElement>( 'a[data-topic]' ) ) ;
  }

  /** Opens links between topics without loading the page again. */
  private follow( event:MouseEvent, link:HTMLElement | null ) {
    const wantsNewTab = event.ctrlKey || event.metaKey || event.shiftKey || event.altKey ;
    if( !link || wantsNewTab ) return ;

    event.preventDefault() ;
    this.router.navigate( [ '/docs', link.dataset[ 'topic' ] ] ) ;
  }
}
