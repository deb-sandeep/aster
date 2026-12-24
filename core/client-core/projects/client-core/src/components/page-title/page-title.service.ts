import { Injectable, signal } from '@angular/core' ;

@Injectable( {
  providedIn: 'root'
} )
export class PageTitleService {

  readonly additionalTitle = signal( '' ) ;

  setTitle( title:string ) {
    this.additionalTitle.set( title ) ;
  }

  clear() {
    this.additionalTitle.set( '' ) ;
  }
}
