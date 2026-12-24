const LAUNCHPAD = '/' ;
const LOGIN_PAGE = '/login' ;

/**
 * Where to go after a login. The address comes from a link that anybody could
 * have made, so one that leads to another site becomes the launchpad.
 */
export function localAddress( address:string | null ):string {
  if( !address?.startsWith( '/' ) ) return LAUNCHPAD ;
  try {
    // Read as the browser will read it, which also sees through '//' and '/\\'
    const url = new URL( address, location.origin ) ;
    if( url.origin !== location.origin || url.pathname === LOGIN_PAGE ) return LAUNCHPAD ;
    const path = url.pathname + url.search + url.hash ;
    // '/x/..//evil.example' only turns into a foreign address here
    return path.startsWith( '//' ) ? LAUNCHPAD : path ;
  }
  catch {
    return LAUNCHPAD ;
  }
}
