import { ClientData, ClientDataScope, ClientDataStoreService } from './client-data-store.service' ;

/**
 * Hierarchical client data: a feature's settings stored in ClientDataStore
 * under a tree of clusters ('feature.page.card'), declared once in code.
 *
 * Conventions:
 * - Cluster segments are short lowercase abbreviations ([a-z0-9-]). Each
 *   cluster carries its full, human readable name in the `_name` key, written
 *   by ClientDataTree.load() from the registry, so the tree can be read on the
 *   server without the code.
 * - Keys starting with '_' are metadata, never settings.
 * - Setting keys are explicit camelCase names.
 */

export const META_KEY_PREFIX = '_' ;
export const NAME_KEY = '_name' ;

const SEGMENT = /^[a-z0-9-]+$/ ;

export interface ClusterDef {
  name: string ;
  children?: Record<string, ClusterDef> ;
}

export interface Cluster {
  path: string ;
  name: string ;
  // The whole tree has one scope, so a setting can't go to the wrong place
  scope: ClientDataScope ;
}

// A declared cluster with its children as typed properties, so code refers
// to `TREE.ov.o5` and a typo fails the build.
export type ClusterTree<D extends ClusterDef> = Cluster & (
  D extends { children: infer C extends Record<string, ClusterDef> }
    ? { [ K in keyof C ]: ClusterTree<C[ K ]> }
    : {}
) ;

// Settings by cluster path, then key; metadata keys left out.
export type ClusterValues = Record<string, Record<string, unknown>> ;

/**
 * Declares a cluster tree rooted at `path`. Child segments must be lowercase
 * [a-z0-9-] and can't be 'path', 'name' or 'scope'.
 */
export function defineClusters<D extends ClusterDef>( path:string,
                                                      scope:ClientDataScope,
                                                      def:D ):ClusterTree<D> {
  for( const seg of path.split( '.' ) ) {
    if( !SEGMENT.test( seg ) ) {
      throw new Error( `Invalid cluster segment '${seg}' in '${path}'` ) ;
    }
  }

  const node:any = {
    path,
    name: def.name,
    scope,
  } ;
  for( const [ seg, child ] of Object.entries( def.children ?? {} ) ) {
    if( seg in node ) {
      throw new Error( `Reserved cluster segment '${seg}' in '${path}'` ) ;
    }
    node[ seg ] = defineClusters( `${path}.${seg}`, scope, child ) ;
  }
  return node ;
}

/** The cluster and every cluster under it, parents first. */
export function clustersIn( root:Cluster ):Cluster[] {
  const children = Object.values( root )
                         .filter( v => typeof v === 'object' ) as Cluster[] ;
  return [ root, ...children.flatMap( c => clustersIn( c ) ) ] ;
}

/**
 * Reads and writes the settings of one cluster tree. Not injectable: a
 * feature's store creates one over its registry.
 */
export class ClientDataTree {

  constructor( private store:ClientDataStoreService,
               readonly root:Cluster ) {}

  /**
   * Every setting in the tree, in one call. Then, in the background, writes
   * `_name` to registered clusters where it is missing or outdated, and warns
   * about clusters on the server that the registry doesn't know (left behind
   * by a rename) - those are reported, never deleted.
   *
   * A guest has no personal settings, so gets none instead of a login page.
   */
  async load():Promise<ClusterValues> {
    if( this.root.scope === 'personal' && !this.store.isLoggedIn ) return {} ;

    const entries = await this.store.getSuperCluster<unknown>( this.root.scope,
                                                               this.root.path ) ;
    // Only looking at a page must not send a guest to the login page
    if( this.store.isLoggedIn ) {
      this.syncNames( entries ) ;
    }

    const values:ClusterValues = {} ;
    for( const e of entries ) {
      if( e.key.startsWith( META_KEY_PREFIX ) ) continue ;
      const cluster = e.clusterName.toLowerCase() ;
      values[ cluster ] ??= {} ;
      values[ cluster ][ e.key ] = e.value ;
    }
    return values ;
  }

  async put( cluster:Cluster, key:string, value:unknown ):Promise<void> {
    this.checkKey( key ) ;
    await this.store.put( cluster.scope, cluster.path, key, value ) ;
  }

  async delete( cluster:Cluster, key:string ):Promise<void> {
    this.checkKey( key ) ;
    await this.store.delete( cluster.scope, cluster.path, key ) ;
  }

  private checkKey( key:string ) {
    if( !key || key.startsWith( META_KEY_PREFIX ) ) {
      throw new Error( `'${key}' is not a setting key` ) ;
    }
  }

  private async syncNames( entries:ClientData<unknown>[] ) {
    const registered = clustersIn( this.root ) ;
    const known = new Set( registered.map( c => c.path ) ) ;
    const names = new Map( entries.filter( e => e.key === NAME_KEY )
                                   .map( e => [ e.clusterName.toLowerCase(), e.value ] ) ) ;

    const strays = new Set( entries.map( e => e.clusterName.toLowerCase() )
                                   .filter( c => !known.has( c ) ) ) ;
    if( strays.size ) {
      console.warn( `Clusters under '${this.root.path}' not in the registry:`,
                    [ ...strays ] ) ;
    }

    const stale = registered.filter( c => names.get( c.path ) !== c.name ) ;
    try {
      await Promise.all( stale.map( c => this.store.put( c.scope, c.path, NAME_KEY, c.name ) ) ) ;
    }
    catch( e ) {
      console.warn( `Cluster names under '${this.root.path}' not saved`, e ) ;
    }
  }
}
