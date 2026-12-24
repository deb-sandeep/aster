import { computed, Injectable, signal } from '@angular/core' ;

/** Every begin() needs an end(). The dialog hides after the last one. */
@Injectable( {
  providedIn: 'root'
} )
export class ModalWaitService {

  private open = signal( 0 ) ;

  readonly isWaiting = computed( () => this.open() > 0 ) ;

  begin() {
    this.open.update( n => n + 1 ) ;
  }

  end() {
    this.open.update( n => Math.max( n - 1, 0 ) ) ;
  }
}
