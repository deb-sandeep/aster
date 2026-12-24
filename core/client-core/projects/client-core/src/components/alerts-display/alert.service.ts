import { Injectable, signal } from '@angular/core' ;

export namespace Alert {

  // Bootstrap's names, which the display uses as they are
  export type AlertType = 'info' | 'warning' | 'danger' | 'success' ;

  export interface AlertMessage {
    id:number ;
    type:AlertType ;
    message:string ;
  }

  /** Provide it in the route of each feature that shows alerts. */
  @Injectable()
  export class AlertService {

    private nextId = 0 ;
    private list = signal<AlertMessage[]>( [] ) ;

    readonly alerts = this.list.asReadonly() ;

    removeAlert( id:number ) {
      this.list.update( list => list.filter( a => a.id !== id ) ) ;
    }

    info( msg:string )    { this.add( 'info', msg ) ; }
    success( msg:string ) { this.add( 'success', msg ) ; }
    warn( msg:string )    { this.add( 'warning', msg ) ; }
    error( msg:string )   { this.add( 'danger', msg ) ; }

    private add( type:AlertType, message:string ) {
      const alert = {
        id: this.nextId++,
        type,
        message,
      } ;
      this.list.update( list => [ ...list, alert ] ) ;
    }
  }
}
