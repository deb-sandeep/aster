import { DOCUMENT } from '@angular/common' ;
import { Component, computed, DestroyRef, effect, ElementRef, inject, input, model, signal,
         untracked, viewChild } from '@angular/core' ;
import { Screenshot, ScreenshotApiService } from '../api/screenshot-api.service' ;
import { PlaybackStore } from '../state/playback.store' ;

/** A part of the film that one can jump to. */
export interface Chapter {
  // Position of its first image
  at:number ;
  label:string ;
  color:string ;
}

// Images a second
const SPEEDS = [ 0.5, 1, 2, 4, 8, 12, 24 ] ;
const TRANSITION_MS = 450 ;
// Faster than this, a transition would only blur the images
const FASTEST_WITH_TRANSITION = 8 ;
const END_MS = 5000 ;
const IDLE_MS = 2500 ;
const LEAST_AHEAD = 8 ;
const KEPT_BEHIND = 4 ;

/**
 * Plays any list of screenshots as a film. Images are fetched ahead, and the film
 * waits for one that is late instead of leaving it out. What is put inside the
 * element is the caption, which is also there on the whole screen.
 */
@Component( {
  selector: 'film-player',
  templateUrl: './film-player.component.html',
  styleUrl: './film-player.component.css',
  host: {
    '[class.idle]': 'idle()',
    '[class.full]': 'full()',
    '(document:keydown)': 'keyPressed( $event )',
    '(document:fullscreenchange)': 'fullscreenChanged()',
    '(pointermove)': 'wake()',
  },
} )
export class FilmPlayerComponent {

  private api = inject( ScreenshotApiService ) ;
  private playback = inject( PlaybackStore ) ;
  private document = inject( DOCUMENT ) ;
  private host = inject<ElementRef<HTMLElement>>( ElementRef ).nativeElement ;
  private canvas = viewChild.required<ElementRef<HTMLCanvasElement>>( 'canvas' ) ;

  shots = input.required<Screenshot[]>() ;

  /**
   * Another name is another film, which starts to play unless the user has paused the
   * last one. Its images can change meanwhile.
   */
  film = input.required<string>() ;
  chapters = input<Chapter[]>( [] ) ;
  startSpeed = input( 4 ) ;

  /** Shown over the last image, before the film begins again. */
  ending = input<string[]>( [] ) ;

  /** Position of the image that is shown. */
  index = model( 0 ) ;

  protected playing = signal( false ) ;
  protected speed = signal( 4 ) ;
  protected sliding = signal( false ) ;
  protected ended = signal( false ) ;
  protected full = signal( false ) ;
  protected idle = signal( false ) ;
  protected canBeFull = !!this.host.requestFullscreen ;

  protected isSlowest = computed( () => this.speed() === SPEEDS[ 0 ] ) ;
  protected isFastest = computed( () => this.speed() === SPEEDS.at( -1 ) ) ;
  protected label = computed( () => {
    const shot = this.shots()[ this.index() ] ;
    return shot ? `Screenshot of ${shot.date}, ${shot.time.slice( 0, 2 )}:${shot.time.slice( 2, 4 )}` : '' ;
  } ) ;
  protected parts = computed( () => {
    const count = this.shots().length ;
    return this.chapters().map( ( chapter, i, all ) => ( {
      ...chapter,
      percent: ( ( all[ i + 1 ]?.at ?? count ) - chapter.at ) * 100 / count,
    } ) ) ;
  } ) ;
  protected chapter = computed(
    () => this.chapters().findLast( chapter => chapter.at <= this.index() ) ?? null ) ;

  private images = new Map<number, HTMLImageElement>() ;
  private request = 0 ;
  private lastTick = 0 ;
  private sinceStep = 0 ;
  private idleTimer = 0 ;
  private shown:HTMLImageElement | null = null ;
  private leaving:HTMLImageElement | null = null ;
  private transitionLeft = 0 ;
  private wakeLock:WakeLockSentinel | null = null ;

