import hljs from 'highlight.js/lib/core' ;
import bash from 'highlight.js/lib/languages/bash' ;
import json from 'highlight.js/lib/languages/json' ;

// Only these are in the bundle, not all of the library's
hljs.registerLanguage( 'bash', bash ) ;
hljs.registerLanguage( 'json', json ) ;

/**
 * Code as HTML, with classes for its colours.
 *
 * @param language As written after the ``` in the Markdown. Without one, the
 *                 code stays plain. One that isn't registered here is an error.
 */
export function highlighted( code:string, language = '' ):string {
  return language ? hljs.highlight( code, { language } ).value : escaped( code ) ;
}

export function escaped( text:string ):string {
  return text.replaceAll( '&', '&amp;' ).replaceAll( '<', '&lt;' ).replaceAll( '"', '&quot;' ) ;
}
