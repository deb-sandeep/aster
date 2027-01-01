import { Component, computed, input, linkedSignal, ViewEncapsulation } from '@angular/core' ;
import { pretty } from '../../entities/json' ;
import { highlighted } from '../../highlight' ;
import { replyHtml } from './reply-markdown' ;

type View = 'MARKDOWN' | 'JSON' | 'RAW' ;

// Models often put JSON into a block of code, although nobody asked for that
const ONLY_A_BLOCK = /^\s*```(?:json)?\s*\n([\s\S]*?)\n?\s*```\s*$/i ;

/** A group or a list. Null for anything else, also for a mere number or word. */
function jsonIn( text:string ):object | null {
  try {
    const value:unknown = JSON.parse( ONLY_A_BLOCK.exec( text )?.[ 1 ] ?? text ) ;
    return typeof value === 'object' ? value : null ;
  }
  catch {
    return null ;
  }
}

/** What a model replied, formatted as what it seems to be, or exactly as it came. */
@Component( {
  selector: 'reply-view',
  templateUrl: './reply-view.component.html',
  styleUrl: './reply-view.component.css',
  // Its styles must reach the HTML made from the reply. Each one starts with
  // the element's name instead.
  encapsulation: ViewEncapsulation.None
} )
export class ReplyViewComponent {

  text = input.required<string>() ;

  protected json = computed( () => jsonIn( this.text() ) ) ;
  protected guess = computed<View>( () => this.json() === null ? 'MARKDOWN' : 'JSON' ) ;
  // Each new reply starts with its own format
  protected view = linkedSignal<string, View>( {
    source: this.text,
    computation: () => this.guess(),
  } ) ;

  protected markdownHtml = computed( () => replyHtml( this.text() ) ) ;
  protected jsonHtml = computed( () => highlighted( pretty( this.json() ), 'json' ) ) ;
}
