import { computed, inject, Injectable, signal } from '@angular/core' ;
import { PageTitleService } from '@aster/client-core' ;
import { JobDetail } from '../../../shared/entities/hub' ;
import { pretty } from '../../../shared/entities/json' ;
import { BaseStore } from '../../../shared/state/base.store' ;

/** One stored text, or a part of one that is worth reading by itself. */
interface Section {
  id:string ;
  title:string ;
  // Empty, or what has to be known before reading
  note:string ;
  text:string ;
  isOpen:boolean ;
}

/** What an attempt led to: a response, or only an error if there was none. */
interface Received {
  status?:number ;
  body?:string ;
  error?:string ;
}

const IMAGE = /sha256:([0-9a-f]{64})/g ;

function parsed( text:string ):any {
  try {
    return JSON.parse( text ) ;
  }
  catch {
    return null ;
  }
}

function section( id:string, title:string, text:string, isOpen = false, note = '' ):Section {
  return {
    id,
    title,
    note,
    text,
    isOpen,
  } ;
}

/** What the model wrote, without what its gateway wraps around it: Ollama, or else OpenRouter. */
function replyIn( body:string ):string | null {
  const reply = parsed( body ) ;
  const text = ( reply?.message ?? reply?.choices?.[ 0 ]?.message )?.content ;
  return typeof text === 'string' && text !== '' ? text : null ;
}

/** What the application asked and got comes first, and then each attempt. */
function sectionsOf( content:Record<string, string> ):Section[] {
  const first:Section[] = [] ;
  const attempts:Section[] = [] ;
  for( const [ part, text ] of Object.entries( content ) ) {
    const [ , number, kind ] = /^a(\d+)\.(sent|received)$/.exec( part ) ?? [] ;
    if( part === 'request' ) {
      first.unshift( section( part, 'What the application asked', text, true ) ) ;
    }
    else if( part === 'result' ) {
      const result = parsed( text ) ;
      const answer = result?.text ?? ( result?.json ? pretty( result.json ) : null ) ;
      if( answer ) {
        first.push( section( 'answer', 'The answer', answer, true ) ) ;
      }
      attempts.push( section( part, 'All that the application got', text, !answer ) ) ;
    }
    else if( kind === 'sent' ) {
      attempts.push( section( part, `Attempt ${number}: sent to the model`, text ) ) ;
    }
    else {
      // The body is JSON, as text within the JSON of the file
      const received = parsed( text ) as Received | null ;
      if( received?.error ) {
        attempts.push( section( part, `Attempt ${number}: no response`, received.error ) ) ;
        continue ;
      }
      const body = received?.body ?? text ;
      const reply = replyIn( body ) ;
      if( reply !== null ) {
        attempts.push( section( `${part}.reply`, `Attempt ${number}: what the model wrote`, reply ) ) ;
      }
      const note = received?.status ? `HTTP ${received.status}` : '' ;
      attempts.push( section( part, `Attempt ${number}: received from the gateway`, body, false, note ) ) ;
    }
  }
  return [ ...first, ...attempts ] ;
}

@Injectable()
export class JobStore extends BaseStore {

  private title = inject( PageTitleService ) ;

  readonly detail = signal<JobDetail | null>( null ) ;
  private content = signal<Record<string, string>>( {} ) ;

  readonly sections = computed( () => sectionsOf( this.content() ) ) ;

  readonly images = computed( () => {
    const hashes = [ ...( this.content()[ 'request' ] ?? '' ).matchAll( IMAGE ) ].map( m => m[ 1 ] ) ;
    return [ ...new Set( hashes ) ].map( h => this.api.imageUrl( this.detail()!.job.id, h ) ) ;
  } ) ;

  readonly zipUrl = computed( () => this.api.zipUrl( this.detail()?.job.id ?? 0 ) ) ;

  load( id:number ):Promise<boolean> {
    return this.attempt( async () => {
      this.content.set( {} ) ;
      this.detail.set( await this.api.getJob( id ) ) ;
      this.title.setTitle( ` ${id}` ) ;
      if( this.isAuditor && this.detail()!.job.prunedAt === null ) {
        this.content.set( await this.api.getContent( id ) ) ;
      }
    } ) ;
  }
}
