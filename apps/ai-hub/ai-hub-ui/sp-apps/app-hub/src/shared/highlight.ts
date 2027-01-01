import hljs from 'highlight.js/lib/core' ;
import bash from 'highlight.js/lib/languages/bash' ;
import css from 'highlight.js/lib/languages/css' ;
import java from 'highlight.js/lib/languages/java' ;
import javascript from 'highlight.js/lib/languages/javascript' ;
import json from 'highlight.js/lib/languages/json' ;
import php from 'highlight.js/lib/languages/php' ;
import python from 'highlight.js/lib/languages/python' ;
import sql from 'highlight.js/lib/languages/sql' ;
import typescript from 'highlight.js/lib/languages/typescript' ;
import xml from 'highlight.js/lib/languages/xml' ;
import yaml from 'highlight.js/lib/languages/yaml' ;

// Only these are in the bundle, not all of the library's
hljs.registerLanguage( 'bash', bash ) ;
hljs.registerLanguage( 'css', css ) ;
hljs.registerLanguage( 'java', java ) ;
hljs.registerLanguage( 'javascript', javascript ) ;
hljs.registerLanguage( 'json', json ) ;
hljs.registerLanguage( 'php', php ) ;
hljs.registerLanguage( 'python', python ) ;
hljs.registerLanguage( 'sql', sql ) ;
hljs.registerLanguage( 'typescript', typescript ) ;
hljs.registerLanguage( 'xml', xml ) ;
hljs.registerLanguage( 'yaml', yaml ) ;

/** Also by another name of it, such as 'js'. */
export function isKnown( language:string ):boolean {
  return hljs.getLanguage( language ) !== undefined ;
}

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
