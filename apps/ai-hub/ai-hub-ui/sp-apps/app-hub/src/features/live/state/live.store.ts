import { computed, Injectable, OnDestroy, signal } from '@angular/core' ;
import { LiveModel, LiveView } from '../../../shared/entities/hub' ;
import { BaseStore } from '../../../shared/state/base.store' ;

// The server sends something every 10 seconds
const SILENCE_MS = 25_000 ;
const FIRST_RETRY_MS = 1000 ;
const MAX_RETRY_MS = 15_000 ;

export interface GatewayGroup {
  name:string ;
  enabled:boolean ;
  running:number ;
  max:number ;
  hold:LiveView[ 'gateways' ][ number ][ 'hold' ] ;
  models:LiveModel[] ;
}

/** Follows the hub. Each message has everything, so nothing has to be put together here. */
@Injectable()
export class LiveStore extends BaseStore implements OnDestroy {

  private latest = signal<LiveView | null>( null ) ;
  private frozen = signal<LiveView | null>( null ) ;

  readonly isConnected = signal( false ) ;
  readonly app = signal( '' ) ;
  readonly now = signal( Date.now() ) ;

  readonly isPaused = computed( () => this.frozen() !== null ) ;
  readonly view = computed( () => this.frozen() ?? this.latest() ) ;

  private isShown = computed( () => {
    const app = this.app() ;
    return ( job:{ app:string } ) => app === '' || job.app === app ;
  } ) ;

  readonly running = computed( () => ( this.view()?.running ?? [] ).filter( this.isShown() ) ) ;
  readonly waiting = computed( () => ( this.view()?.waiting ?? [] ).filter( this.isShown() ) ) ;
  readonly ended = computed( () => ( this.view()?.ended ?? [] ).filter( this.isShown() ) ) ;

  readonly apps = computed( () => {
    const v = this.view() ;
    if( !v ) return [] ;
    const names = [ ...v.running, ...v.waiting, ...v.ended ].map( j => j.app ) ;
    return [ ...new Set( this.app() ? [ ...names, this.app() ] : names ) ].sort() ;
  } ) ;

  readonly groups = computed<GatewayGroup[]>( () => ( this.view()?.gateways ?? [] ).map( g => ( {
    ...g,
    models: this.view()!.models.filter( m => m.gateway === g.name ),
  } ) ) ) ;

  private names = computed( () => new Map( ( this.view()?.models ?? [] ).map( m => [ m.name, m.displayName ] ) ) ) ;

  readonly lastMinute = computed( () => {
    const after = this.now() - 60_000 ;
    return ( this.view()?.ended ?? [] ).filter( j => Date.parse( j.at ) > after ).length ;
  } ) ;

  private socket:WebSocket | null = null ;
  private retryMs = FIRST_RETRY_MS ;
  private heardAt = Date.now() ;
  private retry:ReturnType<typeof setTimeout> | undefined ;
  private clock = setInterval( () => this.tick(), 1000 ) ;
  private isOver = false ;
  // The browser's clock can be wrong, the server's counts
  private clockOffset = 0 ;

  nameOf( model:string | null ):string {
    return model === null ? '' : this.names().get( model ) ?? model ;
  }

  connect() {
    this.heardAt = Date.now() ;
    const socket = new WebSocket( this.api.liveUrl() ) ;
    this.socket = socket ;
    socket.onmessage = message => {
      const view = JSON.parse( message.data ) as LiveView ;
      this.clockOffset = Date.parse( view.at ) - Date.now() ;
      this.heardAt = Date.now() ;
      this.retryMs = FIRST_RETRY_MS ;
      this.latest.set( view ) ;
      this.isConnected.set( true ) ;
    } ;
    socket.onclose = event => {
      if( this.isOver || socket !== this.socket ) return ;
      // The server ends each connection after a few minutes, which nobody has to see
      if( event.code !== 1000 ) {
        this.isConnected.set( false ) ;
        this.retryMs = Math.min( this.retryMs * 2, MAX_RETRY_MS ) ;
      }
      this.retry = setTimeout( () => this.connect(), event.code === 1000 ? 0 : this.retryMs ) ;
    } ;
  }

  ngOnDestroy() {
    this.isOver = true ;
    clearInterval( this.clock ) ;
    clearTimeout( this.retry ) ;
    this.socket?.close() ;
  }

  togglePause() {
    this.frozen.update( f => f === null ? this.latest() : null ) ;
  }

  private tick() {
    if( !this.isPaused() ) {
      this.now.set( Date.now() + this.clockOffset ) ;
    }
    if( this.socket?.readyState === WebSocket.OPEN && Date.now() - this.heardAt > SILENCE_MS ) {
      this.isConnected.set( false ) ;
      this.socket.close( 4000 ) ;
    }
  }

  // ---------------- What an operator can do ----------------

  terminate( job:number ):Promise<boolean> {
    return this.attempt( async () => { await this.api.terminate( job ) ; } ) ;
  }

  cancel( job:number ):Promise<boolean> {
    return this.attempt( async () => { await this.api.cancel( job ) ; } ) ;
  }

  togglePassThrough( model:LiveModel ):Promise<boolean> {
    return this.attempt( async () => { await this.api.passThrough( model.name, !model.passthrough ) ; } ) ;
  }

  release( model:string ):Promise<boolean> {
    return this.attempt( async () => { await this.api.release( model ) ; } ) ;
  }
}
