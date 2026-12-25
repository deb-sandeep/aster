import { computed, inject, Injectable, signal } from '@angular/core' ;
import { Alert } from '@aster/client-core' ;
import { Arrangement, Entry, Item, LaunchpadAdminApiService,
         Link, Section } from '../api/launchpad-admin-api.service' ;

@Injectable()
export class LaunchpadAdminStore {

  private api = inject( LaunchpadAdminApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  readonly sections = signal<Section[]>( [] ) ;
  readonly links = signal<Link[]>( [] ) ;

  readonly columns = computed( () => [
    { number: 1, name: 'Left column' },
    { number: 2, name: 'Right column' },
  ].map( column => ( {
    ...column,
    sections: this.sections().filter( s => s.column === column.number ),
  } ) ) ) ;

  async load():Promise<void> {
    try {
      const [ sections, links ] = await Promise.all( [ this.api.getSections(), this.api.getLinks() ] ) ;
      this.sections.set( sections ) ;
      this.links.set( links ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  /** Moves an item among its neighbours. */
  move( key:string, by:-1 | 1 ):Promise<void> {
    return this.arrange( this.sections().map( s => ( {
      ...s,
      entries: this.moved( s.entries.map( e => ( { ...e, tiles: this.moved( e.tiles, key, by ) } ) ), key, by ),
    } ) ), key, by ) ;
  }

  toggleHidden( key:string ):Promise<void> {
    const toggled = <T extends Item>( item:T ):T => item.key === key ? { ...item, hidden: !item.hidden } : item ;
    return this.arrange( this.sections().map( s => ( {
      ...toggled( s ),
      entries: s.entries.map( e => ( { ...toggled( e ), tiles: e.tiles.map( toggled ) } ) ),
    } ) ) ) ;
  }

  changeColumn( section:Section ):Promise<void> {
    return this.arrange( this.sections().map( s => s.key !== section.key ? s : {
      ...s,
      column: s.column === 1 ? 2 : 1,
    } ) ) ;
  }

  private moved<T extends Item>( items:T[], key:string, by:-1 | 1 ):T[] {
    const from = items.findIndex( i => i.key === key ) ;
    const to = from + by ;
    if( from < 0 || to < 0 || to >= items.length ) return items ;

    const result = [ ...items ] ;
    [ result[ from ], result[ to ] ] = [ result[ to ], result[ from ] ] ;
    return result ;
  }

  private async arrange( sections:Section[], key = '', by:-1 | 1 = 1 ):Promise<void> {
    const items = this.moved( sections, key, by )
                      .flatMap( s => [ s, ...s.entries.flatMap( e => this.itemsOf( e ) ) ] )
                      .map( ( i:Arrangement ) => ( {
                        key: i.key,
                        hidden: i.hidden,
                        column: i.column,
                      } ) ) ;
    try {
      this.sections.set( await this.api.arrange( items ) ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
      await this.load() ;
    }
  }

  private itemsOf( entry:Entry ):Item[] {
    return entry.name === null ? [ entry ] : [ entry, ...entry.tiles ] ;
  }

  /** Rejects if the link can't be saved. */
  async saveLink( link:Link ):Promise<void> {
    await this.api.saveLink( link ) ;
    await this.load() ;
  }

  async deleteLink( link:Link ):Promise<void> {
    try {
      await this.api.deleteLink( link.id! ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
    await this.load() ;
  }
}
