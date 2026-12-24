/**
 * Black or white, whichever reads better as text over the given colour, by
 * the YIQ perceived brightness formula. Null for no colour, so that a style
 * binding leaves the element's own text colour alone.
 */
export function getContrastingTextColor( hexColor:string | null | undefined ):string | null {
  if( !hexColor ) return null ;
  const hex = hexColor.replace( '#', '' ) ;
  const r = parseInt( hex.substring( 0, 2 ), 16 ) ;
  const g = parseInt( hex.substring( 2, 4 ), 16 ) ;
  const b = parseInt( hex.substring( 4, 6 ), 16 ) ;
  const yiq = ( r * 299 + g * 587 + b * 114 ) / 1000 ;
  return yiq >= 128 ? '#000000' : '#ffffff' ;
}
