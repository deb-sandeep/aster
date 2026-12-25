import { DatePipe } from '@angular/common' ;
import { afterNextRender, Component, computed, ElementRef, inject, input, model,
         viewChild } from '@angular/core' ;
import { Screenshot, ScreenshotApiService } from '../api/screenshot-api.service' ;

/** One screenshot over the whole window. The arrow keys go through the list, and Esc closes. */
@Component( {
  selector: 'image-viewer',
  imports: [ DatePipe ],
  templateUrl: './image-viewer.component.html',
  styleUrl: './image-viewer.component.css',
  host: {
    '(document:keydown)': 'keyPressed( $event )',
  },
} )
export class ImageViewerComponent {

  private api = inject( ScreenshotApiService ) ;
  private closeButton = viewChild.required<ElementRef<HTMLButtonElement>>( 'closeButton' ) ;

  shots = input.required<Screenshot[]>() ;

  /** Position in the list. Null closes the viewer. */
  index = model.required<number | null>() ;

  protected image = computed( () => {
    const shot = this.shots()[ this.index() ?? -1 ] ;
    if( !shot ) return null ;

    return {
      url: this.api.imageUrl( shot ),
      date: shot.date,
      time: `${shot.time.slice( 0, 2 )}:${shot.time.slice( 2, 4 )}`,
      fileName: `${shot.date} ${shot.time}.png`,
    } ;
  } ) ;

  constructor() {
    afterNextRender( () => this.closeButton().nativeElement.focus() ) ;
  }

  protected step( offset:number ) {
    const next = ( this.index() ?? 0 ) + offset ;
    if( next >= 0 && next < this.shots().length ) {
      this.index.set( next ) ;
    }
  }

  protected keyPressed( event:KeyboardEvent ) {
    switch( event.key ) {
      case 'Escape': this.index.set( null ) ; break ;
      case 'ArrowLeft': this.step( -1 ) ; break ;
      case 'ArrowRight': this.step( 1 ) ; break ;
    }
  }
}
