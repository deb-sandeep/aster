/** The colours that the subjects have in the screenshots, in the order of the page. */
const COLORS:[ RegExp, string ][] = [
  [ /physics/i, '#cf9440' ],
  [ /chemistry/i, '#4fae55' ],
  [ /math/i, '#5b9bcb' ],
  [ /reasoning/i, '#dc8fa6' ],
  [ /exam/i, '#a394f0' ],
] ;
const OTHER = '#8a8a90' ;

export function colorOf( subject:string | null ):string {
  return COLORS.find( ( [ pattern ] ) => pattern.test( subject ?? '' ) )?.[ 1 ] ?? OTHER ;
}

/** Position among the subjects. Unknown ones come last. */
export function orderOf( subject:string | null ):number {
  const at = COLORS.findIndex( ( [ pattern ] ) => pattern.test( subject ?? '' ) ) ;
  return at < 0 ? COLORS.length : at ;
}

/** "IIT Physics" as "Physics". */
export function shortName( subject:string | null ):string {
  return ( subject ?? '' ).replace( /^IIT /, '' ) || 'Other' ;
}
