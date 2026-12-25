import { computed, Injectable, signal } from '@angular/core' ;
import { Topic } from './book' ;
import { BOOKS, topicOf, TOPICS } from './library' ;

@Injectable()
export class DocsStore {

  readonly books = BOOKS ;

  readonly topic = signal<Topic | null>( null ) ;
  readonly expanded = signal<ReadonlySet<string>>( new Set( BOOKS.map( b => b.id ) ) ) ;
  readonly query = signal( '' ) ;

  readonly previous = computed( () => this.neighbour( -1 ) ) ;
  readonly next = computed( () => this.neighbour( 1 ) ) ;

  /** Topics with every word of the query, those with one in the title first. Null: no query. */
  readonly found = computed( () => {
    const words = this.query().toLowerCase().split( /\s+/ ).filter( w => w ) ;
    if( words.length === 0 ) return null ;

    const matches = TOPICS.filter( t => words.every( w => t.text.includes( w ) ) ) ;
    const inTitle = ( t:Topic ) => words.some( w => t.title.toLowerCase().includes( w ) ) ;
    return [ ...matches.filter( inTitle ), ...matches.filter( t => !inTitle( t ) ) ] ;
  } ) ;

  open( id:string ) {
    const topic = topicOf( id ) ?? null ;
    this.topic.set( topic ) ;
    if( topic ) {
      this.expanded.update(
        e => new Set( [ ...e, ...topic.path.map( t => t.id ), topic.id ] ) ) ;
    }
  }

  toggle( topic:Topic ) {
    this.expanded.update( e => {
      const changed = new Set( e ) ;
      if( !changed.delete( topic.id ) ) {
        changed.add( topic.id ) ;
      }
      return changed ;
    } ) ;
  }

  private neighbour( by:number ):Topic | null {
    const topic = this.topic() ;
    return topic ? TOPICS[ TOPICS.indexOf( topic ) + by ] ?? null : null ;
  }
}
