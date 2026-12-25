import { Marked, Token, Tokens } from 'marked' ;
import { escaped, highlighted } from './highlight' ;

/** One page of the documentation. */
export interface Topic {
  // From the heading, as GitHub makes it for links: 'aster-ctl'
  id:string ;
  title:string ;
  // Its first paragraph, as HTML without the <p>. For the page above it
  summary:string ;
  html:string ;
  // For searching, in lowercase
  text:string ;
  // The topics it is in, outermost first
  path:Topic[] ;
  children:Topic[] ;
}

// Deeper headings stay inside the page
const DEEPEST_TOPIC = 4 ;

/** One book for each Markdown file. All at once, since they link to each other. */
export function booksOf( files:string[] ):Topic[] {
  const lexed = files.map( markdown => new Marked().lexer( markdown ) ) ;
  const ids = new Set( lexed.flat().filter( isTopic ).map( t => idOf( t.text ) ) ) ;
  const marked = markedFor( ids ) ;
  return lexed.map( tokens => bookOf( tokens, marked ) ) ;
}

function isTopic( token:Token ):token is Tokens.Heading {
  return token.type === 'heading' && token[ 'depth' ] <= DEEPEST_TOPIC ;
}

/**
 * Splits a file into topics, one for each heading. The file's title is the
 * outermost one.
 */
function bookOf( tokens:Token[], marked:Marked ):Topic {
  const open:Topic[] = [] ;
  let body:Token[] = [] ;
  let book:Topic | null = null ;

  const finish = () => {
    const topic = open.at( -1 ) ;
    if( topic ) {
      topic.summary = summaryOf( body, marked ) ;
      topic.html = marked.parser( body ) ;
      topic.text = `${topic.title} ${body.map( t => t.raw ).join( ' ' )}`.toLowerCase() ;
    }
    body = [] ;
  } ;

  for( const token of tokens ) {
    if( !isTopic( token ) ) {
      body.push( token ) ;
      continue ;
    }
    finish() ;
    open.length = Math.min( open.length, token.depth - 1 ) ;
    const topic:Topic = {
      id: idOf( token.text ),
      title: token.text.replaceAll( '`', '' ),
      summary: '',
      html: '',
      text: '',
      path: [ ...open ],
      children: [],
    } ;
    open.at( -1 )?.children.push( topic ) ;
    open.push( topic ) ;
    book ??= topic ;
  }
  finish() ;

  if( !book ) throw new Error( 'A book needs a title' ) ;
  return book ;
}

/** Empty if the topic starts with something else, such as a table. */
function summaryOf( body:Token[], marked:Marked ):string {
  const first = body.find( t => t.type !== 'space' ) ;
  return first?.type === 'paragraph' ? marked.parseInline( first[ 'text' ], { async: false } ) : '' ;
}

function idOf( heading:string ):string {
  return heading.toLowerCase().replace( /[^a-z0-9 _-]/g, '' ).replaceAll( ' ', '-' ) ;
}

/**
 * '#aster-ctl' leads to that topic, as does 'scripts.md#aster-ctl' from
 * another book. Links to other files of the repository become plain text, since
 * only the repository has them.
 */
function markedFor( ids:Set<string> ):Marked {
  return new Marked( {
    renderer: {
      link( { href, tokens } ) {
        const text = this.parser.parseInline( tokens ) ;
        const id = /^(?:[a-z-]+\.md)?#(.+)$/.exec( href )?.[ 1 ] ;
        if( id && ids.has( id ) ) {
          return `<a href="docs/${id}" data-topic="${id}">${text}</a>` ;
        }
        if( /^https?:\/\/[^"<>\s]+$/.test( href ) ) {
          return `<a href="${href}" target="_blank" rel="noopener">${text}</a>` ;
        }
        return text ;
      },
      code( { text, lang } ) {
        return `<pre><code>${highlighted( text, lang )}</code></pre>` ;
      },
      // A button, so that the keyboard can enlarge it too
      image( { href, text } ) {
        const alt = escaped( text ) ;
        return `<button type="button" class="figure" title="Enlarge">` +
               `<img src="${escaped( href )}" alt="${alt}"></button>` ;
      }
    }
  } ) ;
}
