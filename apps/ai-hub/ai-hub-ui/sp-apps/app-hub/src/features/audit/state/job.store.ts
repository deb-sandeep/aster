import { computed, inject, Injectable, signal } from '@angular/core' ;
import { PageTitleService } from '@aster/client-core' ;
import { JobDetail } from '../../../shared/entities/hub' ;
import { prettyText } from '../../../shared/entities/json' ;
import { BaseStore } from '../../../shared/state/base.store' ;

interface File {
  part:string ;
  title:string ;
  text:string ;
}

interface Received {
  status:number ;
  body:string ;
}

const IMAGE = /sha256:([0-9a-f]{64})/g ;

function titleOf( part:string ):string {
  if( part === 'request' ) return 'What the application asked' ;
  if( part === 'result' ) return 'What the application got' ;
  const [ , number, kind ] = /^a(\d+)\.(sent|received)$/.exec( part ) ?? [] ;
  return kind === 'sent' ? `Attempt ${number}: sent to the model` : `Attempt ${number}: received from it` ;
}

// The reply of a provider is JSON, as text within the JSON of the file
function readable( part:string, text:string ):string {
  if( !part.endsWith( '.received' ) ) return prettyText( text ) ;
  try {
    const received = JSON.parse( text ) as Received ;
    return `HTTP ${received.status}\n${prettyText( received.body )}` ;
  }
  catch {
    return text ;
  }
}

@Injectable()
export class JobStore extends BaseStore {

  private title = inject( PageTitleService ) ;

  readonly detail = signal<JobDetail | null>( null ) ;
  private content = signal<Record<string, string>>( {} ) ;

  readonly files = computed<File[]>( () => Object.entries( this.content() ).map( ( [ part, text ] ) => ( {
    part,
    title: titleOf( part ),
    text: readable( part, text ),
  } ) ) ) ;

  readonly images = computed( () => {
    const hashes = [ ...( this.content()[ 'request' ] ?? '' ).matchAll( IMAGE ) ].map( m => m[ 1 ] ) ;
    return [ ...new Set( hashes ) ].map( h => this.api.imageUrl( this.detail()!.job.id, h ) ) ;
  } ) ;

  readonly zipUrl = computed( () => this.api.zipUrl( this.detail()?.job.id ?? 0 ) ) ;

  load( id:number ):Promise<boolean> {
    return this.attempt( async () => {
      this.content.set( {} ) ;
      this.detail.set( await this.api.getJob( id ) ) ;
      this.title.setTitle( String( id ) ) ;
      if( this.isAuditor && this.detail()!.job.prunedAt === null ) {
        this.content.set( await this.api.getContent( id ) ) ;
      }
    } ) ;
  }
}
