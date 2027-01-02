import { computed, inject, Injectable, signal } from '@angular/core' ;
import { PageTitleService } from '@aster/client-core' ;
import { AppKey, Application, AppSetup, Bounds, Central, Version } from '../../../shared/entities/hub' ;
import { whyInactive, whyInactiveFor } from '../../../shared/entities/activity' ;
import { BaseStore } from '../../../shared/state/base.store' ;

/** One application. Each change is saved at once. */
@Injectable()
export class ApplicationStore extends BaseStore {

  private title = inject( PageTitleService ) ;

  readonly app = signal<Application | null>( null ) ;
  readonly keys = signal<AppKey[]>( [] ) ;
  readonly versions = signal<Version[] | null>( null ) ;
  // Shown once, and then gone
  readonly newKey = signal<string | null>( null ) ;
  private copiedKey = signal<string | null>( null ) ;
  readonly isCopied = computed( () => this.newKey() !== null && this.copiedKey() === this.newKey() ) ;
  readonly validKeys = computed( () => this.keys().filter( k => k.revokedAt === null ).length ) ;
  private central = signal<Central | null>( null ) ;

  /** Models and aliases that it could use. */
  readonly offered = computed( () => {
    const central = this.central() ;
    const app = this.app() ;
    if( !central || !app ) return [] ;
    const { models, aliases } = central.setup ;
    const isAllowed = ( name:string ) =>
      app.bounds.tiers.includes( central.tiers[ name ] )
      && ( app.bounds.models === null || app.bounds.models.includes( name ) ) ;
    return [
      ...Object.keys( models ).filter( isAllowed ),
      ...Object.keys( aliases ).filter( a => isAllowed( aliases[ a ] ) ),
    ] ;
  } ) ;

  /** Why a model or alias can't be used by any application, or null. */
  why( name:string ):string | null {
    const central = this.central() ;
    return central ? whyInactive( central.setup, name ) : null ;
  }

  /** The same for this application, which can switch off a model for itself. */
  whyHere( name:string ):string | null {
    const central = this.central() ;
    const app = this.app() ;
    return central && app ? whyInactiveFor( app.setup, central.setup, name ) : null ;
  }

  load( id:number ):Promise<boolean> {
    return this.attempt( async () => {
      const [ app, keys, central ] = await Promise.all( [
        this.api.getApp( id ), this.api.getKeys( id ), this.api.getCentral(),
      ] ) ;
      this.app.set( app ) ;
      this.title.setTitle( ` ${app.name}` ) ;
      this.keys.set( keys ) ;
      this.central.set( central ) ;
    } ) ;
  }

  /** Rejects if the server refuses it, for the dialog to show. */
  async saveBounds( enabled:boolean, bounds:Bounds ):Promise<void> {
    const app = this.app()! ;
    await this.api.changeApp( app.id, enabled, bounds ) ;
    await this.load( app.id ) ;
  }

  async saveRouting( setup:AppSetup, note:string ):Promise<void> {
    const app = this.app()! ;
    await this.api.saveRouting( app.id, app.version, setup, note ) ;
    await this.load( app.id ) ;
    this.alerts.success( `Saved, and in force: ${note}` ) ;
  }

  saveQuietly( setup:AppSetup, note:string ):Promise<boolean> {
    return this.attempt( () => this.saveRouting( setup, note ) ) ;
  }

  toggle():Promise<boolean> {
    const app = this.app()! ;
    return this.attempt( () => this.saveBounds( !app.enabled, app.bounds ) ) ;
  }

  addKey():Promise<boolean> {
    return this.attempt( async () => {
      const app = this.app()! ;
      this.newKey.set( await this.api.addKey( app.id ) ) ;
      this.keys.set( await this.api.getKeys( app.id ) ) ;
    } ) ;
  }

  async copyKey():Promise<void> {
    const key = this.newKey()! ;
    try {
      await navigator.clipboard.writeText( key ) ;
      this.copiedKey.set( key ) ;
    }
    catch {
      this.alerts.error( 'The browser didn\'t copy the key. Select it, and copy it yourself' ) ;
    }
  }

  revokeKey( key:number ):Promise<boolean> {
    return this.attempt( async () => {
      const app = this.app()! ;
      await this.api.revokeKey( app.id, key ) ;
      this.keys.set( await this.api.getKeys( app.id ) ) ;
    } ) ;
  }

  openVersions():Promise<boolean> {
    return this.attempt( async () => this.versions.set( await this.api.getVersions( this.app()!.id ) ) ) ;
  }

  async restore( id:number ):Promise<void> {
    await this.attempt( async () => {
      const version = await this.api.getVersion( id ) ;
      await this.saveRouting( JSON.parse( version.content! ), `Version ${id} again` ) ;
    } ) ;
    this.versions.set( null ) ;
  }
}
