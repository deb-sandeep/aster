/** The colours that the subjects have in the screenshots. */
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

/** "IIT Physics" as "Physics". */
export function shortName( subject:string | null ):string {
  return ( subject ?? '' ).replace( /^IIT /, '' ) || 'Other' ;
}
