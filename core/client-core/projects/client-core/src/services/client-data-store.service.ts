import { inject, Injectable } from '@angular/core' ;
import { SessionService } from '../session/session.service' ;
import { RemoteService } from './remote-service' ;

/** Shared by everybody who uses the application, or personal to one user. */
export type ClientDataScope = 'shared' | 'personal' ;

export interface ClientData<T> {
  id:number ;
  clusterName:string ;
  key:string ;
  value:T ;
  createdAt:string ;
  updatedAt:string ;
}

/**
 * Client for the server side ClientDataStore - a key/value store for arbitrary
 * JSON client state, namespaced by cluster. Cluster names and keys are single
 * path segments (max 128 chars, no '/'). Writes overwrite the whole value.
 *
 * Cluster names can form a hierarchy with '.' as the separator. A super
 * cluster 'a.b' covers the cluster 'a.b' and every cluster under 'a.b.' at
 * any depth, matched on whole segments ('a.bus' is not included) and case
 * insensitively. 'SuperCluster' is a reserved name, not usable as a cluster.
 *
 * Personal data needs a login.
 */
@Injectable( {
  providedIn: 'root'
} )
export class ClientDataStoreService extends RemoteService {

  private session = inject( SessionService ) ;

  /** False for a guest. Writing would then send them to the login page. */
  get isLoggedIn():boolean {
    return this.session.isLoggedIn() ;
  }

  put<T>( scope:ClientDataScope,
          cluster:string,
          key:string,
          value:T,
          modalWait = false ):Promise<ClientData<T>> {
    return this.putJsonPromise( this.entryPath( scope, cluster, key ), value, modalWait ) ;
  }

  /** Resolves to null if there is no such entry. */
  get<T>( scope:ClientDataScope, cluster:string, key:string ):Promise<ClientData<T> | null> {
    return this.getPromise( this.entryPath( scope, cluster, key ) ) ;
  }

  async getValue<T>( scope:ClientDataScope,
                     cluster:string,
                     key:string,
                     defaultValue:T ):Promise<T> {
    const entry = await this.get<T>( scope, cluster, key ) ;
    return entry?.value ?? defaultValue ;
  }

  /** Every entry in the cluster, ordered by key. */
  getCluster<T>( scope:ClientDataScope, cluster:string ):Promise<ClientData<T>[]> {
    return this.getPromise( this.clusterPath( scope, cluster ) ) ;
  }

  async delete( scope:ClientDataScope, cluster:string, key:string ):Promise<void> {
    await this.deletePromise( this.entryPath( scope, cluster, key ) ) ;
  }

  async deleteCluster( scope:ClientDataScope, cluster:string ):Promise<void> {
    await this.deletePromise( this.clusterPath( scope, cluster ) ) ;
  }

  /**
   * Every entry in the super cluster and in all clusters nested under it,
   * ordered by cluster name, then key. A key can repeat across clusters, so
   * map the result by (clusterName, key), not by key alone.
   */
  getSuperCluster<T>( scope:ClientDataScope, superCluster:string ):Promise<ClientData<T>[]> {
    return this.getPromise( this.superClusterPath( scope, superCluster ) ) ;
  }

  /**
   * Deletes every entry in the super cluster and in all clusters nested under
   * it, in one transaction. Succeeds even when nothing matches.
   */
  async deleteSuperCluster( scope:ClientDataScope, superCluster:string ):Promise<void> {
    await this.deletePromise( this.superClusterPath( scope, superCluster ) ) ;
  }

  private rootPath( scope:ClientDataScope ):string {
    return `/ClientDataStore/${scope === 'shared' ? 'Shared' : 'Personal'}` ;
  }

  // A subtree delete under a blank name, or a name ending in '.', would hit
  // far more (or nothing) than intended, so both are refused up front.
  private superClusterPath( scope:ClientDataScope, superCluster:string ):string {
    const name = superCluster?.trim() ;
    if( !name || name.endsWith( '.' ) ) {
      throw new Error( `Invalid super cluster name '${superCluster}'` ) ;
    }
    return `${this.rootPath( scope )}/SuperCluster/${encodeURIComponent( name )}` ;
  }

  private clusterPath( scope:ClientDataScope, cluster:string ):string {
    return `${this.rootPath( scope )}/${encodeURIComponent( cluster )}` ;
  }

  private entryPath( scope:ClientDataScope, cluster:string, key:string ):string {
    return `${this.clusterPath( scope, cluster )}/${encodeURIComponent( key )}` ;
  }
}
