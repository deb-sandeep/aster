import { Component, computed, inject, input, output } from '@angular/core' ;
import { Screenshot, ScreenshotApiService } from '../api/screenshot-api.service' ;

/** Any list of screenshots as small pictures. */
@Component( {
  selector: 'image-grid',
  template: `
    @for( image of images(); track image.url ) {
      <button type="button"
              (click)="opened.emit( $index )">
        <img loading="lazy"
             [alt]="'Screenshot at ' + image.label"
             [src]="image.url">
        {{ image.label }}
      </button>
    }
  `,
  styles: `
    :host {
        display: grid;
        gap: 10px;
        grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
    }

    button {
        background: none;
        border: 0;
        cursor: zoom-in;
        padding: 0;
        text-align: left;
    }

    img {
        aspect-ratio: 16 / 9;
        border: 1px solid lightgray;
        display: block;
        object-fit: cover;
        width: 100%;
    }
  `
} )
export class ImageGridComponent {

  private api = inject( ScreenshotApiService ) ;

  shots = input.required<Screenshot[]>() ;

  /** Position in the list. */
  opened = output<number>() ;

  protected images = computed( () => this.shots().map( shot => ( {
    url: this.api.imageUrl( shot ),
    label: `${shot.time.slice( 0, 2 )}:${shot.time.slice( 2, 4 )}`,
  } ) ) ) ;
}
