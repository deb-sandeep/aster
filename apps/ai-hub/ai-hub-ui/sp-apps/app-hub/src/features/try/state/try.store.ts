import { computed, Injectable, signal } from '@angular/core' ;
import { Application, JobAnswer, JobDetail } from '../../../shared/entities/hub' ;
import { BaseStore } from '../../../shared/state/base.store' ;

interface Picture {
  type:string ;
  data:string ;
  name:string ;
}

@Injectable()
export class TryStore extends BaseStore {

  readonly apps = signal<Application[]>( [] ) ;
  readonly appId = signal<number | null>( null ) ;
  readonly root = signal( '' ) ;
  readonly prompt = signal( '' ) ;
  readonly schema = signal( '' ) ;
  readonly pictures = signal<Picture[]>( [] ) ;

  readonly isAsking = signal( false ) ;
  readonly answer = signal<JobAnswer | null>( null ) ;
  readonly detail = signal<JobDetail | null>( null ) ;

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
