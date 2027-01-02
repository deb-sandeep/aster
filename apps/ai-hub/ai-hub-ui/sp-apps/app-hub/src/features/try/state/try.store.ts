import { computed, Injectable, OnDestroy, signal } from '@angular/core' ;
import '../../../shared/dictation/aster-dictation' ;
import { Application, JobAnswer, JobDetail } from '../../../shared/entities/hub' ;
import { BaseStore } from '../../../shared/state/base.store' ;

interface Picture {
  type:string ;
  data:string ;
  name:string ;
}

/** What was heard so far. The newest words can still change. */
interface Heard {
  settled:string ;
  newest:string ;
}

@Injectable()
export class TryStore extends BaseStore implements OnDestroy {

  readonly apps = signal<Application[]>( [] ) ;
  readonly appId = signal<number | null>( null ) ;
  readonly root = signal( '' ) ;
  readonly prompt = signal( '' ) ;
  readonly schema = signal( '' ) ;
  readonly pictures = signal<Picture[]>( [] ) ;

  readonly isAsking = signal( false ) ;
  readonly answer = signal<JobAnswer | null>( null ) ;
  readonly detail = signal<JobDetail | null>( null ) ;

  // Null unless somebody dictates
  readonly heard = signal<Heard | null>( null ) ;
  readonly level = signal( 0 ) ;
  readonly isFinishing = signal( false ) ;
  private dictation:AsterDictation | null = null ;

  readonly roots = computed( () => {
    const app = this.apps().find( a => a.id === this.appId() ) ;
    return app ? Object.keys( app.setup.roots ) : [] ;
  } ) ;

  load():Promise<boolean> {
    return this.attempt( async () => {
      this.apps.set( await this.api.getApps() ) ;
      if( this.apps().length > 0 ) {
        this.choose( this.apps()[ 0 ].id ) ;
      }
    } ) ;
  }

  choose( app:number ) {
    this.appId.set( app ) ;
    this.root.set( this.roots()[ 0 ] ?? '' ) ;
  }

  async addPictures( files:FileList | null ) {
    for( const file of Array.from( files ?? [] ) ) {
      const url = await new Promise<string>( ( resolve, reject ) => {
        const reader = new FileReader() ;
        reader.onload = () => resolve( reader.result as string ) ;
        reader.onerror = () => reject( reader.error ) ;
        reader.readAsDataURL( file ) ;
      } ) ;
      const picture = {
        type: file.type,
        data: url.slice( url.indexOf( ',' ) + 1 ),
        name: file.name,
      } ;
      this.pictures.update( list => [ ...list, picture ] ) ;
    }
  }

  ngOnDestroy() {
    this.dictation?.cancel() ;
  }

  /** Has to be called directly by a tap, or an iPad doesn't listen. */
  dictate() {
    const app = this.appId() ;
    if( app === null || this.heard() ) return ;
    this.isFinishing.set( false ) ;
    this.level.set( 0 ) ;
    this.heard.set( {
      settled: '',
      newest: '',
    } ) ;
    this.dictation = new AsterDictation( {
      url: this.api.dictationUrl(),
      getTicket: () => this.api.getTicket( app ),
      onText: ( settled, newest ) => this.heard.set( {
        settled,
        newest,
      } ),
      onLevel: level => this.level.set( level ),
      onDone: text => this.keep( text ),
      onFailed: reason => {
        // Better than nothing
        this.keep( `${this.heard()?.settled ?? ''} ${this.heard()?.newest ?? ''}` ) ;
        this.alerts.error( reason ) ;
      },
    } ) ;
    this.dictation.start() ;
  }

  stopDictation() {
    this.isFinishing.set( true ) ;
    this.dictation?.stop() ;
  }

  cancelDictation() {
    this.dictation?.cancel() ;
    this.heard.set( null ) ;
  }

  private keep( text:string ) {
    this.heard.set( null ) ;
    this.prompt.update( p => `${p.trim()} ${text.trim()}`.trim() ) ;
  }

  async ask() {
    const app = this.appId() ;
    if( app === null || this.isAsking() ) return ;
    this.isAsking.set( true ) ;
    this.answer.set( null ) ;
    this.detail.set( null ) ;
    await this.attempt( async () => {
      const job = await this.api.tryIt( app, this.request() ) ;
      let answer = await this.api.getAnswer( app, job ) ;
      while( answer.state === 'WAITING' || answer.state === 'RUNNING' ) {
        this.answer.set( answer ) ;
        answer = await this.api.getAnswer( app, job ) ;
      }
      this.answer.set( answer ) ;
      this.detail.set( await this.api.getJob( job ) ) ;
    } ) ;
    this.isAsking.set( false ) ;
  }

  private request():unknown {
    let schema:unknown ;
    if( this.schema().trim() ) {
      try {
        schema = JSON.parse( this.schema() ) ;
      }
      catch {
        throw new Error( 'The schema isn\'t valid JSON' ) ;
      }
    }
    return {
      root: this.root(),
      prompt: this.prompt(),
      images: this.pictures().map( ( { type, data } ) => ( { type, data } ) ),
      schema,
      purpose: 'try-it',
      fresh: true,
    } ;
  }
}
