import { Injectable } from '@angular/core' ;

/** Leaving the page, kept apart so that tests can replace it. */
@Injectable( {
  providedIn: 'root'
} )
export class BrowserPage {

  /** The current address, from the path onwards. */
  address():string {
    return location.pathname + location.search + location.hash ;
  }

  goTo( address:string ) {
    location.assign( address ) ;
  }
}
