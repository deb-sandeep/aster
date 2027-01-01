/*
 * Plays the gateway for one application in development: the session, a login
 * that only asks who to be, the access rules in app.json, and routing to the
 * application's server on this machine, WebSockets included. It lets everybody in, so it listens
 * on 127.0.0.1 and must never be deployed.
 *
 *   aster-env node dev-gateway.mjs <app.json>
 *
 * 'ng serve' forwards /, /api and /login to it. See the sample application.
 */
import fs from 'node:fs' ;
import http from 'node:http' ;
import net from 'node:net' ;

const PORT = Number( process.argv[ 3 ] ?? 9099 ) ;
const LOGIN_NAMES = [ 'guest', 'user', 'operator' ] ;

if( !process.argv[ 2 ] ) {
  console.error( 'Usage: node dev-gateway.mjs <app.json>' ) ;
  process.exit( 2 ) ;
}
const app = JSON.parse( fs.readFileSync( process.argv[ 2 ], 'utf8' ) ) ;
const apiRoot = `/api/${app.id}` ;

// Null for a guest. The operator has every role the application defines.
let user = userNamed( 'operator' ) ;

function userNamed( name ) {
  if( name === 'guest' ) return null ;
  return {
    id: LOGIN_NAMES.indexOf( name ),
    loginName: name,
    displayName: name === 'user' ? 'Plain user' : 'Operator',
    roles: name === 'operator' ? app.roles ?? [] : [],
  } ;
}

// '**' is any number of path segments, and '*' exactly one
function matches( pattern, path ) {
  const regex = pattern.replace( /[.+?^${}()|[\]\\]/g, '\\$&' )
                       .replace( /\/\*\*$/, '(/.*)?' )
                       .replace( /(?<!\.)\*/g, '[^/]*' ) ;
  return new RegExp( `^${regex}$` ).test( path ) ;
}

// The HTTP status of a refusal, or null
function refusal( method, path ) {
  const rule = ( app.api.rules ?? [] ).find(
    r => ( !r.methods || r.methods.includes( method ) ) && matches( r.path, path ) ) ;
  const access = ( rule ?? app.api ).access ;
  if( access === 'open' ) return null ;
  if( !user ) return 401 ;
  return access === 'login' || user.roles.includes( access.slice( 'role:'.length ) ) ? null : 403 ;
}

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

// Those of the browser, with the user in place of any that it made up
function headersFor( req ) {
  const headers = Object.fromEntries(
    Object.entries( req.headers ).filter( ( [ name ] ) => !name.startsWith( 'x-aster-' ) ) ) ;
  if( user ) {
    headers[ 'x-aster-user-id' ] = String( user.id ) ;
    headers[ 'x-aster-user' ] = user.loginName ;
    headers[ 'x-aster-roles' ] = user.roles.join( ',' ) ;
  }
  return headers ;
}

function forward( req, res ) {
  const call = http.request( {
    host: '127.0.0.1',
    port: app.server.port,
    path: req.url.slice( apiRoot.length ),
    method: req.method,
    headers: headersFor( req ),
  }, answer => {
    res.writeHead( answer.statusCode, answer.headers ) ;
    answer.pipe( res ) ;
  } ) ;
  call.on( 'error', () => reply( res, 503, null, 'The application is down.' ) ) ;
  req.pipe( call ) ;
}

// A page of any other site could open a WebSocket to this machine
function isOwnPage( req ) {
  try {
    return [ 'localhost', '127.0.0.1' ].includes( new URL( req.headers.origin ).hostname ) ;
  }
  catch {
    return false ;
  }
}

function forwardWebSocket( req, socket, head ) {
  const path = new URL( req.url, 'http://localhost' ).pathname ;
  const status = !path.startsWith( apiRoot + '/' ) ? 404 : !isOwnPage( req ) ? 403
    : refusal( 'GET', path.slice( apiRoot.length ) ) ;
  if( status !== null ) {
    socket.end( `HTTP/1.1 ${status} ${http.STATUS_CODES[ status ]}\r\nConnection: close\r\n\r\n` ) ;
    return ;
  }
  const server = net.connect( app.server.port, '127.0.0.1', () => {
    const lines = Object.entries( headersFor( req ) ).map( ( [ name, value ] ) => `${name}: ${value}` ) ;
    server.write( `GET ${req.url.slice( apiRoot.length )} HTTP/1.1\r\n${lines.join( '\r\n' )}\r\n\r\n` ) ;
    server.write( head ) ;
    server.pipe( socket ).pipe( server ) ;
  } ) ;
  server.on( 'error', () => socket.destroy() ) ;
  socket.on( 'error', () => server.destroy() ) ;
}

function login( url, res ) {
  const name = url.searchParams.get( 'as' ) ;
  // Only paths on this server: '//host' would lead elsewhere
  const asked = url.searchParams.get( 'returnTo' ) ?? '/' ;
  const target = /^\/(?![/\\])/.test( asked ) ? asked : '/' ;

  if( LOGIN_NAMES.includes( name ) ) {
    user = userNamed( name ) ;
    res.writeHead( 302, { Location: target } ) ;
    res.end() ;
    return ;
  }
  const links = LOGIN_NAMES.map(
    n => `<p><a href="/login?as=${n}&returnTo=${encodeURIComponent( target )}">${n}</a></p>` ) ;
  sendPage( res, 'Continue as', links ) ;
}

function sendPage( res, title, links ) {
  res.writeHead( 200, { 'Content-Type': 'text/html' } ) ;
  res.end( `<!doctype html><title>${title}</title><h1>${title}</h1>${links.join( '' )}` ) ;
}

http.createServer( ( req, res ) => {
  const url = new URL( req.url, 'http://localhost' ) ;

  if( url.pathname === '/api/gateway/Session/Me' ) {
    reply( res, 200, user ) ;
  }
  else if( url.pathname === '/api/gateway/Session/Logout' && req.method === 'POST' ) {
    user = null ;
    reply( res, 200, null ) ;
  }
  else if( url.pathname === '/login' ) {
    login( url, res ) ;
  }
  else if( url.pathname.startsWith( apiRoot + '/' ) ) {
    const status = refusal( req.method, url.pathname.slice( apiRoot.length ) ) ;
    if( status === null ) {
      forward( req, res ) ;
    }
    else {
      reply( res, status, null, status === 401 ? 'Please log in' : 'You are not allowed to do this' ) ;
    }
  }
  else if( url.pathname === '/' ) {
    const links = app.spas?.map(
      s => `<p><a href="/apps/${app.id}/${s.id}/">${s.name}</a></p>` ) ?? [] ;
    sendPage( res, app.name, links ) ;
  }
  else {
    reply( res, 404, null, 'Not found' ) ;
  }
} ).on( 'upgrade', forwardWebSocket ).listen( PORT, '127.0.0.1',
            () => console.log( `Gateway stand-in for ${app.id} on port ${PORT}` ) ) ;
