import { Marked } from 'marked' ;
import { escaped, highlighted, isKnown } from '../../highlight' ;

// Models use it to break lines in tables
const LINE_BREAK = /^<br\s*\/?>$/i ;

/**
 * A model wrote it, so nothing in it is trusted: HTML is shown as text, and
 * pictures aren't loaded, since their addresses could carry data away. Angular
 * also cleans the result.
 */
const MARKED = new Marked( {
  gfm: true,
  // As in a chat, each line of the text is a line here
  breaks: true,
  renderer: {
    html: ( { text } ) => LINE_BREAK.test( text.trim() ) ? '<br>' : escaped( text ),
    link( { href, tokens } ) {
      const text = this.parser.parseInline( tokens ) ;
      return /^https?:\/\/[^"<>\s]+$/.test( href )
        ? `<a href="${escaped( href )}" target="_blank" rel="noopener noreferrer">${text}</a>`
        : text ;
    },
    image: ( { href, text } ) => escaped( `[Picture: ${text || href}]` ),
    code( { text, lang } ) {
      const language = lang?.trim().split( /\s/ )[ 0 ].toLowerCase() ?? '' ;
      return `<pre><code>${highlighted( text, isKnown( language ) ? language : '' )}</code></pre>` ;
    },
  },
} ) ;

export function replyHtml( markdown:string ):string {
  return MARKED.parse( markdown, { async: false } ) ;
}
