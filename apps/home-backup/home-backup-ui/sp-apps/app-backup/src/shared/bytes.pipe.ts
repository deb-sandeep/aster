import { Pipe, PipeTransform } from '@angular/core' ;

const UNITS = [ 'KB', 'MB', 'GB', 'TB' ] ;

/** Bytes as "145 MB". Nothing for null, which means unknown. */
@Pipe( {
  name: 'bytes',
} )
export class BytesPipe implements PipeTransform {

  transform( bytes:number | null ):string {
    if( bytes === null ) return '' ;

    let value = bytes / 1024 ;
    let unit = 0 ;
    while( value >= 1000 && unit < UNITS.length - 1 ) {
      value /= 1024 ;
      unit++ ;
    }
    return `${value.toFixed( value < 10 ? 1 : 0 )} ${UNITS[ unit ]}` ;
  }
}
