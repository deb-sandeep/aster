/*
 * Live dictation: writes down what somebody says while they speak.
 *
 * This file needs no library, and works in any page. Copy it to an
 * application that wants dictation. The page must be on HTTPS, or on
 * localhost, because browsers give the microphone to no other.
 *
 *   var dictation = new AsterDictation( {
 *     url: 'wss://<server>/ai/v1/Dictation/Live',
 *     // Asks the own server, which gets the ticket from the hub with its key
 *     getTicket: function() { return fetch( ... ).then( ... ) ; },
 *     onText: function( settled, newest ) { ... },  // while somebody speaks. 'newest' can still change
 *     onDone: function( text, job ) { ... },        // the final text
 *     onFailed: function( reason ) { ... },         // instead of onDone
 *     onLevel: function( level ) { ... }            // how loud it is, from 0 to 1. Optional
 *   } ) ;
 *   dictation.start() ;   // Directly in the handler of a tap, or iPads stay silent
 *   dictation.stop() ;    // The final text follows
 *   dictation.cancel() ;  // Forgets what was said. Nothing follows
 *
 * Each object is for one dictation.
 */
( function( global ) {
  'use strict' ;

  var RATE = 16000 ;
  // Samples in a message: a tenth of a second
  var CHUNK = 1600 ;
  // Ends of words are often spoken after the tap
  var TAIL_MS = 250 ;
  var ANSWER_MS = 70000 ;

  var WORKLET = 'registerProcessor( "aster-dictation", class extends AudioWorkletProcessor {'
              + '  constructor() { super() ; this.parts = [] ; this.count = 0 ; }'
              + '  process( inputs ) {'
              + '    const c = inputs[ 0 ][ 0 ] ;'
              + '    if( c ) { this.parts.push( c.slice() ) ; this.count += c.length ; }'
              + '    if( this.count >= 2048 ) {'
              + '      const all = new Float32Array( this.count ) ;'
              + '      let at = 0 ;'
              + '      for( const p of this.parts ) { all.set( p, at ) ; at += p.length ; }'
              + '      this.port.postMessage( all, [ all.buffer ] ) ;'
              + '      this.parts = [] ; this.count = 0 ;'
              + '    }'
              + '    return true ;'
              + '  }'
              + '} ) ;' ;

  /* Changes the rate of sound that comes in pieces. The filter removes what is too high for the new rate */
  function Resampler( from ) {
    var step = from / RATE ;
    var half = Math.ceil( 12 * Math.max( step, 1 ) ) ;
    var cutoff = Math.min( 1, 1 / step ) * 0.94 ;
    var kept = new Float32Array( half ) ;
    // Where the next sample is taken, counted from the beginning of 'kept'
    var at = half ;

    this.next = function( piece ) {
      var all = new Float32Array( kept.length + piece.length ) ;
      all.set( kept ) ;
      all.set( piece, kept.length ) ;
      var out = [] ;
      while( at + half < all.length ) {
        var sum = 0 ;
        var weights = 0 ;
        for( var i = Math.ceil( at - half ) ; i <= at + half ; i++ ) {
          if( i < 0 ) continue ;
          var x = i - at ;
          var sinc = x === 0 ? 1 : Math.sin( Math.PI * x * cutoff ) / ( Math.PI * x * cutoff ) ;
          var weight = sinc * ( 0.5 + 0.5 * Math.cos( Math.PI * x / ( half + 1 ) ) ) ;
          sum += all[ i ] * weight ;
          weights += weight ;
        }
        out.push( sum / weights ) ;
        at += step ;
      }
      var drop = Math.max( 0, Math.floor( at ) - half ) ;
      kept = all.slice( drop ) ;
      at -= drop ;
      return out ;
    } ;
  }

  function reasonOf( e ) {
    if( e && ( e.name === 'NotAllowedError' || e.name === 'SecurityError' ) ) return 'The browser may not use the microphone. Allow it in the settings of this page' ;
    if( e && e.name === 'NotFoundError' ) return 'No microphone was found' ;
    return e && e.message ? e.message : String( e ) ;
  }

  function AsterDictation( options ) {
    var context, stream, source, node, socket, resampler, answerTimer ;
    // Samples that wait for the connection
    var waiting = [] ;
    var isReady = false ;
    var isStopping = false ;
    var isOver = false ;

    function release() {
      if( node ) {
        node.port.onmessage = null ;
        node.disconnect() ;
      }
      if( source ) source.disconnect() ;
      // Turns off the sign of the browser that it listens
      if( stream ) stream.getTracks().forEach( function( t ) { t.stop() ; } ) ;
      if( context && context.state !== 'closed' ) context.close() ;
      node = source = stream = context = null ;
    }

    function finish() {
      isOver = true ;
      clearTimeout( answerTimer ) ;
      release() ;
      if( socket ) socket.close() ;
    }

    function fail( e ) {
      if( isOver ) return ;
      finish() ;
      options.onFailed( reasonOf( e ) ) ;
    }

    function send( force ) {
      if( !isReady || socket.readyState !== 1 ) return ;
      while( waiting.length >= CHUNK || ( force && waiting.length > 0 ) ) {
        var part = waiting.splice( 0, CHUNK ) ;
        var bytes = new DataView( new ArrayBuffer( part.length * 2 ) ) ;
        for( var i = 0 ; i < part.length ; i++ ) {
          bytes.setInt16( i * 2, Math.max( -1, Math.min( 1, part[ i ] ) ) * 32767, true ) ;
        }
        socket.send( bytes.buffer ) ;
      }
    }

    function hear( samples ) {
      var out = resampler.next( samples ) ;
      var sum = 0 ;
      for( var i = 0 ; i < out.length ; i++ ) {
        waiting.push( out[ i ] ) ;
        sum += out[ i ] * out[ i ] ;
      }
      if( options.onLevel && out.length > 0 ) options.onLevel( Math.min( 1, Math.sqrt( sum / out.length ) * 6 ) ) ;
      send( false ) ;
    }

    function listen() {
      var url = URL.createObjectURL( new Blob( [ WORKLET ], { type: 'application/javascript' } ) ) ;
      return Promise.all( [
        navigator.mediaDevices.getUserMedia( { audio: {
          channelCount: 1,
          echoCancellation: true,
          noiseSuppression: true,
          autoGainControl: true
        } } ),
        context.audioWorklet.addModule( url )
      ] ).then( function( results ) {
        URL.revokeObjectURL( url ) ;
        stream = results[ 0 ] ;
        if( isOver || isStopping ) {
          stream.getTracks().forEach( function( t ) { t.stop() ; } ) ;
          return ;
        }
        // Somebody calls, or takes the microphone away
        stream.getTracks()[ 0 ].onended = function() { self.stop() ; } ;
        resampler = new Resampler( context.sampleRate ) ;
        source = context.createMediaStreamSource( stream ) ;
        node = new AudioWorkletNode( context, 'aster-dictation', { numberOfOutputs: 0 } ) ;
        node.port.onmessage = function( e ) { hear( e.data ) ; } ;
        source.connect( node ) ;
      } ) ;
    }

    function connect() {
      return Promise.resolve( options.getTicket() ).then( function( ticket ) {
        if( isOver ) return ;
        socket = new WebSocket( options.url ) ;
        socket.onopen = function() { socket.send( JSON.stringify( { ticket: ticket } ) ) ; } ;
        socket.onmessage = function( e ) { answer( JSON.parse( e.data ) ) ; } ;
        socket.onclose = function() { fail( new Error( 'The connection was lost' ) ) ; } ;
      } ) ;
    }

    function answer( message ) {
      if( isOver ) return ;
      if( message.state === 'ready' ) {
        isReady = true ;
        send( false ) ;
        if( isStopping ) end() ;
      }
      else if( message.state === 'hears' ) options.onText( message.settled, message.newest ) ;
      else if( message.state === 'failed' ) fail( new Error( message.reason ) ) ;
      else if( message.state === 'done' ) {
        finish() ;
        options.onDone( message.text, message.job || null ) ;
      }
    }

    function end() {
      send( true ) ;
      socket.send( JSON.stringify( { end: true } ) ) ;
    }

    var self = this ;

    self.start = function() {
      if( !navigator.mediaDevices || !global.AudioWorkletNode ) {
        fail( new Error( 'Dictation needs a current browser, and a page on HTTPS' ) ) ;
        return ;
      }
      // At once: iPads let only a tap start sound
      context = new ( global.AudioContext || global.webkitAudioContext )() ;
      context.resume() ;
      listen().catch( fail ) ;
      connect().catch( fail ) ;
    } ;

    self.stop = function() {
      if( isStopping || isOver ) return ;
      isStopping = true ;
      answerTimer = setTimeout( function() { fail( new Error( 'The hub didn\'t answer' ) ) ; }, ANSWER_MS ) ;
      setTimeout( function() {
        if( isOver ) return ;
        release() ;
        if( isReady ) end() ;
      }, TAIL_MS ) ;
    } ;

    self.cancel = function() {
      if( isOver ) return ;
      if( isReady && socket.readyState === 1 ) socket.send( JSON.stringify( { cancel: true } ) ) ;
      finish() ;
    } ;
  }

  global.AsterDictation = AsterDictation ;
} )( window ) ;
