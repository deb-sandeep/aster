import { findMistake } from './json-check' ;

export function pretty( value:unknown ):string {
  return JSON.stringify( value, null, 2 ) ;
}

/** Indented if it is JSON, or else as it is. */
export function prettyText( text:string ):string {
  try {
    return pretty( JSON.parse( text ) ) ;
  }
  catch {
    return text ;
  }
}

export function parseJson<T>( text:unknown ):T {
  try {
    return JSON.parse( String( text ) ) as T ;
  }
  catch( e ) {
    const mistake = findMistake( String( text ) ) ;
    if( mistake === null ) throw new Error( `This isn't valid JSON. ${( e as Error ).message}` ) ;
    throw new Error( `Line ${mistake.line}: ${mistake.problem}${mistake.text ? `: ${mistake.text}` : ''}` ) ;
  }
}

export function saveAsFile( name:string, value:unknown ) {
  const url = URL.createObjectURL( new Blob( [ pretty( value ) ], { type: 'application/json' } ) ) ;
  const a = document.createElement( 'a' ) ;
  a.href = url ;
  a.download = name ;
  a.click() ;
  URL.revokeObjectURL( url ) ;
}
