import { computed, inject, Injectable, signal } from '@angular/core' ;
import { Alert } from '@aster/client-core' ;
import { Level, LogApiService, LogEntry, LogFile,
         LogPart, SearchResult } from '../api/log-api.service' ;

const FOLLOW_MS = 1000 ;
const MAX_ENTRIES = 5000 ;
// The others don't grow
const GROWING = [ 'app.log', 'launchd.log' ] ;

@Injectable()
export class LogStore {

  private api = inject( LogApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  readonly appId = signal( '' ) ;
  readonly files = signal<LogFile[]>( [] ) ;
  readonly file = signal<string | null>( null ) ;
  readonly level = signal<Level | null>( null ) ;
  readonly entries = signal<LogEntry[]>( [] ) ;
  readonly following = signal( false ) ;
  // Null while a file is shown
  readonly result = signal<SearchResult | null>( null ) ;

  // Where the shown entries begin and end in the file
  private part = signal<LogPart | null>( null ) ;
  private isCut = false ;
  // Answers for a file or level that isn't shown any more are dropped
  private version = 0 ;
  private isAsking = false ;
  private timer?:ReturnType<typeof setInterval> ;

  readonly hasEarlier = computed( () => ( this.part()?.start ?? 0 ) > 0 ) ;
  readonly canFollow = computed( () => GROWING.includes( this.file() ?? '' ) ) ;
  readonly downloadUrl = computed( () => {
    const file = this.file() ;
    return file ? this.api.downloadUrl( this.appId(), file ) : null ;
  } ) ;

  async open( appId:string ):Promise<void> {
    this.appId.set( appId ) ;
    this.timer = setInterval( () => this.askForMore(), FOLLOW_MS ) ;
    await this.loadFiles() ;
    const first = this.files()[ 0 ] ;
    if( first ) {
      await this.show( first.name ) ;
    }
  }

  close() {
    clearInterval( this.timer ) ;
    this.version++ ;
  }

  async loadFiles():Promise<void> {
    try {
      this.files.set( await this.api.getFiles( this.appId() ) ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  /** Shows the end of a file. */
  async show( file:string ):Promise<void> {
    this.file.set( file ) ;
    this.result.set( null ) ;
    if( !this.canFollow() ) {
      this.following.set( false ) ;
    }
    const version = ++this.version ;
    try {
      const part = await this.api.readBefore( this.appId(), file, null, this.level() ) ;
      if( version === this.version ) {
        this.replace( part ) ;
      }
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  setLevel( level:Level | null ):Promise<void> {
    this.level.set( level ) ;
    return this.reload() ;
  }

  async reload():Promise<void> {
    const file = this.file() ;
    if( file ) {
      await this.show( file ) ;
    }
  }

  async loadEarlier():Promise<void> {
    const file = this.file() ;
    const part = this.part() ;
    if( !file || !part ) return ;
    // The place where the shown entries begin isn't known any more
    if( this.isCut ) return this.reload() ;

    const version = this.version ;
    try {
      const earlier = await this.api.readBefore( this.appId(), file, part.start, this.level() ) ;
      if( version !== this.version ) return ;

      this.part.update( p => p && { ...p, start: earlier.start } ) ;
      this.entries.update( list => [ ...earlier.entries, ...list ] ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  private async askForMore():Promise<void> {
    const file = this.file() ;
    const part = this.part() ;
    if( !this.following() || this.isAsking || this.result() || document.hidden || !file || !part ) return ;

    const version = this.version ;
    this.isAsking = true ;
    try {
      const more = await this.api.readAfter( this.appId(), file, part, this.level() ) ;
      if( version !== this.version ) return ;

      if( more.restarted ) {
        this.replace( more ) ;
      }
      else {
        this.append( more ) ;
      }
    }
    catch {
      // The gateway may be restarting. The next second tries again.
    }
    finally {
      this.isAsking = false ;
    }
  }

  private replace( part:LogPart ) {
    this.part.set( part ) ;
    this.entries.set( part.entries ) ;
    this.isCut = false ;
  }

  private append( more:LogPart ) {
    this.part.update( p => p && { ...p, end: more.end } ) ;
    if( more.entries.length === 0 ) return ;

    const all = [ ...this.entries(), ...more.entries ] ;
    if( all.length > MAX_ENTRIES ) {
      this.isCut = true ;
    }
    this.entries.set( all.slice( -MAX_ENTRIES ) ) ;
  }

  async search( text:string ):Promise<void> {
    const version = ++this.version ;
    try {
      const result = await this.api.search( this.appId(), text, this.level() ) ;
      if( version === this.version ) {
        this.result.set( result ) ;
      }
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  async clean():Promise<void> {
    try {
      await this.api.clean( this.appId() ) ;
      this.alerts.success( 'The logs are clean' ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
    await this.loadFiles() ;
    const first = this.files()[ 0 ] ;
    if( first ) {
      await this.show( first.name ) ;
    }
  }
}
