import { Marked, MarkedExtension, Token, TokenizerAndRendererExtension, Tokens } from 'marked' ;
import { escaped, highlighted } from '../../../shared/highlight' ;

/** One page of the manual. */
export interface Topic {
  // From the heading, as GitHub makes it for links: 'try-it'
  id:string ;
  title:string ;
  // Of the page that it describes, such as 'bi-activity'. Or empty
  icon:string ;
  // Its first paragraph, as HTML without the <p>. For the page above it
  summary:string ;
  html:string ;
  // For searching, in lowercase
  text:string ;
  // The topics it is in, outermost first
  path:Topic[] ;
  children:Topic[] ;
}

// ':bi-activity:' is an icon, and ':tier-local:' the dot of a tier
const ICON = /^:(bi|tier)-([a-z0-9-]+):/ ;
const LEADING_ICON = /^:(bi-[a-z0-9-]+): / ;

const ICONS:TokenizerAndRendererExtension = {
  name: 'icon',
  level: 'inline',
  start: source => source.search( /:(bi|tier)-/ ),
  tokenizer: source => {
    const found = ICON.exec( source ) ;
    return found ? {
      type: 'icon',
      raw: found[ 0 ],
      set: found[ 1 ],
      name: found[ 2 ],
    } : undefined ;
  },
  renderer: ( { set, name } ) => set === 'bi'
    ? `<i class="bi bi-${name}" aria-hidden="true"></i>`
    : `<span class="tier-dot ${name.toUpperCase()}"></span>`,
} ;

// For splitting the text as well as for showing it
const ICONS_TOO:MarkedExtension = {
  extensions: [ ICONS ],
} ;

// Deeper headings stay inside the page
const DEEPEST_TOPIC = 4 ;

/** One book for each Markdown file. All at once, since they link to each other. */
export function booksOf( files:string[] ):Topic[] {
  const lexed = files.map( markdown => new Marked( ICONS_TOO ).lexer( markdown ) ) ;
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
      topic.text = `${topic.title} ${body.map( t => t.raw ).join( ' ' )}`.replace( /:(bi|tier)-[a-z0-9-]+:/g, '' ).toLowerCase() ;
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
      title: token.text.replace( LEADING_ICON, '' ).replaceAll( '`', '' ),
      icon: LEADING_ICON.exec( token.text )?.[ 1 ] ?? '',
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
  return heading.replace( LEADING_ICON, '' ).toLowerCase().replace( /[^a-z0-9 _-]/g, '' ).replaceAll( ' ', '-' ) ;
}

/**
 * '#roots' leads to that topic, as does 'pages.md#roots' from another book.
 * '/live' leads to that page of the application. What leads nowhere becomes
 * plain text.
 */
function markedFor( ids:Set<string> ):Marked {
  return new Marked( ICONS_TOO, {
    renderer: {
      link( { href, tokens } ) {
        const text = this.parser.parseInline( tokens ) ;
        const id = /^(?:[a-z-]+\.md)?#(.+)$/.exec( href )?.[ 1 ] ;
        if( id && ids.has( id ) ) {
          return `<a href="help/${id}" data-route="/help/${id}">${text}</a>` ;
        }
        if( /^\/[a-z]+$/.test( href ) ) {
          return `<a href="${href.slice( 1 )}" data-route="${href}">${text}</a>` ;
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
        return `<button type="button" class="figure" title="Enlarge">` +
               `<img src="${escaped( href )}" alt="${escaped( text )}"></button>` ;
      }
    }
  } ) ;
}
