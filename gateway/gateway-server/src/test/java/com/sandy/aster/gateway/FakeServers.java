package com.sandy.aster.gateway;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.concurrent.Executors;

/** Stand-ins for the servers of applications. */
final class FakeServers {

    private FakeServers() {}

    static int freePort() throws IOException {
        try( ServerSocket s = new ServerSocket( 0, 1, InetAddress.getLoopbackAddress() ) ) {
            return s.getLocalPort() ;
        }
    }

    /** Describes each request in its answer, or streams, by the last part of the path. */
    static HttpServer http( int port ) throws IOException {
        HttpServer server = HttpServer.create( new InetSocketAddress( InetAddress.getLoopbackAddress(), port ), 0 ) ;
        server.setExecutor( Executors.newVirtualThreadPerTaskExecutor() ) ;
        server.createContext( "/", FakeServers::answer ) ;
        server.start() ;
        return server ;
    }

    private static void answer( HttpExchange x ) throws IOException {
        String path = x.getRequestURI().getRawPath() ;
        if( path.endsWith( "/Events" ) ) {
            x.getResponseHeaders().add( "Content-Type", "text/event-stream" ) ;
            x.sendResponseHeaders( 200, 0 ) ;
            try( OutputStream out = x.getResponseBody() ) {
                for( int i = 1; i <= 3; i++ ) {
                    out.write( ( "data: " + i + "\n\n" ).getBytes() ) ;
                    out.flush() ;
                    pause( 400 ) ;
                }
            }
            return ;
        }

        long bytes = 0 ;
        byte[] buffer = new byte[ 65536 ] ;
        try( InputStream in = x.getRequestBody() ) {
            for( int n ; ( n = in.read( buffer ) ) > 0 ; ) bytes += n ;
        }
        StringBuilder text = new StringBuilder( x.getRequestMethod() + " " + x.getRequestURI() + "\nbytes " + bytes + "\n" ) ;
        x.getRequestHeaders().forEach( ( k, v ) -> text.append( k.toLowerCase() ).append( "=" )
                                                       .append( String.join( "|", v ) ).append( "\n" ) ) ;
        byte[] body = text.toString().getBytes( StandardCharsets.UTF_8 ) ;
        x.getResponseHeaders().add( "X-Aster-Request-Id", "from-the-app" ) ;
        x.sendResponseHeaders( path.endsWith( "/Teapot" ) ? 418 : 200, body.length ) ;
        x.getResponseBody().write( body ) ;
        x.close() ;
    }

    /** Sends the lines of each handshake that are of interest, then an 'echo' for each message. */
    static ServerSocket webSocket( int port ) throws IOException {
        ServerSocket server = new ServerSocket( port, 5, InetAddress.getLoopbackAddress() ) ;
        Thread.startVirtualThread( () -> {
            while( !server.isClosed() ) {
                try {
                    Socket socket = server.accept() ;
                    Thread.startVirtualThread( () -> talk( socket ) ) ;
                }
                catch( IOException e ) {
                    return ;
                }
            }
        } ) ;
        return server ;
    }

    private static void talk( Socket socket ) {
        try( socket ) {
            InputStream in = socket.getInputStream() ;
            StringBuilder head = new StringBuilder() ;
            while( head.indexOf( "\r\n\r\n" ) < 0 ) {
                int c = in.read() ;
                if( c < 0 ) return ;
                head.append( ( char )c ) ;
            }
            String key = "" , user = "" ;
            for( String line : head.toString().split( "\r\n" ) ) {
                String lower = line.toLowerCase() ;
                if( lower.startsWith( "sec-websocket-key:" ) ) key = line.substring( 18 ).trim() ;
                if( lower.startsWith( "x-aster-user:" ) ) user += line.substring( 13 ).trim() ;
            }
            byte[] sha = MessageDigest.getInstance( "SHA-1" ).digest(
                    ( key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11" ).getBytes() ) ;
            OutputStream out = socket.getOutputStream() ;
            out.write( ( "HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n" +
                         "Sec-WebSocket-Accept: " + Base64.getEncoder().encodeToString( sha ) + "\r\n\r\n" ).getBytes() ) ;
            send( out, head.substring( 0, head.indexOf( " HTTP" ) ) + " user=" + user ) ;
            byte[] frame = new byte[ 1024 ] ;
            while( in.read( frame ) > 0 ) send( out, "echo" ) ;
        }
        catch( Exception e ) {
            // The other side has gone
        }
    }

    private static void send( OutputStream out, String text ) throws IOException {
        byte[] body = text.getBytes() ;
        out.write( new byte[]{ ( byte )0x81, ( byte )body.length } ) ;
        out.write( body ) ;
        out.flush() ;
    }

    static void pause( long millis ) {
        try {
            Thread.sleep( millis ) ;
        }
        catch( InterruptedException e ) {
            Thread.currentThread().interrupt() ;
        }
    }
}
