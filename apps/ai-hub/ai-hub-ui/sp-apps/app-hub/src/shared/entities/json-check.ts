/** Where a text stops being JSON, and what is wrong there. */
export interface JsonMistake {
  // The first is 1
  line:number ;
  text:string ;
  problem:string ;
}

const SPACE = /\s*/y ;
const STRING = /"(?:[^"\\\x00-\x1f]|\\(?:["\\/bfnrt]|u[0-9a-fA-F]{4}))*"/y ;
const WORD = /-?(?:0|[1-9]\d*)(?:\.\d+)?(?:[eE][+-]?\d+)?(?![\w.])|(?:true|false|null)(?!\w)/y ;

class Mistake extends Error {
  constructor( readonly at:number, message:string ) {
    super( message ) ;
  }
}

/** Reads JSON only to find its first mistake. Every browser words its own differently, and Safari names no place. */
class Reader {

  private at = 0 ;

  constructor( private text:string ) {}

  readAll() {
    this.value( 'The configuration' ) ;
    if( this.next() !== '' ) this.fail( 'There is something after the end' ) ;
  }

  private value( expected:string ) {
    const c = this.next() ;
    if( c === '{' ) this.group() ;
    else if( c === '[' ) this.list() ;
    else if( c === '"' ) this.string() ;
    else if( c === '\'' ) this.fail( 'Texts need double quotes, not single ones' ) ;
    else if( c === '' || ',:]}'.includes( c ) ) this.fail( `${expected} is missing` ) ;
    else if( !this.take( WORD ) ) {
      this.fail( 'This is no value. Only numbers, true, false and null go without double quotes' ) ;
    }
  }

  private group() {
    this.at++ ;
    if( this.skip( '}' ) ) return ;
    do {
      const c = this.next() ;
      if( c === '}' ) this.fail( 'There is a comma too many before the }' ) ;
      if( c === '' ) this.fail( 'The text ends too early. A } is missing' ) ;
      if( c === ',' ) this.fail( 'There is a comma too many' ) ;
      if( c !== '"' ) this.fail( 'The name of a setting needs double quotes' ) ;
      const name = this.string() ;
      if( !this.skip( ':' ) ) this.fail( `A colon is missing after ${name}` ) ;
      this.value( `The value of ${name}` ) ;
    } while( this.skip( ',' ) ) ;
    this.end( '}' ) ;
  }

  private list() {
    this.at++ ;
    if( this.skip( ']' ) ) return ;
    do {
      if( this.next() === ']' ) this.fail( 'There is a comma too many before the ]' ) ;
      this.value( 'An entry of the list' ) ;
    } while( this.skip( ',' ) ) ;
    this.end( ']' ) ;
  }

  private end( bracket:string ) {
    if( this.skip( bracket ) ) return ;
    const c = this.next() ;
    if( c === '' ) this.fail( `The text ends too early. A ${bracket} is missing` ) ;
    this.fail( ']}:'.includes( c ) ? `A ${bracket} is expected instead of ${c}` : 'A comma is missing before this' ) ;
  }

  private string():string {
    const start = this.at ;
    if( !this.take( STRING ) ) this.fail( 'The text in quotes isn\'t closed, or has a \\ that isn\'t allowed' ) ;
    return this.text.slice( start, this.at ) ;
  }

  /** The next character that isn't a space, or nothing at the end. */
  private next():string {
    this.take( SPACE ) ;
    return this.text.charAt( this.at ) ;
  }

  private skip( c:string ):boolean {
    if( this.next() !== c ) return false ;
    this.at++ ;
    return true ;
  }

  private take( pattern:RegExp ):boolean {
    pattern.lastIndex = this.at ;
    if( !pattern.test( this.text ) ) return false ;
    this.at = pattern.lastIndex ;
    return true ;
  }

  private fail( problem:string ):never {
    throw new Mistake( this.at, problem ) ;
  }
}

/** Null if the text is JSON, as far as this can tell. */
export function findMistake( text:string ):JsonMistake | null {
  try {
    new Reader( text ).readAll() ;
    return null ;
  }
  catch( e ) {
    if( !( e instanceof Mistake ) ) throw e ;
    const line = text.slice( 0, e.at ).split( '\n' ).length ;
    return {
      line,
      text: text.split( '\n' )[ line - 1 ].trim(),
      problem: e.message,
    } ;
  }
}
