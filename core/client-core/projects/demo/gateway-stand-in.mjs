/*
 * Plays the gateway for the demo until the real one exists: the session, a
 * login that asks for nothing, and routing to one server on this machine.
 * For development only. It lets everybody in, so it listens on 127.0.0.1.
 *
 * node gateway-stand-in.mjs [<port of the application's server>]
 */
import http from 'node:http' ;

const PORT = 9099 ;
const APP = '/api/demo' ;
const serverPort = Number( process.argv[ 2 ] ?? 9100 ) ;
const user = {
  id: 1,
  loginName: 'demo',
  displayName: 'Demo user',
  roles: [ 'operator' ],
} ;

let loggedIn = true ;

function reply( res, status, data, message = '' ) {
  res.writeHead( status, { 'Content-Type': 'application/json' } ) ;
  res.end( JSON.stringify( {
    data,
    executionResult: {
      status: status < 400 ? 'OK' : 'ERROR',
      message,
      errorId: null,
    },
  } ) ) ;
}

function forward( req, res ) {
  const headers = Object.fromEntries(
    Object.entries( req.headers ).filter( ( [ name ] ) => !name.startsWith( 'x-aster-' ) ) ) ;
  if( loggedIn ) {
    headers[ 'x-aster-user-id' ] = String( user.id ) ;
    headers[ 'x-aster-user' ] = user.loginName ;
    headers[ 'x-aster-roles' ] = user.roles.join( ',' ) ;
  }

  const call = http.request( {
    host: '127.0.0.1',
    port: serverPort,
    path: req.url.slice( APP.length ),
    method: req.method,
    headers,
  }, answer => {
    res.writeHead( answer.statusCode, answer.headers ) ;
    answer.pipe( res ) ;
  } ) ;
  call.on( 'error', () => reply( res, 503, null, 'The application is down.' ) ) ;
  req.pipe( call ) ;
}

http.createServer( ( req, res ) => {
  const url = new URL( req.url, 'http://localhost' ) ;

  if( url.pathname === '/api/gateway/Session/Me' ) {
    reply( res, 200, loggedIn ? user : null ) ;
  }
  else if( url.pathname === '/api/gateway/Session/Logout' && req.method === 'POST' ) {
    loggedIn = false ;
    reply( res, 200, null ) ;
  }
  else if( url.pathname === '/login' ) {
    loggedIn = true ;
    // Only paths on this server: '//host' would lead elsewhere
    const target = url.searchParams.get( 'returnTo' ) ?? '/' ;
    res.writeHead( 302, { Location: /^\/(?![/\\])/.test( target ) ? target : '/' } ) ;
    res.end() ;
  }
  else if( url.pathname.startsWith( APP + '/' ) ) {
    forward( req, res ) ;
  }
  else {
    reply( res, 404, null, 'Not found' ) ;
  }
} ).listen( PORT, '127.0.0.1', () => console.log( `Gateway stand-in on port ${PORT}` ) ) ;
