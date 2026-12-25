import hljs from 'highlight.js/lib/core' ;
import bash from 'highlight.js/lib/languages/bash' ;
import ini from 'highlight.js/lib/languages/ini' ;
import java from 'highlight.js/lib/languages/java' ;
import json from 'highlight.js/lib/languages/json' ;
import sql from 'highlight.js/lib/languages/sql' ;
import typescript from 'highlight.js/lib/languages/typescript' ;
import xml from 'highlight.js/lib/languages/xml' ;
import yaml from 'highlight.js/lib/languages/yaml' ;

// Only these are in the bundle, not all of the library's
hljs.registerLanguage( 'bash', bash ) ;
hljs.registerLanguage( 'java', java ) ;
hljs.registerLanguage( 'json', json ) ;
hljs.registerLanguage( 'properties', ini ) ;
hljs.registerLanguage( 'sql', sql ) ;
hljs.registerLanguage( 'typescript', typescript ) ;
hljs.registerLanguage( 'xml', xml ) ;
hljs.registerLanguage( 'yaml', yaml ) ;

// How to call a script: 'aster-build <id> [--server-db]'
hljs.registerLanguage( 'usage', () => ( {
  name: 'Usage',
  contains: [
    { scope: 'title', begin: /^[\w.-]+/ },
    { scope: 'title', begin: /(?<=\| )[\w.-]+/ },
    { scope: 'variable', begin: /<[^>\n]+>/ },
    { scope: 'attr', begin: /--[\w-]+/ },
    { scope: 'comment', begin: /[[\]]|\.\.\./ },
  ],
} ) ) ;

// A folder tree, with a description after some of the names
hljs.registerLanguage( 'tree', () => ( {
  name: 'Tree',
  contains: [
    { scope: 'comment', begin: /[│├└─]+/ },
    { scope: 'comment', begin: / {2,}(?=[a-z])/, end: /$/ },
    { scope: 'variable', begin: /<[^>\n]+>|\$[A-Z_]+/ },
  ],
} ) ) ;

/**
 * Code as HTML, with classes for its colours.
 *
 * @param language As written after the ``` in the Markdown. Without one, the
 *                 code stays plain. One that isn't registered here is an error.
 */
export function highlighted( code:string, language = '' ):string {
  const name = language || 'plaintext' ;
  if( name === 'plaintext' ) return escaped( code ) ;
  return hljs.highlight( code, { language: name } ).value ;
}

export function escaped( text:string ):string {
  return text.replaceAll( '&', '&amp;' ).replaceAll( '<', '&lt;' ).replaceAll( '"', '&quot;' ) ;
}
