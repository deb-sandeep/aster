import { Pipe, PipeTransform } from '@angular/core' ;

/** Milliseconds as mm:ss, or hh:mm:ss from one hour. */
@Pipe( {
  name: 'duration',
} )
export class DurationPipe implements PipeTransform {

  transform( numMillis:number ):string {
    const numSecs = Math.ceil( numMillis / 1000 ) ;
    const hours = Math.floor( numSecs / 3600 ) ;
    const minutes = Math.floor( numSecs % 3600 / 60 ) ;
    const parts = [ minutes, numSecs % 60 ] ;

    if( hours > 0 ) {
      parts.unshift( hours ) ;
    }
    return parts.map( p => String( p ).padStart( 2, '0' ) ).join( ':' ) ;
  }
}