  constructor() {
    effect( () => {
      const shots = this.shots() ;
      untracked( () => {
        this.images.clear() ;
        this.shown = this.leaving = null ;
        this.transitionLeft = 0 ;
        this.sinceStep = 0 ;
        this.ended.set( false ) ;
        if( this.index() >= shots.length ) {
          this.index.set( 0 ) ;
        }
      } ) ;
    } ) ;
    effect( () => {
      this.film() ;
      untracked( () => this.speed.set( this.startSpeed() ) ) ;
    } ) ;
    effect( () => {
      this.film() ;
      if( !this.playback.isKnown() ) return ;
      untracked( () => this.playing.set(
        this.shots().length > 1 && !this.playback.paused() && !this.prefersStill() ) ) ;
    } ) ;
    // Also for a jump from outside
    effect( () => {
      this.index() ;
      this.shots() ;
      untracked( () => this.fetchAhead() ) ;
    } ) ;
    this.request = requestAnimationFrame( now => this.tick( now ) ) ;
    inject( DestroyRef ).onDestroy( () => {
      cancelAnimationFrame( this.request ) ;
      clearTimeout( this.idleTimer ) ;
      this.wakeLock?.release() ;
      this.images.clear() ;
    } ) ;
  }

  protected toggle() {
    this.setPlaying( !this.playing() ) ;
    this.ended.set( false ) ;
    this.sinceStep = 0 ;
    if( this.playing() && this.index() === this.shots().length - 1 ) {
      this.index.set( 0 ) ;
    }
  }

  protected seek( index:number ) {
    this.ended.set( false ) ;
    this.sinceStep = 0 ;
    this.index.set( Math.max( 0, Math.min( this.shots().length - 1, index ) ) ) ;
  }

  protected step( offset:number ) {
    this.setPlaying( false ) ;
    this.seek( this.index() + offset ) ;
  }

  protected changeSpeed( offset:number ) {
    const at = SPEEDS.indexOf( this.speed() ) + offset ;
    this.speed.set( SPEEDS[ Math.max( 0, Math.min( SPEEDS.length - 1, at ) ) ] ) ;
  }

  protected toggleFull() {
    if( this.document.fullscreenElement ) {
      this.document.exitFullscreen() ;
    }
    else if( this.canBeFull ) {
      this.host.requestFullscreen().catch( () => {} ) ;
    }
  }

  protected fullscreenChanged() {
    this.full.set( this.document.fullscreenElement === this.host ) ;
    this.wake() ;
    this.keepScreenOn( this.full() ) ;
  }

  protected wake() {
    this.idle.set( false ) ;
    clearTimeout( this.idleTimer ) ;
    if( this.full() ) {
      this.idleTimer = window.setTimeout( () => this.idle.set( this.full() ), IDLE_MS ) ;
    }
  }

  protected keyPressed( event:KeyboardEvent ) {
    const target = event.target as HTMLElement ;
    if( event.metaKey || event.ctrlKey || event.altKey ) return ;
    if( target.closest?.( 'input, select, textarea' ) ) return ;
    // A button or link does its own thing with the space bar
    if( event.key === ' ' && target.closest?.( 'button, a' ) ) return ;

    switch( event.key ) {
      case ' ': this.toggle() ; break ;
      case 'ArrowLeft': this.step( -1 ) ; break ;
      case 'ArrowRight': this.step( 1 ) ; break ;
      case 'ArrowUp': this.changeSpeed( 1 ) ; break ;
      case 'ArrowDown': this.changeSpeed( -1 ) ; break ;
      case 'f': this.toggleFull() ; break ;
      default: return ;
    }
    event.preventDefault() ;
    this.wake() ;
  }

  private setPlaying( playing:boolean ) {
    this.playing.set( playing ) ;
    this.playback.setPaused( !playing ) ;
  }

  // ---------------- The film -------------------------------------------------

