import { Pipe, PipeTransform } from '@angular/core' ;

/** Seconds as the two largest units, such as '3 d 4 h'. */
@Pipe( {
  name: 'uptime',
} )
export class UptimePipe implements PipeTransform {

  transform( seconds:number | null ):string {
    if( seconds === null ) return '' ;

    const minutes = Math.floor( seconds / 60 ) ;
    const hours = Math.floor( minutes / 60 ) ;
    const days = Math.floor( hours / 24 ) ;
    if( days > 0 ) return `${days} d ${hours % 24} h` ;
    if( hours > 0 ) return `${hours} h ${minutes % 60} min` ;
    if( minutes > 0 ) return `${minutes} min` ;
    return `${seconds} s` ;
  }
}
