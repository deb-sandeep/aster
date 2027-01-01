import calling from '../content/calling.md' ;
import pages from '../content/pages.md' ;
import problems from '../content/problems.md' ;
import routing from '../content/routing.md' ;
import start from '../content/start.md' ;
import { booksOf, Topic } from './book' ;

/** The manual, in the order of the tree. Each book is a file in content/. */
export const BOOKS:Topic[] = booksOf( [ start, pages, routing, calling, problems ] ) ;

/** Every topic in reading order. */
export const TOPICS:Topic[] = BOOKS.flatMap( withDescendants ) ;

export const FIRST_TOPIC = TOPICS[ 0 ] ;

const BY_ID = new Map( TOPICS.map( t => [ t.id, t ] ) ) ;

if( BY_ID.size !== TOPICS.length ) {
  throw new Error( 'Two topics of the manual have the same heading' ) ;
}

export function topicOf( id:string ):Topic | undefined {
  return BY_ID.get( id ) ;
}

function withDescendants( topic:Topic ):Topic[] {
  return [ topic, ...topic.children.flatMap( withDescendants ) ] ;
}