  private tick( now:number ) {
    // A tab in the background gets no ticks. It continues where it was
    const passed = Math.min( 250, now - ( this.lastTick || now ) ) ;
    this.lastTick = now ;
    if( this.playing() ) {
      this.sinceStep += passed ;
      this.advance() ;
    }
    this.draw( passed ) ;
    this.request = requestAnimationFrame( next => this.tick( next ) ) ;
  }

  private advance() {
    const last = this.shots().length - 1 ;
    if( this.index() < last ) {
      if( this.sinceStep < 1000 / this.speed() || !this.isReady( this.index() + 1 ) ) return ;
      this.sinceStep = 0 ;
      this.index.update( index => index + 1 ) ;
    }
    else if( this.sinceStep >= END_MS ) {
      this.sinceStep = 0 ;
      this.ended.set( false ) ;
      this.index.set( 0 ) ;
    }
    else {
      this.ended.set( true ) ;
    }
  }

  private draw( passed:number ) {
    const image = this.images.get( this.index() ) ;
    // Broken ones are left out: the one before stays
    if( image?.complete && image.naturalWidth > 0 && image !== this.shown ) {
      const isSmooth = this.playing() && this.speed() <= FASTEST_WITH_TRANSITION ;
      this.leaving = isSmooth ? this.shown : null ;
      this.transitionLeft = this.leaving ? this.transitionMs() : 0 ;
      this.shown = image ;
    }
    else if( this.transitionLeft <= 0 ) {
      return ;
    }
    this.transitionLeft = Math.max( 0, this.transitionLeft - passed ) ;
    this.paint( 1 - this.transitionLeft / this.transitionMs() ) ;
  }

  /** @param progress Of the transition, from 0 to 1 */
  private paint( progress:number ) {
    const canvas = this.canvas().nativeElement ;
    const g = canvas.getContext( '2d' )! ;
    const { width, height } = canvas ;
    const eased = 1 - ( 1 - progress ) ** 3 ;
    g.globalAlpha = 1 ;
    if( this.leaving && progress < 1 ) {
      g.drawImage( this.leaving, this.sliding() ? eased * width : 0, 0, width, height ) ;
      if( !this.sliding() ) {
        g.globalAlpha = eased ;
      }
      g.drawImage( this.shown!, this.sliding() ? ( eased - 1 ) * width : 0, 0, width, height ) ;
      g.globalAlpha = 1 ;
    }
    else {
      g.drawImage( this.shown!, 0, 0, width, height ) ;
      this.leaving = null ;
    }
  }

  private transitionMs():number {
    return Math.min( TRANSITION_MS, 800 / this.speed() ) ;
  }

  private isReady( index:number ):boolean {
    // Also true for one that couldn't be loaded, so that the film goes on
    return this.images.get( index )?.complete ?? false ;
  }

  private fetchAhead() {
    const shots = this.shots() ;
    const from = this.index() ;
    const to = Math.min( shots.length - 1, from + Math.max( LEAST_AHEAD, Math.ceil( this.speed() * 2 ) ) ) ;
    for( const index of this.images.keys() ) {
      if( index < from - KEPT_BEHIND || index > to ) {
        this.images.delete( index ) ;
      }
    }
    for( let index = from; index <= to; index++ ) {
      if( this.images.has( index ) ) continue ;
      const image = new Image() ;
      image.src = this.api.imageUrl( shots[ index ] ) ;
      this.images.set( index, image ) ;
    }
  }

  private prefersStill():boolean {
    return window.matchMedia( '(prefers-reduced-motion: reduce)' ).matches ;
  }

  private async keepScreenOn( on:boolean ) {
    try {
      await this.wakeLock?.release() ;
      this.wakeLock = on ? await navigator.wakeLock?.request( 'screen' ) ?? null : null ;
    }
    catch {
      // Not every browser and battery allows it. The film plays all the same
      this.wakeLock = null ;
    }
  }
}
