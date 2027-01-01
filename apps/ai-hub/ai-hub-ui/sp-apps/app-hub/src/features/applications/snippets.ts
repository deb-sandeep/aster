export interface Snippet {
  name:string ;
  code:string ;
}

/** Ready to copy into an application. The key is left for the reader to put in. */
export function snippets( server:string, root:string ):Snippet[] {
  const url = `http://${server}/ai/v1/Ask` ;
  return [
    {
      name: 'curl',
      code: `curl ${url} \\
  -H "Authorization: Bearer $AI_HUB_KEY" \\
  -H "Content-Type: application/json" \\
  -d '{ "root": "${root}", "prompt": "Explain osmosis in two lines" }'`,
    },
    {
      name: 'PHP',
      code: `$request = curl_init( '${url}' ) ;
curl_setopt_array( $request, [
    CURLOPT_RETURNTRANSFER => true,
    CURLOPT_TIMEOUT        => 300,
    CURLOPT_HTTPHEADER     => [ 'Authorization: Bearer ' . $key, 'Content-Type: application/json' ],
    CURLOPT_POSTFIELDS     => json_encode( [ 'root' => '${root}', 'prompt' => $prompt ] ),
] ) ;
$reply = json_decode( curl_exec( $request ), true ) ;
if( curl_getinfo( $request, CURLINFO_RESPONSE_CODE ) != 200 ) {
    throw new Exception( $reply[ 'executionResult' ][ 'message' ] ?? 'The AI hub did not answer' ) ;
}
$text = $reply[ 'data' ][ 'text' ] ;`,
    },
    {
      name: 'Java',
      code: `HttpRequest request = HttpRequest.newBuilder( URI.create( "${url}" ) )
        .timeout( Duration.ofMinutes( 5 ) )
        .header( "Authorization", "Bearer " + key )
        .header( "Content-Type", "application/json" )
        .POST( BodyPublishers.ofString( mapper.writeValueAsString( Map.of( "root", "${root}", "prompt", prompt ) ) ) )
        .build() ;
HttpResponse<String> reply = HttpClient.newHttpClient().send( request, BodyHandlers.ofString() ) ;
JsonNode body = mapper.readTree( reply.body() ) ;
if( reply.statusCode() != 200 ) throw new IOException( body.at( "/executionResult/message" ).asText() ) ;
String text = body.at( "/data/text" ).asText() ;`,
    },
  ] ;
}
